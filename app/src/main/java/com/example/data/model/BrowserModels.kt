package com.example.data.model

data class CookieItem(
  val id: String,
  val name: String,
  val value: String,
  val domain: String?,
  val path: String?,
  val expiresDisplay: String?,
  val isSessionCookie: Boolean,
  val isSecure: Boolean?,
  val isHttpOnly: Boolean?,
  val sameSite: String?,
  val fromDetailedApi: Boolean,
)

data class CookieInspectionResult(
  val targetUrl: String,
  val host: String,
  val isInspectableHttpUrl: Boolean,
  val cookies: List<CookieItem>,
  val detailedInfoSupported: Boolean,
  val fallbackUsed: Boolean,
  val webViewVersion: String?,
  val errorMessage: String? = null,
)

enum class CookieFilter {
  ALL,
  SECURE,
  HTTP_ONLY,
  SESSION,
  PERSISTENT,
}

data class BrowserTab(
  val id: String,
  val url: String,
  val title: String,
  val isLoading: Boolean = false,
  val progress: Int = 0,
  val canGoBack: Boolean = false,
  val canGoForward: Boolean = false,
  val desktopMode: Boolean = false,
)

data class BookmarkItem(
  val id: Long,
  val title: String,
  val url: String,
  val createdAt: Long,
)

data class HistoryItem(
  val id: Long,
  val title: String,
  val url: String,
  val visitedAt: Long,
)

data class DownloadItem(
  val id: Long,
  val fileName: String,
  val url: String,
  val host: String,
  val startedAt: Long,
)

enum class AppThemeMode(val storageKey: String) {
  SYSTEM("system"),
  LIGHT("light"),
  DARK("dark");

  companion object {
    fun fromKey(key: String?): AppThemeMode =
      entries.firstOrNull { it.storageKey == key } ?: SYSTEM
  }
}

enum class SearchEngine(val label: String, val searchUrlTemplate: String) {
  DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
  GOOGLE("Google", "https://www.google.com/search?q=%s"),
  STARTPAGE("Startpage", "https://www.startpage.com/do/search?q=%s"),
  BING("Bing", "https://www.bing.com/search?q=%s");

  companion object {
    fun fromName(name: String?): SearchEngine =
      entries.firstOrNull { it.name == name } ?: DUCKDUCKGO
  }
}
