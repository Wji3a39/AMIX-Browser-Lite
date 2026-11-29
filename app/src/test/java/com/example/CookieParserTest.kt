package com.example

import com.example.data.cookies.CookieParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CookieParserTest {

  @Test
  fun `parseSetCookieHeader extracts all attributes accurately`() {
    val raw =
      "session_id=abc123==; Domain=.example.com; Path=/app; Expires=Wed, 21 Oct 2030 07:28:00 GMT; Secure; HttpOnly; SameSite=Lax"
    val item = CookieParser.parseSetCookieHeader(raw, fallbackHost = "sub.example.com")!!

    assertEquals("session_id", item.name)
    assertEquals("abc123==", item.value)
    assertEquals(".example.com", item.domain)
    assertEquals("/app", item.path)
    assertEquals("Wed, 21 Oct 2030 07:28:00 GMT", item.expiresDisplay)
    assertFalse(item.isSessionCookie)
    assertEquals(true, item.isSecure)
    assertEquals(true, item.isHttpOnly)
    assertEquals("Lax", item.sameSite)
    assertTrue(item.fromDetailedApi)
  }

  @Test
  fun `parseSetCookieHeader handles session cookie without expires`() {
    val raw = "prefs=dark; Path=/"
    val item = CookieParser.parseSetCookieHeader(raw, fallbackHost = "example.org")!!

    assertEquals("prefs", item.name)
    assertEquals("dark", item.value)
    assertEquals("example.org", item.domain)
    assertEquals("/", item.path)
    assertNull(item.expiresDisplay)
    assertTrue(item.isSessionCookie)
    assertEquals(false, item.isSecure)
    assertEquals(false, item.isHttpOnly)
  }

  @Test
  fun `parseCookieHeaderFallback splits cookies without inventing attributes`() {
    val raw = "a=1; b=hello=world; c=xyz"
    val list = CookieParser.parseCookieHeaderFallback(raw, host = "test.local")

    assertEquals(3, list.size)
    assertEquals("a", list[0].name)
    assertEquals("1", list[0].value)
    assertEquals("b", list[1].name)
    assertEquals("hello=world", list[1].value)
    assertFalse(list[0].fromDetailedApi)
    assertNull(list[0].path)
    assertNull(list[0].isSecure)
    assertNull(list[0].isHttpOnly)
  }

  @Test
  fun `buildDeletionCandidates respects __Host- prefix rules`() {
    val hostCookie =
      CookieParser.parseSetCookieHeader(
        "__Host-token=secret; Path=/; Secure; HttpOnly",
        fallbackHost = "app.example.com",
      )!!

    val candidates = CookieParser.buildDeletionCandidates(hostCookie, "https://app.example.com/dashboard")
    assertEquals(1, candidates.size)
    val (url, header) = candidates.first()
    assertEquals("https://app.example.com/", url)
    assertTrue(header.contains("Path=/"))
    assertTrue(header.contains("Secure"))
    assertTrue(header.contains("Max-Age=0"))
    assertFalse(header.contains("Domain="))
  }

  @Test
  fun `buildDeletionCandidates generates domain and host-only variants for fallback cookies`() {
    val fallbackCookie = CookieParser.parseCookieHeaderFallback("sid=123", "sub.example.com").first()
    val candidates = CookieParser.buildDeletionCandidates(fallbackCookie, "https://sub.example.com/path")

    assertTrue(candidates.any { it.second.contains("Domain=.example.com") })
    assertTrue(candidates.any { !it.second.contains("Domain=") })
  }
}
