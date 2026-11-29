package com.example.data.storage

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.AppThemeMode
import com.example.data.model.SearchEngine

class BrowserPreferences(context: Context) {

  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun getThemeMode(): AppThemeMode =
    AppThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.storageKey))

  fun setThemeMode(mode: AppThemeMode) {
    prefs.edit().putString(KEY_THEME_MODE, mode.storageKey).apply()
  }

  fun getSearchEngine(): SearchEngine =
    SearchEngine.fromName(prefs.getString(KEY_SEARCH_ENGINE, SearchEngine.DUCKDUCKGO.name))

  fun setSearchEngine(engine: SearchEngine) {
    prefs.edit().putString(KEY_SEARCH_ENGINE, engine.name).apply()
  }

  companion object {
    private const val PREFS_NAME = "amix_browser_prefs"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_SEARCH_ENGINE = "search_engine"
  }
}
