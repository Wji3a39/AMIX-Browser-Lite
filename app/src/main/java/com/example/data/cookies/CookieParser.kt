package com.example.data.cookies

import com.example.data.model.CookieItem
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object CookieParser {

  private const val EPOCH_EXPIRY = "Thu, 01 Jan 1970 00:00:00 GMT"

  /**
   * Parses a single Set-Cookie formatted entry returned by CookieManagerCompat.getCookieInfo().
   * Never throws on malformed input and never logs cookie values.
   */
  fun parseSetCookieHeader(
    setCookieLine: String,
    fallbackHost: String? = null,
    indexHint: Int = 0,
  ): CookieItem? {
    val trimmedLine = setCookieLine.trim()
    if (trimmedLine.isEmpty()) return null

    val segments = trimmedLine.split(';')
    val nameValueSegment = segments.firstOrNull()?.trim().orEmpty()
    val eqIndex = nameValueSegment.indexOf('=')
    if (eqIndex <= 0) return null

    val name = nameValueSegment.substring(0, eqIndex).trim()
    if (name.isEmpty()) return null
    val value = nameValueSegment.substring(eqIndex + 1).trim()

    var domain: String? = null
    var path: String? = null
    var expiresDisplay: String? = null
    var maxAgeSeconds: Long? = null
    var isSecure = false
    var isHttpOnly = false
    var sameSite: String? = null

    for (i in 1 until segments.size) {
      val attr = segments[i].trim()
      if (attr.isEmpty()) continue

      val attrEq = attr.indexOf('=')
      val attrName = if (attrEq >= 0) attr.substring(0, attrEq).trim() else attr
      val attrVal = if (attrEq >= 0) attr.substring(attrEq + 1).trim() else ""

      when (attrName.lowercase(Locale.US)) {
        "domain" -> if (attrVal.isNotEmpty()) domain = attrVal
        "path" -> if (attrVal.isNotEmpty()) path = attrVal
        "expires" -> if (attrVal.isNotEmpty()) expiresDisplay = attrVal
        "max-age" -> maxAgeSeconds = attrVal.toLongOrNull()
        "secure" -> isSecure = true
        "httponly" -> isHttpOnly = true
        "samesite" -> if (attrVal.isNotEmpty()) sameSite = normalizeSameSite(attrVal)
      }
    }

    val resolvedExpires =
      when {
        expiresDisplay != null -> expiresDisplay
        maxAgeSeconds != null -> formatMaxAge(maxAgeSeconds)
        else -> null
      }
    val isSession = (expiresDisplay == null && maxAgeSeconds == null)

    val effectiveDomain = domain ?: fallbackHost
    val effectivePath = path ?: "/"
    val id = "${name}|${effectiveDomain.orEmpty()}|${effectivePath}|$indexHint"

    return CookieItem(
      id = id,
      name = name,
      value = value,
      domain = effectiveDomain,
      path = effectivePath,
      expiresDisplay = resolvedExpires,
      isSessionCookie = isSession,
      isSecure = isSecure,
      isHttpOnly = isHttpOnly,
      sameSite = sameSite,
      fromDetailedApi = true,
    )
  }

  /**
   * Fallback parser for standard CookieManager.getCookie(url) ("name1=val1; name2=val2").
   * Attributes (domain, path, expiration, Secure, HttpOnly) are not exposed by getCookie().
   */
  fun parseCookieHeaderFallback(cookieHeader: String?, host: String?): List<CookieItem> {
    if (cookieHeader.isNullOrBlank()) return emptyList()
    val results = mutableListOf<CookieItem>()
    val parts = cookieHeader.split(';')
    parts.forEachIndexed { idx, rawPart ->
      val part = rawPart.trim()
      if (part.isEmpty()) return@forEachIndexed
      val eqIndex = part.indexOf('=')
      if (eqIndex <= 0) return@forEachIndexed
      val name = part.substring(0, eqIndex).trim()
      if (name.isEmpty()) return@forEachIndexed
      val value = part.substring(eqIndex + 1).trim()
      results.add(
        CookieItem(
          id = "${name}|${host.orEmpty()}|fallback|$idx",
          name = name,
          value = value,
          domain = host,
          path = null,
          expiresDisplay = null,
          isSessionCookie = false,
          isSecure = null,
          isHttpOnly = null,
          sameSite = null,
          fromDetailedApi = false,
        )
      )
    }
    return results
  }

  /**
   * Builds safe (targetUrl, Set-Cookie) deletion commands for CookieManager.setCookie().
   * Respects RFC 6265bis __Host- and __Secure- prefix rules and host-only vs domain cookies.
   */
  fun buildDeletionCandidates(cookie: CookieItem, pageUrl: String): List<Pair<String, String>> {
    val parsedUri = runCatching { URI(pageUrl) }.getOrNull()
    val pageScheme = parsedUri?.scheme?.lowercase(Locale.US)?.takeIf { it == "http" || it == "https" } ?: "https"
    val pageHost = parsedUri?.host?.lowercase(Locale.US).orEmpty()
    val pagePath = parsedUri?.rawPath?.takeIf { it.isNotEmpty() } ?: "/"

    if (pageHost.isEmpty() && cookie.domain.isNullOrBlank()) return emptyList()

    val candidates = LinkedHashSet<Pair<String, String>>()
    val name = cookie.name

    // RFC 6265bis __Host- cookies: MUST use https, Path=/, Secure, and NO Domain attribute.
    if (name.startsWith("__Host-")) {
      val hostToUse = cookie.domain?.trimStart('.')?.takeIf { it.isNotEmpty() } ?: pageHost
      val secureUrl = "https://$hostToUse/"
      candidates.add(secureUrl to "$name=; Expires=$EPOCH_EXPIRY; Max-Age=0; Path=/; Secure")
      return candidates.toList()
    }

    val requiresSecure = cookie.isSecure == true || name.startsWith("__Secure-")
    val primaryScheme = if (requiresSecure || pageScheme == "https") "https" else "http"
    val pathCandidates = LinkedHashSet<String>().apply {
      cookie.path?.takeIf { it.isNotEmpty() }?.let { add(it) }
      add("/")
      if (pagePath != "/") {
        add(pagePath)
        val lastSlash = pagePath.lastIndexOf('/')
        if (lastSlash > 0) add(pagePath.substring(0, lastSlash + 1))
      }
    }

    if (cookie.fromDetailedApi) {
      val targetPath = cookie.path ?: "/"
      val secureSuffix = if (requiresSecure) "; Secure" else ""
      val cookieDomain = cookie.domain?.trim()
      val hostForUrl = cookieDomain?.trimStart('.')?.takeIf { it.isNotEmpty() } ?: pageHost
      val baseUrl = "$primaryScheme://$hostForUrl$targetPath"

      if (!cookieDomain.isNullOrEmpty() && cookieDomain.startsWith(".")) {
        candidates.add(
          baseUrl to "$name=; Expires=$EPOCH_EXPIRY; Max-Age=0; Path=$targetPath; Domain=$cookieDomain$secureSuffix"
        )
        candidates.add(baseUrl to "$name=; Expires=$EPOCH_EXPIRY; Max-Age=0; Path=$targetPath$secureSuffix")
      } else {
        // Host-only cookie first (omits Domain attribute), then explicit Domain fallback.
        candidates.add(baseUrl to "$name=; Expires=$EPOCH_EXPIRY; Max-Age=0; Path=$targetPath$secureSuffix")
        if (!cookieDomain.isNullOrEmpty()) {
          candidates.add(
            baseUrl to "$name=; Expires=$EPOCH_EXPIRY; Max-Age=0; Path=$targetPath; Domain=$cookieDomain$secureSuffix"
          )
        }
      }
    } else {
      // Fallback mode: domain, path, and Secure flag are unknown, so generate safe variants.
      val domainVariants = buildHostDomainVariants(pageHost)
      val schemes = if (requiresSecure) listOf("https") else listOf(primaryScheme, "http").distinct()
      for (scheme in schemes) {
        val secureSuffix = if (scheme == "https") "; Secure" else ""
        for (path in pathCandidates) {
          val url = "$scheme://$pageHost$path"
          // Host-only variant (no Domain)
          candidates.add(url to "$name=; Expires=$EPOCH_EXPIRY; Max-Age=0; Path=$path$secureSuffix")
          if (scheme == "https") {
            candidates.add(url to "$name=; Expires=$EPOCH_EXPIRY; Max-Age=0; Path=$path")
          }
          // Domain variants
          for (dom in domainVariants) {
            candidates.add(url to "$name=; Expires=$EPOCH_EXPIRY; Max-Age=0; Path=$path; Domain=$dom$secureSuffix")
            if (scheme == "https") {
              candidates.add(url to "$name=; Expires=$EPOCH_EXPIRY; Max-Age=0; Path=$path; Domain=$dom")
            }
          }
        }
      }
    }

    return candidates.toList()
  }

  private fun buildHostDomainVariants(host: String): List<String> {
    if (host.isEmpty()) return emptyList()
    val variants = LinkedHashSet<String>()
    variants.add(host)
    variants.add(".$host")
    val labels = host.split('.')
    if (labels.size >= 3) {
      val parent = labels.drop(1).joinToString(".")
      variants.add(parent)
      variants.add(".$parent")
    }
    return variants.toList()
  }

  private fun normalizeSameSite(raw: String): String =
    when (raw.lowercase(Locale.US)) {
      "lax" -> "Lax"
      "strict" -> "Strict"
      "none" -> "None"
      else -> raw
    }

  private fun formatMaxAge(seconds: Long): String {
    if (seconds <= 0L) return "Expired (Max-Age=0)"
    val expiryMillis = System.currentTimeMillis() + seconds * 1000L
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US).apply {
      timeZone = TimeZone.getTimeZone("UTC")
    }
    return sdf.format(Date(expiryMillis))
  }
}
