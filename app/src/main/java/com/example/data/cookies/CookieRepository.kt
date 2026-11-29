package com.example.data.cookies

import android.content.Context
import android.webkit.CookieManager
import androidx.webkit.CookieManagerCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.data.model.CookieInspectionResult
import com.example.data.model.CookieItem
import com.example.data.url.UrlUtils
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Local-only WebView Cookie repository.
 * Security invariants:
 * - Never logs cookie values.
 * - Never transmits cookies over the network.
 * - Verifies WebViewFeature.GET_COOKIE_INFO at runtime and falls back safely.
 */
class CookieRepository(private val appContext: Context) {

  private fun getCookieManagerOrNull(): CookieManager? =
    runCatching { CookieManager.getInstance() }.getOrNull()

  fun getWebViewVersionName(): String? =
    runCatching {
      val pkg = WebViewCompat.getCurrentWebViewPackage(appContext)
      pkg?.versionName
    }.getOrNull()

  fun isGetCookieInfoSupported(): Boolean =
    runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.GET_COOKIE_INFO) }
      .getOrDefault(false)

  suspend fun inspectCookies(url: String): CookieInspectionResult =
    withContext(Dispatchers.IO) {
      val webViewVersion = getWebViewVersionName()
      val isHttp = UrlUtils.isHttpOrHttps(url)
      val host = UrlUtils.extractHost(url)

      if (!isHttp) {
        return@withContext CookieInspectionResult(
          targetUrl = url,
          host = host,
          isInspectableHttpUrl = false,
          cookies = emptyList(),
          detailedInfoSupported = isGetCookieInfoSupported(),
          fallbackUsed = false,
          webViewVersion = webViewVersion,
        )
      }

      val cookieManager =
        getCookieManagerOrNull()
          ?: return@withContext CookieInspectionResult(
            targetUrl = url,
            host = host,
            isInspectableHttpUrl = true,
            cookies = emptyList(),
            detailedInfoSupported = false,
            fallbackUsed = true,
            webViewVersion = webViewVersion,
            errorMessage = "WebView CookieManager is unavailable on this device.",
          )

      val detailedSupported = isGetCookieInfoSupported()
      var fallbackUsed = !detailedSupported

      val cookies: List<CookieItem> =
        if (detailedSupported) {
          val detailedList =
            runCatching { CookieManagerCompat.getCookieInfo(cookieManager, url) }
              .getOrNull()

          if (detailedList != null) {
            val parsedDetailed =
              detailedList.mapIndexedNotNull { idx, rawSetCookie ->
                CookieParser.parseSetCookieHeader(
                  setCookieLine = rawSetCookie,
                  fallbackHost = host.ifEmpty { null },
                  indexHint = idx,
                )
              }
            if (parsedDetailed.isNotEmpty()) {
              parsedDetailed
            } else {
              // Check basic getCookie() in case WebView returned empty list while cookies exist.
              val basicHeader = runCatching { cookieManager.getCookie(url) }.getOrNull()
              val basicParsed = CookieParser.parseCookieHeaderFallback(basicHeader, host.ifEmpty { null })
              if (basicParsed.isNotEmpty()) {
                fallbackUsed = true
                basicParsed
              } else {
                emptyList()
              }
            }
          } else {
            fallbackUsed = true
            val basicHeader = runCatching { cookieManager.getCookie(url) }.getOrNull()
            CookieParser.parseCookieHeaderFallback(basicHeader, host.ifEmpty { null })
          }
        } else {
          val basicHeader = runCatching { cookieManager.getCookie(url) }.getOrNull()
          CookieParser.parseCookieHeaderFallback(basicHeader, host.ifEmpty { null })
        }

      CookieInspectionResult(
        targetUrl = url,
        host = host,
        isInspectableHttpUrl = true,
        cookies = cookies,
        detailedInfoSupported = detailedSupported,
        fallbackUsed = fallbackUsed,
        webViewVersion = webViewVersion,
      )
    }

  /**
   * Deletes an individual cookie safely by setting an expired replacement cookie and flushing.
   * Returns true if the cookie is no longer present upon re-inspection.
   */
  suspend fun deleteCookie(targetUrl: String, cookie: CookieItem): Boolean =
    withContext(Dispatchers.IO) {
      val cookieManager = getCookieManagerOrNull() ?: return@withContext false
      if (!UrlUtils.isHttpOrHttps(targetUrl)) return@withContext false

      val candidates = CookieParser.buildDeletionCandidates(cookie, targetUrl)
      if (candidates.isEmpty()) return@withContext false

      for ((url, header) in candidates) {
        runCatching {
          setCookieAsync(cookieManager, url, header)
        }
      }
      runCatching { cookieManager.flush() }

      val remaining = inspectCookies(targetUrl).cookies
      remaining.none {
        it.name == cookie.name &&
          (cookie.domain == null || it.domain == null || it.domain.equals(cookie.domain, ignoreCase = true)) &&
          (cookie.path == null || it.path == null || it.path == cookie.path)
      }
    }

  /**
   * Clears all cookies matching the given website URL.
   */
  suspend fun clearSiteCookies(targetUrl: String): Boolean =
    withContext(Dispatchers.IO) {
      val cookieManager = getCookieManagerOrNull() ?: return@withContext false
      if (!UrlUtils.isHttpOrHttps(targetUrl)) return@withContext false

      val current = inspectCookies(targetUrl).cookies
      for (cookie in current) {
        val candidates = CookieParser.buildDeletionCandidates(cookie, targetUrl)
        for ((url, header) in candidates) {
          runCatching { setCookieAsync(cookieManager, url, header) }
        }
      }
      runCatching { cookieManager.flush() }

      val after = inspectCookies(targetUrl).cookies
      after.isEmpty()
    }

  /**
   * Clears all cookies across all sites in WebView asynchronously via CookieManager.removeAllCookies().
   */
  suspend fun clearAllCookies(): Boolean =
    withContext(Dispatchers.Main) {
      val cookieManager = getCookieManagerOrNull() ?: return@withContext false
      val result =
        suspendCancellableCoroutine<Boolean> { cont ->
          try {
            cookieManager.removeAllCookies { removed ->
              if (cont.isActive) cont.resume(removed)
            }
          } catch (_: Throwable) {
            if (cont.isActive) cont.resume(false)
          }
        }
      runCatching { cookieManager.flush() }
      result
    }

  private suspend fun setCookieAsync(
    cookieManager: CookieManager,
    url: String,
    value: String,
  ): Boolean =
    suspendCancellableCoroutine { cont ->
      try {
        cookieManager.setCookie(url, value) { accepted ->
          if (cont.isActive) cont.resume(accepted)
        }
      } catch (_: Throwable) {
        if (cont.isActive) cont.resume(false)
      }
    }
}
