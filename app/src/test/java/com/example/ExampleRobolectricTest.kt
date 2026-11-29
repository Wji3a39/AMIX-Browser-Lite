package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.storage.BrowserDatabaseHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Amix Browser", appName)
  }

  @Test
  fun `bookmarks and history persist via SQLite helper`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = BrowserDatabaseHelper(context)
    try {
      db.addBookmark("Example", "https://example.com")
      assertTrue(db.isBookmarked("https://example.com"))
      assertEquals(1, db.getBookmarks().size)

      db.removeBookmarkByUrl("https://example.com")
      assertFalse(db.isBookmarked("https://example.com"))

      db.addHistoryEntry("Example", "https://example.com")
      assertEquals(1, db.getHistory().size)

      db.clearHistory()
      assertTrue(db.getHistory().isEmpty())
    } finally {
      db.close()
    }
  }
}
