package com.example.ui.state

import android.app.Application
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.cookies.CookieRepository
import com.example.data.model.AppThemeMode
import com.example.data.model.BookmarkItem
import com.example.data.model.BrowserTab
import com.example.data.model.CookieFilter
import com.example.data.model.CookieInspectionResult
import com.example.data.model.CookieItem
import com.example.data.model.DownloadItem
import com.example.data.model.HistoryItem
import com.example.data.model.SearchEngine
import com.example.data.storage.BrowserDatabaseHelper
import com.example.data.storage.BrowserPreferences
import com.example.data.url.UrlUtils
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppScreen {
  BROWSER,
  COOKIE_MANAGER,
}

enum class BrowserSheet {
  NONE,
  MENU,
  TABS,
  BOOKMARKS,
  HISTORY,
  DOWNLOADS,
}

data class PendingDownload(
  val url: String,
  val fileName: String,
  val mimeType: String?,
  val userAgent: String?,
  val host: String,
)

data class CookieManagerUiState(
  val isLoading: Boolean = false,
  val inspectionResult: CookieInspectionResult? = null,
  val searchQuery: String = "",
  val activeFilter: CookieFilter = CookieFilter.ALL,
  val revealedCookieIds: Set<String> = emptySet(),
  val showClearSiteConfirm: Boolean = false,
  val showClearAllConfirm: Boolean = false,
) {
  val filteredCookies: List<CookieItem>
    get() {
      val all = inspectionResult?.cookies ?: return emptyList()
      val query = searchQuery.trim()
      return all.filter { cookie ->
        val matchesFilter =
          when (activeFilter) {
            CookieFilter.ALL -> true
            CookieFilter.SECURE -> cookie.isSecure == true
            CookieFilter.HTTP_ONLY -> cookie.isHttpOnly == true
            CookieFilter.SESSION -> cookie.fromDetailedApi && cookie.isSessionCookie
            CookieFilter.PERSISTENT -> cookie.fromDetailedApi && !cookie.isSessionCookie
          }
        val matchesQuery =
          if (query.isEmpty()) {
            true
          } else {
            cookie.name.contains(query, ignoreCase = true) ||
              (cookie.domain?.contains(query, ignoreCase = true) == true) ||
              (cookie.path?.contains(query, ignoreCase = true) == true)
          }
        matchesFilter && matchesQuery
      }
    }
}

data class BrowserUiState(
  val currentScreen: AppScreen = AppScreen.BROWSER,
  val activeSheet: BrowserSheet = BrowserSheet.NONE,
  val tabs: List<BrowserTab> = emptyList(),
  val activeTabIndex: Int = 0,
  val bookmarks: List<BookmarkItem> = emptyList(),
  val history: List<HistoryItem> = emptyList(),
  val downloads: List<DownloadItem> = emptyList(),
  val isCurrentUrlBookmarked: Boolean = false,
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
  val pendingDownload: PendingDownload? = null,
  val cookieState: CookieManagerUiState = CookieManagerUiState(),
) {
  val activeTab: BrowserTab?
    get() = tabs.getOrNull(activeTabIndex)
}

sealed class WebViewCommand {
  data class LoadUrl(val url: String) : WebViewCommand()
  data object Reload : WebViewCommand()
  data object StopLoading : WebViewCommand()
  data object GoBack : WebViewCommand()
  data object GoForward : WebViewCommand()
  data class ApplyDesktopMode(val enabled: Boolean) : WebViewCommand()
  data class SwitchTab(val fromTabId: String?, val toTab: BrowserTab) : WebViewCommand()
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

  private val cookieRepository = CookieRepository(application.applicationContext)
  private val dbHelper = BrowserDatabaseHelper(application.applicationContext)
  private val prefs = BrowserPreferences(application.applicationContext)

  private val tabWebBundles = HashMap<String, Bundle>()
  private var lastRecordedHistoryUrl: String? = null

  private val _uiState = MutableStateFlow(createInitialState())
  val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

  private val _webViewCommands = MutableSharedFlow<WebViewCommand>(extraBufferCapacity = 16)
  val webViewCommands: SharedFlow<WebViewCommand> = _webViewCommands.asSharedFlow()

  private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

  init {
    refreshBookmarks()
  }

  private fun createInitialState(): BrowserUiState {
    val initialTab =
      BrowserTab(
        id = UUID.randomUUID().toString(),
        url = UrlUtils.HOME_URL,
        title = getApplication<Application>().getString(R.string.tabs_untitled),
      )
    return BrowserUiState(
      tabs = listOf(initialTab),
      activeTabIndex = 0,
      themeMode = prefs.getThemeMode(),
      searchEngine = prefs.getSearchEngine(),
    )
  }

  // --- Navigation & Sheets ---

  fun openSheet(sheet: BrowserSheet) {
    if (sheet == BrowserSheet.HISTORY) {
      refreshHistory()
    } else if (sheet == BrowserSheet.BOOKMARKS) {
      refreshBookmarks()
    }
    _uiState.update { it.copy(activeSheet = sheet) }
  }

  fun closeSheet() {
    _uiState.update { it.copy(activeSheet = BrowserSheet.NONE) }
  }

  fun openCookieManager() {
    _uiState.update {
      it.copy(
        currentScreen = AppScreen.COOKIE_MANAGER,
        activeSheet = BrowserSheet.NONE,
        cookieState =
          it.cookieState.copy(
            revealedCookieIds = emptySet(),
            searchQuery = "",
            activeFilter = CookieFilter.ALL,
          ),
      )
    }
    refreshCookies()
  }

  fun closeCookieManager() {
    _uiState.update {
      it.copy(
        currentScreen = AppScreen.BROWSER,
        cookieState = it.cookieState.copy(revealedCookieIds = emptySet()),
      )
    }
  }

  // --- Omnibox & WebView Commands ---

  fun submitAddressOrSearch(rawInput: String) {
    val normalized = UrlUtils.normalizeInput(rawInput, _uiState.value.searchEngine)
    navigateActiveTab(normalized)
  }

  fun navigateActiveTab(url: String) {
    val current = _uiState.value.activeTab ?: return
    if (UrlUtils.isHomeUrl(url)) {
      tabWebBundles.remove(current.id)
      updateActiveTab {
        it.copy(
          url = UrlUtils.HOME_URL,
          title = getApplication<Application>().getString(R.string.tabs_untitled),
          isLoading = false,
          progress = 0,
          canGoBack = false,
          canGoForward = false,
        )
      }
      syncBookmarkFlag(UrlUtils.HOME_URL)
      return
    }

    if (!UrlUtils.isHttpOrHttps(url)) {
      _snackbarMessages.tryEmit(getApplication<Application>().getString(R.string.error_scheme_unsupported))
      return
    }

    updateActiveTab { it.copy(url = url, isLoading = true, progress = 10) }
    syncBookmarkFlag(url)
    _webViewCommands.tryEmit(WebViewCommand.LoadUrl(url))
  }

  fun reloadOrStop() {
    val tab = _uiState.value.activeTab ?: return
    if (UrlUtils.isHomeUrl(tab.url)) return
    if (tab.isLoading) {
      _webViewCommands.tryEmit(WebViewCommand.StopLoading)
    } else {
      _webViewCommands.tryEmit(WebViewCommand.Reload)
    }
  }

  fun goBack() {
    val tab = _uiState.value.activeTab ?: return
    if (!UrlUtils.isHomeUrl(tab.url) && tab.canGoBack) {
      _webViewCommands.tryEmit(WebViewCommand.GoBack)
    }
  }

  fun goForward() {
    val tab = _uiState.value.activeTab ?: return
    if (!UrlUtils.isHomeUrl(tab.url) && tab.canGoForward) {
      _webViewCommands.tryEmit(WebViewCommand.GoForward)
    }
  }

  fun goHome() {
    navigateActiveTab(UrlUtils.HOME_URL)
  }

  fun toggleDesktopMode() {
    val current = _uiState.value.activeTab ?: return
    val nextMode = !current.desktopMode
    updateActiveTab { it.copy(desktopMode = nextMode) }
    _uiState.update { it.copy(activeSheet = BrowserSheet.NONE) }
    _webViewCommands.tryEmit(WebViewCommand.ApplyDesktopMode(nextMode))
    if (!UrlUtils.isHomeUrl(current.url)) {
      _webViewCommands.tryEmit(WebViewCommand.Reload)
    }
  }

  // --- WebView Callbacks ---

  fun onPageStarted(url: String) {
    updateActiveTab {
      it.copy(url = url, isLoading = true, progress = 15)
    }
    syncBookmarkFlag(url)
  }

  fun onProgressChanged(progress: Int, canGoBack: Boolean, canGoForward: Boolean) {
    updateActiveTab {
      it.copy(
        progress = progress,
        isLoading = progress in 1..99,
        canGoBack = canGoBack,
        canGoForward = canGoForward,
      )
    }
  }

  fun onTitleReceived(title: String) {
    if (title.isBlank()) return
    updateActiveTab { it.copy(title = title) }
  }

  fun onPageFinished(url: String, title: String?, canGoBack: Boolean, canGoForward: Boolean) {
    val resolvedTitle =
      title?.takeIf { it.isNotBlank() } ?: UrlUtils.extractHost(url).ifEmpty { url }
    updateActiveTab {
      it.copy(
        url = url,
        title = resolvedTitle,
        isLoading = false,
        progress = 100,
        canGoBack = canGoBack,
        canGoForward = canGoForward,
      )
    }
    syncBookmarkFlag(url)
    if (UrlUtils.isHttpOrHttps(url) && url != lastRecordedHistoryUrl) {
      lastRecordedHistoryUrl = url
      viewModelScope.launch(Dispatchers.IO) {
        dbHelper.addHistoryEntry(resolvedTitle, url)
      }
    }
  }

  // --- Tabs Management (Single-WebView State Reuse) ---

  fun saveWebViewStateForTab(tabId: String, webView: WebView) {
    val bundle = Bundle()
    if (webView.saveState(bundle) != null) {
      tabWebBundles[tabId] = bundle
    }
  }

  fun getSavedStateForTab(tabId: String): Bundle? = tabWebBundles[tabId]

  fun createNewTab(initialUrl: String = UrlUtils.HOME_URL) {
    val currentTab = _uiState.value.activeTab
    val newTab =
      BrowserTab(
        id = UUID.randomUUID().toString(),
        url = initialUrl,
        title = getApplication<Application>().getString(R.string.tabs_untitled),
      )
    _uiState.update { state ->
      val updated = state.tabs + newTab
      state.copy(
        tabs = updated,
        activeTabIndex = updated.lastIndex,
        activeSheet = BrowserSheet.NONE,
      )
    }
    syncBookmarkFlag(initialUrl)
    _webViewCommands.tryEmit(WebViewCommand.SwitchTab(currentTab?.id, newTab))
  }

  fun switchToTab(index: Int) {
    val state = _uiState.value
    if (index !in state.tabs.indices || index == state.activeTabIndex) {
      _uiState.update { it.copy(activeSheet = BrowserSheet.NONE) }
      return
    }
    val outgoing = state.activeTab
    val incoming = state.tabs[index]
    _uiState.update {
      it.copy(
        activeTabIndex = index,
        activeSheet = BrowserSheet.NONE,
      )
    }
    syncBookmarkFlag(incoming.url)
    _webViewCommands.tryEmit(WebViewCommand.SwitchTab(outgoing?.id, incoming))
  }

  fun closeTab(index: Int) {
    val state = _uiState.value
    if (index !in state.tabs.indices) return
    val closing = state.tabs[index]
    tabWebBundles.remove(closing.id)

    if (state.tabs.size == 1) {
      val replacement =
        BrowserTab(
          id = UUID.randomUUID().toString(),
          url = UrlUtils.HOME_URL,
          title = getApplication<Application>().getString(R.string.tabs_untitled),
        )
      _uiState.update {
        it.copy(
          tabs = listOf(replacement),
          activeTabIndex = 0,
        )
      }
      syncBookmarkFlag(UrlUtils.HOME_URL)
      _webViewCommands.tryEmit(WebViewCommand.SwitchTab(null, replacement))
      return
    }

    val updatedTabs = state.tabs.toMutableList().apply { removeAt(index) }
    val newIndex =
      when {
        index < state.activeTabIndex -> state.activeTabIndex - 1
        index == state.activeTabIndex -> index.coerceAtMost(updatedTabs.lastIndex)
        else -> state.activeTabIndex
      }
    val incoming = updatedTabs[newIndex]
    val outgoingId = if (index == state.activeTabIndex) null else state.activeTab?.id
    _uiState.update { it.copy(tabs = updatedTabs, activeTabIndex = newIndex) }
    syncBookmarkFlag(incoming.url)
    if (index == state.activeTabIndex) {
      _webViewCommands.tryEmit(WebViewCommand.SwitchTab(outgoingId, incoming))
    }
  }

  // --- Bookmarks & History ---

  private fun refreshBookmarks() {
    viewModelScope.launch(Dispatchers.IO) {
      val list = dbHelper.getBookmarks()
      val activeUrl = _uiState.value.activeTab?.url.orEmpty()
      val bookmarked = list.any { it.url == activeUrl }
      withContext(Dispatchers.Main) {
        _uiState.update { it.copy(bookmarks = list, isCurrentUrlBookmarked = bookmarked) }
      }
    }
  }

  private fun syncBookmarkFlag(url: String) {
    if (!UrlUtils.isHttpOrHttps(url)) {
      _uiState.update { it.copy(isCurrentUrlBookmarked = false) }
      return
    }
    viewModelScope.launch(Dispatchers.IO) {
      val bookmarked = dbHelper.isBookmarked(url)
      withContext(Dispatchers.Main) {
        _uiState.update { it.copy(isCurrentUrlBookmarked = bookmarked) }
      }
    }
  }

  fun toggleCurrentPageBookmark() {
    val tab = _uiState.value.activeTab ?: return
    if (!UrlUtils.isHttpOrHttps(tab.url)) return
    viewModelScope.launch(Dispatchers.IO) {
      val exists = dbHelper.isBookmarked(tab.url)
      if (exists) {
        dbHelper.removeBookmarkByUrl(tab.url)
      } else {
        dbHelper.addBookmark(tab.title, tab.url)
      }
      val list = dbHelper.getBookmarks()
      val msgRes = if (exists) R.string.bookmark_removed else R.string.bookmark_added
      withContext(Dispatchers.Main) {
        _uiState.update {
          it.copy(
            bookmarks = list,
            isCurrentUrlBookmarked = !exists,
            activeSheet = BrowserSheet.NONE,
          )
        }
        _snackbarMessages.tryEmit(getApplication<Application>().getString(msgRes))
      }
    }
  }

  fun removeBookmark(url: String) {
    viewModelScope.launch(Dispatchers.IO) {
      dbHelper.removeBookmarkByUrl(url)
      val list = dbHelper.getBookmarks()
      val activeUrl = _uiState.value.activeTab?.url.orEmpty()
      withContext(Dispatchers.Main) {
        _uiState.update {
          it.copy(bookmarks = list, isCurrentUrlBookmarked = list.any { b -> b.url == activeUrl })
        }
      }
    }
  }

  private fun refreshHistory() {
    viewModelScope.launch(Dispatchers.IO) {
      val list = dbHelper.getHistory()
      withContext(Dispatchers.Main) {
        _uiState.update { it.copy(history = list) }
      }
    }
  }

  fun deleteHistoryEntry(id: Long) {
    viewModelScope.launch(Dispatchers.IO) {
      dbHelper.deleteHistoryItem(id)
      val list = dbHelper.getHistory()
      withContext(Dispatchers.Main) {
        _uiState.update { it.copy(history = list) }
      }
    }
  }

  fun clearAllHistory() {
    viewModelScope.launch(Dispatchers.IO) {
      dbHelper.clearHistory()
      withContext(Dispatchers.Main) {
        _uiState.update { it.copy(history = emptyList()) }
        _snackbarMessages.tryEmit(getApplication<Application>().getString(R.string.history_cleared))
      }
    }
  }

  // --- Downloads ---

  fun requestDownload(url: String, fileName: String, mimeType: String?, userAgent: String?) {
    if (!UrlUtils.isHttpOrHttps(url)) return
    _uiState.update {
      it.copy(
        pendingDownload =
          PendingDownload(
            url = url,
            fileName = fileName,
            mimeType = mimeType,
            userAgent = userAgent,
            host = UrlUtils.extractHost(url),
          )
      )
    }
  }

  fun dismissPendingDownload() {
    _uiState.update { it.copy(pendingDownload = null) }
  }

  fun confirmDownload() {
    val pending = _uiState.value.pendingDownload ?: return
    _uiState.update { it.copy(pendingDownload = null) }
    val context = getApplication<Application>()
    try {
      val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
      val request =
        DownloadManager.Request(Uri.parse(pending.url)).apply {
          setTitle(pending.fileName)
          setDescription(pending.host)
          setMimeType(pending.mimeType)
          pending.userAgent?.let { addRequestHeader("User-Agent", it) }
          setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, pending.fileName)
          } else {
            setDestinationInExternalFilesDir(
              context,
              Environment.DIRECTORY_DOWNLOADS,
              pending.fileName,
            )
          }
        }
      val downloadId = dm.enqueue(request)
      val item =
        DownloadItem(
          id = downloadId,
          fileName = pending.fileName,
          url = pending.url,
          host = pending.host,
          startedAt = System.currentTimeMillis(),
        )
      _uiState.update { it.copy(downloads = listOf(item) + it.downloads) }
      _snackbarMessages.tryEmit(context.getString(R.string.download_started, pending.fileName))
    } catch (_: Throwable) {
      _snackbarMessages.tryEmit(context.getString(R.string.download_failed))
    }
  }

  // --- Theme & Search Engine ---

  fun cycleThemeMode() {
    val next =
      when (_uiState.value.themeMode) {
        AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
        AppThemeMode.LIGHT -> AppThemeMode.DARK
        AppThemeMode.DARK -> AppThemeMode.SYSTEM
      }
    prefs.setThemeMode(next)
    _uiState.update { it.copy(themeMode = next) }
  }

  fun cycleSearchEngine() {
    val engines = SearchEngine.entries
    val nextIdx = (engines.indexOf(_uiState.value.searchEngine) + 1) % engines.size
    val next = engines[nextIdx]
    prefs.setSearchEngine(next)
    _uiState.update { it.copy(searchEngine = next) }
  }

  // --- Cookie Manager (On-Demand Only — No Polling) ---

  fun refreshCookies() {
    val url = _uiState.value.activeTab?.url ?: UrlUtils.HOME_URL
    _uiState.update {
      it.copy(
        cookieState =
          it.cookieState.copy(
            isLoading = true,
            revealedCookieIds = emptySet(),
          )
      )
    }
    viewModelScope.launch {
      val result = cookieRepository.inspectCookies(url)
      _uiState.update {
        it.copy(
          cookieState =
            it.cookieState.copy(
              isLoading = false,
              inspectionResult = result,
            )
        )
      }
    }
  }

  fun updateCookieSearchQuery(query: String) {
    _uiState.update {
      it.copy(cookieState = it.cookieState.copy(searchQuery = query))
    }
  }

  fun updateCookieFilter(filter: CookieFilter) {
    _uiState.update {
      it.copy(cookieState = it.cookieState.copy(activeFilter = filter))
    }
  }

  fun toggleCookieValueVisibility(cookieId: String) {
    _uiState.update { state ->
      val current = state.cookieState.revealedCookieIds
      val updated = if (cookieId in current) current - cookieId else current + cookieId
      state.copy(cookieState = state.cookieState.copy(revealedCookieIds = updated))
    }
  }

  fun deleteCookie(cookie: CookieItem) {
    val targetUrl = _uiState.value.cookieState.inspectionResult?.targetUrl ?: return
    viewModelScope.launch {
      val removed = cookieRepository.deleteCookie(targetUrl, cookie)
      val context = getApplication<Application>()
      val msg =
        if (removed) {
          context.getString(R.string.cookie_deleted, cookie.name)
        } else {
          context.getString(R.string.cookie_delete_failed, cookie.name)
        }
      _snackbarMessages.tryEmit(msg)
      val refreshed = cookieRepository.inspectCookies(targetUrl)
      _uiState.update {
        it.copy(
          cookieState =
            it.cookieState.copy(
              inspectionResult = refreshed,
              revealedCookieIds = it.cookieState.revealedCookieIds - cookie.id,
            )
        )
      }
    }
  }

  fun requestClearSiteCookies() {
    _uiState.update {
      it.copy(cookieState = it.cookieState.copy(showClearSiteConfirm = true))
    }
  }

  fun dismissClearSiteCookies() {
    _uiState.update {
      it.copy(cookieState = it.cookieState.copy(showClearSiteConfirm = false))
    }
  }

  fun confirmClearSiteCookies() {
    val result = _uiState.value.cookieState.inspectionResult ?: return
    _uiState.update {
      it.copy(cookieState = it.cookieState.copy(showClearSiteConfirm = false, isLoading = true))
    }
    viewModelScope.launch {
      cookieRepository.clearSiteCookies(result.targetUrl)
      val refreshed = cookieRepository.inspectCookies(result.targetUrl)
      val context = getApplication<Application>()
      _uiState.update {
        it.copy(
          cookieState =
            it.cookieState.copy(
              isLoading = false,
              inspectionResult = refreshed,
              revealedCookieIds = emptySet(),
            )
        )
      }
      _snackbarMessages.tryEmit(context.getString(R.string.cookie_site_cleared, result.host))
    }
  }

  fun requestClearAllCookies() {
    _uiState.update {
      it.copy(cookieState = it.cookieState.copy(showClearAllConfirm = true))
    }
  }

  fun dismissClearAllCookies() {
    _uiState.update {
      it.copy(cookieState = it.cookieState.copy(showClearAllConfirm = false))
    }
  }

  fun confirmClearAllCookies() {
    val targetUrl =
      _uiState.value.cookieState.inspectionResult?.targetUrl
        ?: _uiState.value.activeTab?.url
        ?: UrlUtils.HOME_URL
    _uiState.update {
      it.copy(cookieState = it.cookieState.copy(showClearAllConfirm = false, isLoading = true))
    }
    viewModelScope.launch {
      cookieRepository.clearAllCookies()
      val refreshed = cookieRepository.inspectCookies(targetUrl)
      _uiState.update {
        it.copy(
          cookieState =
            it.cookieState.copy(
              isLoading = false,
              inspectionResult = refreshed,
              revealedCookieIds = emptySet(),
            )
        )
      }
      _snackbarMessages.tryEmit(getApplication<Application>().getString(R.string.cookie_all_cleared))
    }
  }

  private fun updateActiveTab(transform: (BrowserTab) -> BrowserTab) {
    _uiState.update { state ->
      val idx = state.activeTabIndex
      if (idx !in state.tabs.indices) return@update state
      val mutable = state.tabs.toMutableList()
      mutable[idx] = transform(mutable[idx])
      state.copy(tabs = mutable)
    }
  }

  override fun onCleared() {
    super.onCleared()
    tabWebBundles.clear()
    dbHelper.close()
  }
}
