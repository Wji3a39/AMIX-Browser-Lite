package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppThemeMode
import com.example.data.model.BookmarkItem
import com.example.data.url.UrlUtils
import com.example.ui.components.BrowserMenuSheet
import com.example.ui.components.DownloadConfirmationDialog
import com.example.ui.components.LibraryBottomSheet
import com.example.ui.components.TabsBottomSheet
import com.example.ui.components.WebViewContainer
import com.example.ui.state.AppScreen
import com.example.ui.state.BrowserSheet
import com.example.ui.state.BrowserUiState
import com.example.ui.state.BrowserViewModel

@Composable
fun AmixBrowserRoot(
  uiState: BrowserUiState,
  viewModel: BrowserViewModel,
) {
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(viewModel) {
    viewModel.snackbarMessages.collect { message ->
      snackbarHostState.showSnackbar(message)
    }
  }

  val isDark =
    when (uiState.themeMode) {
      AppThemeMode.SYSTEM -> isSystemInDarkTheme()
      AppThemeMode.LIGHT -> false
      AppThemeMode.DARK -> true
    }

  Box(modifier = Modifier.fillMaxSize()) {
    // Keep BrowserScreen mounted when inspecting cookies so the WebView session never reloads
    BrowserScreen(
      uiState = uiState,
      isDarkTheme = isDark,
      snackbarHostState = snackbarHostState,
      viewModel = viewModel,
    )

    if (uiState.currentScreen == AppScreen.COOKIE_MANAGER) {
      Surface(modifier = Modifier.fillMaxSize()) {
        CookieManagerScreen(
          cookieState = uiState.cookieState,
          onBack = viewModel::closeCookieManager,
          onRefresh = viewModel::refreshCookies,
          onSearchQueryChange = viewModel::updateCookieSearchQuery,
          onFilterChange = viewModel::updateCookieFilter,
          onToggleRevealValue = viewModel::toggleCookieValueVisibility,
          onDeleteCookie = viewModel::deleteCookie,
          onRequestClearSite = viewModel::requestClearSiteCookies,
          onDismissClearSite = viewModel::dismissClearSiteCookies,
          onConfirmClearSite = viewModel::confirmClearSiteCookies,
          onRequestClearAll = viewModel::requestClearAllCookies,
          onDismissClearAll = viewModel::dismissClearAllCookies,
          onConfirmClearAll = viewModel::confirmClearAllCookies,
        )
      }
    }
  }
}

@Composable
fun BrowserScreen(
  uiState: BrowserUiState,
  isDarkTheme: Boolean,
  snackbarHostState: SnackbarHostState,
  viewModel: BrowserViewModel,
) {
  val activeTab = uiState.activeTab ?: return
  val isHome = UrlUtils.isHomeUrl(activeTab.url)
  val isHttp = UrlUtils.isHttpOrHttps(activeTab.url)

  var hasOpenedAnyWebPage by remember { mutableStateOf(false) }
  LaunchedEffect(activeTab.url) {
    if (UrlUtils.isHttpOrHttps(activeTab.url)) {
      hasOpenedAnyWebPage = true
    }
  }

  // Handle system back cleanly when BrowserScreen is active
  BackHandler(enabled = uiState.currentScreen == AppScreen.BROWSER && (uiState.activeSheet != BrowserSheet.NONE || (!isHome && activeTab.canGoBack))) {
    when {
      uiState.activeSheet != BrowserSheet.NONE -> viewModel.closeSheet()
      !isHome && activeTab.canGoBack -> viewModel.goBack()
    }
  }

  Scaffold(
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.navigationBarsPadding(),
      )
    },
    bottomBar = {
      ViaBottomToolbar(
        url = if (isHome) "" else activeTab.url,
        isLoading = activeTab.isLoading,
        progress = activeTab.progress,
        canGoBack = !isHome && activeTab.canGoBack,
        canGoForward = !isHome && activeTab.canGoForward,
        tabCount = uiState.tabs.size,
        onBack = viewModel::goBack,
        onForward = viewModel::goForward,
        onReloadOrStop = viewModel::reloadOrStop,
        onSubmitAddress = viewModel::submitAddressOrSearch,
        onOpenTabs = { viewModel.openSheet(BrowserSheet.TABS) },
        onOpenMenu = { viewModel.openSheet(BrowserSheet.MENU) },
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).statusBarsPadding(),
    ) {
      // Lazy WebView allocation: do not allocate WebView until a real HTTP/HTTPS page is visited
      if (hasOpenedAnyWebPage) {
        WebViewContainer(
          activeTabId = activeTab.id,
          initialUrl = activeTab.url,
          desktopMode = activeTab.desktopMode,
          isDarkTheme = isDarkTheme,
          viewModel = viewModel,
          modifier = Modifier.fillMaxSize(),
        )
      }

      if (isHome) {
        MinimalHomePage(
          bookmarks = uiState.bookmarks,
          onSubmitSearch = viewModel::submitAddressOrSearch,
          onOpenUrl = viewModel::navigateActiveTab,
          onOpenCookieManager = viewModel::openCookieManager,
        )
      }
    }
  }

  // Bottom Sheets
  when (uiState.activeSheet) {
    BrowserSheet.MENU -> {
      BrowserMenuSheet(
        isHttpPage = isHttp,
        isBookmarked = uiState.isCurrentUrlBookmarked,
        desktopMode = activeTab.desktopMode,
        themeMode = uiState.themeMode,
        searchEngine = uiState.searchEngine,
        onDismiss = viewModel::closeSheet,
        onOpenCookieManager = viewModel::openCookieManager,
        onToggleBookmark = viewModel::toggleCurrentPageBookmark,
        onOpenBookmarks = { viewModel.openSheet(BrowserSheet.BOOKMARKS) },
        onOpenHistory = { viewModel.openSheet(BrowserSheet.HISTORY) },
        onOpenDownloads = { viewModel.openSheet(BrowserSheet.DOWNLOADS) },
        onNewTab = { viewModel.createNewTab() },
        onGoHome = {
          viewModel.closeSheet()
          viewModel.goHome()
        },
        onToggleDesktopMode = viewModel::toggleDesktopMode,
        onCycleTheme = viewModel::cycleThemeMode,
        onCycleSearchEngine = viewModel::cycleSearchEngine,
      )
    }
    BrowserSheet.TABS -> {
      TabsBottomSheet(
        tabs = uiState.tabs,
        activeTabIndex = uiState.activeTabIndex,
        onDismiss = viewModel::closeSheet,
        onSelectTab = viewModel::switchToTab,
        onCloseTab = viewModel::closeTab,
        onNewTab = { viewModel.createNewTab() },
      )
    }
    BrowserSheet.BOOKMARKS,
    BrowserSheet.HISTORY,
    BrowserSheet.DOWNLOADS -> {
      LibraryBottomSheet(
        sheet = uiState.activeSheet,
        bookmarks = uiState.bookmarks,
        history = uiState.history,
        downloads = uiState.downloads,
        onDismiss = viewModel::closeSheet,
        onOpenUrl = { url ->
          viewModel.closeSheet()
          viewModel.navigateActiveTab(url)
        },
        onDeleteBookmark = viewModel::removeBookmark,
        onDeleteHistory = viewModel::deleteHistoryEntry,
        onClearHistory = viewModel::clearAllHistory,
      )
    }
    BrowserSheet.NONE -> Unit
  }

  // Download Confirmation Dialog
  uiState.pendingDownload?.let { pending ->
    DownloadConfirmationDialog(
      pending = pending,
      onConfirm = viewModel::confirmDownload,
      onDismiss = viewModel::dismissPendingDownload,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MinimalHomePage(
  bookmarks: List<BookmarkItem>,
  onSubmitSearch: (String) -> Unit,
  onOpenUrl: (String) -> Unit,
  onOpenCookieManager: () -> Unit,
) {
  var homeInput by remember { mutableStateOf("") }
  val focusManager = LocalFocusManager.current

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = Modifier.fillMaxSize(),
  ) {
    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = 560.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        Spacer(Modifier.height(16.dp))

        // Custom emblem + title
        Image(
          painter = painterResource(R.drawable.amix_browser_icon),
          contentDescription = stringResource(R.string.app_name),
          modifier = Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)),
        )

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = stringResource(R.string.home_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = stringResource(R.string.home_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        // Clean Home Omnibox Pill
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(28.dp),
          tonalElevation = 2.dp,
          modifier =
            Modifier.fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(28.dp)),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Default.Search,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f).padding(vertical = 10.dp)) {
              if (homeInput.isEmpty()) {
                Text(
                  text = stringResource(R.string.url_bar_hint),
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                BasicTextField(
                  value = homeInput,
                  onValueChange = { homeInput = it },
                  singleLine = true,
                  textStyle =
                    MaterialTheme.typography.bodyLarge.copy(
                      color = MaterialTheme.colorScheme.onSurface,
                    ),
                  cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                  keyboardOptions =
                    KeyboardOptions(
                      keyboardType = KeyboardType.Uri,
                      imeAction = ImeAction.Go,
                    ),
                  keyboardActions =
                    KeyboardActions(
                      onGo = {
                        if (homeInput.isNotBlank()) {
                          focusManager.clearFocus()
                          onSubmitSearch(homeInput)
                        }
                      }
                    ),
                  modifier = Modifier.fillMaxWidth().testTag("home_search_input"),
                )
              }
            }
            if (homeInput.isNotEmpty()) {
              IconButton(onClick = { homeInput = "" }) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
              }
            }
          }
        }

        // Direct Cookie Manager Shortcut Card
        Card(
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            ),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                painter = painterResource(R.drawable.ic_cookie),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
              )
              Text(
                text = stringResource(R.string.menu_cookie_manager_desc),
                style = MaterialTheme.typography.bodyMedium,
              )
            }
            Spacer(Modifier.width(8.dp))
            Button(
              onClick = onOpenCookieManager,
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("home_cookie_manager_button"),
            ) {
              Text(stringResource(R.string.home_open_cookie_manager), maxLines = 1)
            }
          }
        }

        // Quick Bookmarks Section
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = stringResource(R.string.home_quick_bookmarks),
            style = MaterialTheme.typography.titleMedium,
          )
          if (bookmarks.isEmpty()) {
            Text(
              text = stringResource(R.string.home_no_bookmarks),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              bookmarks.take(8).forEach { bookmark ->
                OutlinedButton(
                  onClick = { onOpenUrl(bookmark.url) },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Text(
                    text = bookmark.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ViaBottomToolbar(
  url: String,
  isLoading: Boolean,
  progress: Int,
  canGoBack: Boolean,
  canGoForward: Boolean,
  tabCount: Int,
  onBack: () -> Unit,
  onForward: () -> Unit,
  onReloadOrStop: () -> Unit,
  onSubmitAddress: (String) -> Unit,
  onOpenTabs: () -> Unit,
  onOpenMenu: () -> Unit,
) {
  var addressText by remember(url) { mutableStateOf(url) }
  var isEditing by remember { mutableStateOf(false) }
  val focusManager = LocalFocusManager.current
  val isHttps = UrlUtils.isHttps(url)
  val isHttp = UrlUtils.isHttpOrHttps(url)

  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 3.dp,
    modifier = Modifier.fillMaxWidth().imePadding().navigationBarsPadding(),
  ) {
    Column {
      if (isLoading) {
        LinearProgressIndicator(
          progress = { (progress.coerceIn(0, 100)) / 100f },
          modifier = Modifier.fillMaxWidth().height(2.dp),
        )
      } else {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
      }

      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          enabled = canGoBack,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("nav_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.cd_back),
          )
        }

        IconButton(
          onClick = onForward,
          enabled = canGoForward,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("nav_forward_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = stringResource(R.string.cd_forward),
          )
        }

        // Compact Omnibox Pill
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
          shape = RoundedCornerShape(22.dp),
          modifier = Modifier.weight(1f).height(44.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (isHttp) {
              Icon(
                painter = painterResource(R.drawable.ic_lock),
                contentDescription =
                  stringResource(
                    if (isHttps) R.string.cd_https_secure else R.string.cd_http_insecure,
                  ),
                tint =
                  if (isHttps) {
                    MaterialTheme.colorScheme.primary
                  } else {
                    MaterialTheme.colorScheme.tertiary
                  },
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
            }

            Box(modifier = Modifier.weight(1f)) {
              if (addressText.isEmpty()) {
                Text(
                  text = stringResource(R.string.url_bar_hint),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                BasicTextField(
                  value = addressText,
                  onValueChange = { addressText = it },
                  singleLine = true,
                  textStyle =
                    MaterialTheme.typography.bodyMedium.copy(
                      color = MaterialTheme.colorScheme.onSurface,
                    ),
                  cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                  keyboardOptions =
                    KeyboardOptions(
                      keyboardType = KeyboardType.Uri,
                      imeAction = ImeAction.Go,
                    ),
                  keyboardActions =
                    KeyboardActions(
                      onGo = {
                        focusManager.clearFocus()
                        isEditing = false
                        onSubmitAddress(addressText)
                      }
                    ),
                  modifier =
                    Modifier.fillMaxWidth()
                      .onFocusChanged { focusState ->
                        isEditing = focusState.isFocused
                      }
                      .testTag("omnibox_input"),
                )
              }
            }

            if (isEditing && addressText.isNotEmpty()) {
              IconButton(
                onClick = { addressText = "" },
                modifier = Modifier.size(36.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Close,
                  contentDescription = stringResource(R.string.close),
                  modifier = Modifier.size(18.dp),
                )
              }
            } else if (isHttp) {
              IconButton(
                onClick = onReloadOrStop,
                modifier = Modifier.size(36.dp).testTag("omnibox_reload_stop"),
              ) {
                Icon(
                  imageVector = if (isLoading) Icons.Default.Close else Icons.Default.Refresh,
                  contentDescription =
                    stringResource(if (isLoading) R.string.cd_stop else R.string.cd_reload),
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }

        // Tabs Count Badge Button
        IconButton(
          onClick = onOpenTabs,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("nav_tabs_button"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(22.dp)
                .border(1.8.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(6.dp)),
          ) {
            Text(
              text = if (tabCount > 99) "99" else tabCount.toString(),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        // Main Menu Button
        IconButton(
          onClick = onOpenMenu,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("nav_menu_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Menu,
            contentDescription = stringResource(R.string.cd_menu),
          )
        }
      }
    }
  }
}
