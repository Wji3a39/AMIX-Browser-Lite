package com.example.data.url

import com.example.data.model.SearchEngine
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

object UrlUtils {

  const val HOME_URL = "amix://home"

  private val DOMAIN_OR_IP_REGEX =
    Regex(
      "^(?:localhost|(?:\\d{1,3}\\.){3}\\d{1,3}|(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,})(?::\\d{1,5})?(?:/.*)?$"
    )

  fun isHomeUrl(url: String?): Boolean = url.isNullOrBlank() || url == HOME_URL || url == "about:blank"

  fun isHttpOrHttps(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val lower = url.trim().lowercase(Locale.US)
    return lower.startsWith("http://") || lower.startsWith("https://")
  }

  fun isHttps(url: String?): Boolean =
    url?.trim()?.lowercase(Locale.US)?.startsWith("https://") == true

  fun extractHost(url: String?): String {
    if (url.isNullOrBlank() || !isHttpOrHttps(url)) return ""
    return runCatching { URI(url).host.orEmpty() }.getOrDefault("")
  }

  /**
   * Normalizes user omnibox input into a safe URL or search query URL.
   * Rejects dangerous inline schemes like javascript: or file: entered manually.
   */
  fun normalizeInput(rawInput: String, searchEngine: SearchEngine): String {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) return HOME_URL

    val lower = trimmed.lowercase(Locale.US)
    if (lower.startsWith("javascript:") || lower.startsWith("file:") || lower.startsWith("data:")) {
      return buildSearchUrl(trimmed, searchEngine)
    }

    if (lower == HOME_URL) return HOME_URL

    if (lower.startsWith("http://") || lower.startsWith("https://")) {
      return trimmed
    }

    if (!trimmed.contains(' ') && DOMAIN_OR_IP_REGEX.matches(trimmed)) {
      val useHttp = lower.startsWith("localhost") || lower.matches(Regex("^(?:\\d{1,3}\\.){3}\\d{1,3}.*"))
      return if (useHttp) "http://$trimmed" else "https://$trimmed"
    }

    return buildSearchUrl(trimmed, searchEngine)
  }

  fun buildSearchUrl(query: String, searchEngine: SearchEngine): String {
    val encoded = URLEncoder.encode(query.trim(), "UTF-8")
    return searchEngine.searchUrlTemplate.replace("%s", encoded)
  }
}
