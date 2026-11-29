package com.example

import com.example.data.model.SearchEngine
import com.example.data.url.UrlUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlUtilsTest {

  @Test
  fun `normalizeInput upgrades bare domain to https`() {
    assertEquals("https://example.com", UrlUtils.normalizeInput("example.com", SearchEngine.DUCKDUCKGO))
  }

  @Test
  fun `normalizeInput keeps http for localhost and IP`() {
    assertEquals("http://localhost:8080", UrlUtils.normalizeInput("localhost:8080", SearchEngine.DUCKDUCKGO))
    assertEquals("http://192.168.1.10", UrlUtils.normalizeInput("192.168.1.10", SearchEngine.DUCKDUCKGO))
  }

  @Test
  fun `normalizeInput treats spaces or javascript scheme as search query`() {
    val search = UrlUtils.normalizeInput("android cookie manager", SearchEngine.DUCKDUCKGO)
    assertTrue(search.startsWith("https://duckduckgo.com/?q="))

    val blockedJs = UrlUtils.normalizeInput("javascript:alert(1)", SearchEngine.DUCKDUCKGO)
    assertTrue(blockedJs.startsWith("https://duckduckgo.com/?q="))
  }

  @Test
  fun `extractHost returns clean host only for http and https`() {
    assertEquals("developer.android.com", UrlUtils.extractHost("https://developer.android.com/guide"))
    assertEquals("", UrlUtils.extractHost(UrlUtils.HOME_URL))
    assertFalse(UrlUtils.isHttpOrHttps(UrlUtils.HOME_URL))
  }
}
