package com.example.data.storage

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.data.model.BookmarkItem
import com.example.data.model.HistoryItem

/**
 * Minimal dependency-free local SQLite storage for bookmarks and browsing history.
 * Never stores cookies or authentication tokens.
 */
class BrowserDatabaseHelper(context: Context) :
  SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

  override fun onCreate(db: SQLiteDatabase) {
    db.execSQL(
      """
      CREATE TABLE $TABLE_BOOKMARKS (
        $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
        $COL_TITLE TEXT NOT NULL,
        $COL_URL TEXT NOT NULL UNIQUE,
        $COL_CREATED_AT INTEGER NOT NULL
      )
      """.trimIndent()
    )
    db.execSQL(
      """
      CREATE TABLE $TABLE_HISTORY (
        $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
        $COL_TITLE TEXT NOT NULL,
        $COL_URL TEXT NOT NULL,
        $COL_VISITED_AT INTEGER NOT NULL
      )
      """.trimIndent()
    )
    db.execSQL("CREATE INDEX idx_history_visited ON $TABLE_HISTORY($COL_VISITED_AT DESC)")
  }

  override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
    db.execSQL("DROP TABLE IF EXISTS $TABLE_BOOKMARKS")
    db.execSQL("DROP TABLE IF EXISTS $TABLE_HISTORY")
    onCreate(db)
  }

  fun getBookmarks(): List<BookmarkItem> {
    val items = mutableListOf<BookmarkItem>()
    readableDatabase.rawQuery(
      "SELECT $COL_ID, $COL_TITLE, $COL_URL, $COL_CREATED_AT FROM $TABLE_BOOKMARKS ORDER BY $COL_CREATED_AT DESC",
      null,
    ).use { cursor ->
      while (cursor.moveToNext()) {
        items.add(
          BookmarkItem(
            id = cursor.getLong(0),
            title = cursor.getString(1),
            url = cursor.getString(2),
            createdAt = cursor.getLong(3),
          )
        )
      }
    }
    return items
  }

  fun isBookmarked(url: String): Boolean {
    readableDatabase.rawQuery(
      "SELECT 1 FROM $TABLE_BOOKMARKS WHERE $COL_URL = ? LIMIT 1",
      arrayOf(url),
    ).use { cursor ->
      return cursor.moveToFirst()
    }
  }

  fun addBookmark(title: String, url: String) {
    val values = ContentValues().apply {
      put(COL_TITLE, title.ifBlank { url })
      put(COL_URL, url)
      put(COL_CREATED_AT, System.currentTimeMillis())
    }
    writableDatabase.insertWithOnConflict(
      TABLE_BOOKMARKS,
      null,
      values,
      SQLiteDatabase.CONFLICT_REPLACE,
    )
  }

  fun removeBookmarkByUrl(url: String) {
    writableDatabase.delete(TABLE_BOOKMARKS, "$COL_URL = ?", arrayOf(url))
  }

  fun addHistoryEntry(title: String, url: String) {
    val db = writableDatabase
    db.beginTransaction()
    try {
      val values = ContentValues().apply {
        put(COL_TITLE, title.ifBlank { url })
        put(COL_URL, url)
        put(COL_VISITED_AT, System.currentTimeMillis())
      }
      db.insert(TABLE_HISTORY, null, values)
      // Cap history at MAX_HISTORY_ENTRIES to keep storage footprint minimal.
      db.execSQL(
        """
        DELETE FROM $TABLE_HISTORY
        WHERE $COL_ID NOT IN (
          SELECT $COL_ID FROM $TABLE_HISTORY ORDER BY $COL_VISITED_AT DESC LIMIT $MAX_HISTORY_ENTRIES
        )
        """.trimIndent()
      )
      db.setTransactionSuccessful()
    } finally {
      db.endTransaction()
    }
  }

  fun getHistory(limit: Int = 200): List<HistoryItem> {
    val items = mutableListOf<HistoryItem>()
    readableDatabase.rawQuery(
      "SELECT $COL_ID, $COL_TITLE, $COL_URL, $COL_VISITED_AT FROM $TABLE_HISTORY ORDER BY $COL_VISITED_AT DESC LIMIT ?",
      arrayOf(limit.toString()),
    ).use { cursor ->
      while (cursor.moveToNext()) {
        items.add(
          HistoryItem(
            id = cursor.getLong(0),
            title = cursor.getString(1),
            url = cursor.getString(2),
            visitedAt = cursor.getLong(3),
          )
        )
      }
    }
    return items
  }

  fun deleteHistoryItem(id: Long) {
    writableDatabase.delete(TABLE_HISTORY, "$COL_ID = ?", arrayOf(id.toString()))
  }

  fun clearHistory() {
    writableDatabase.delete(TABLE_HISTORY, null, null)
  }

  companion object {
    private const val DATABASE_NAME = "amix_browser_local.db"
    private const val DATABASE_VERSION = 1
    private const val MAX_HISTORY_ENTRIES = 500

    private const val TABLE_BOOKMARKS = "bookmarks"
    private const val TABLE_HISTORY = "history"

    private const val COL_ID = "id"
    private const val COL_TITLE = "title"
    private const val COL_URL = "url"
    private const val COL_CREATED_AT = "created_at"
    private const val COL_VISITED_AT = "visited_at"
  }
}
