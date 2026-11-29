# Amix Browser Lite

A lightweight, minimalist Android browser inspired by Via Browser with a first-class, privacy-focused built-in **Cookie Manager**.

## Architecture

- **UI Layer (`ui/screens/`, `ui/components/`, `ui/theme/`)**: Jetpack Compose + Material 3 with a Via-style bottom omnibox toolbar, single-screen overlay navigation for instant switching to the Cookie Manager without reloading pages, and full English + Arabic (`values-ar`) RTL support.
- **State Layer (`ui/state/BrowserViewModel.kt`)**: MVVM state management using `StateFlow` and imperative `SharedFlow` WebView commands. Reuses a single `WebView` instance across tabs by saving/restoring per-tab state `Bundle`s on switch and lazily allocating the `WebView` only after leaving the home screen.
- **Cookie Layer (`data/cookies/`)**:
  - `CookieRepository`: Checks `WebViewFeature.isFeatureSupported(WebViewFeature.GET_COOKIE_INFO)` at runtime and uses `CookieManagerCompat.getCookieInfo()` when supported, gracefully falling back to `CookieManager.getCookie()` on older WebView/Android versions.
  - `CookieParser`: Parses `Set-Cookie` attributes (`Domain`, `Path`, `Expires`, `Max-Age`, `Secure`, `HttpOnly`, `SameSite`) and builds RFC 6265bis-compliant deletion headers (`__Host-`, `__Secure-`, host-only vs domain cookies).
  - Security: Cookie values are masked by default in the UI, never logged, never backed up (`android:allowBackup="false"`), and never transmitted to any server.
- **Local Storage (`data/storage/`)**: Dependency-free `SQLiteOpenHelper` (`BrowserDatabaseHelper`) for bookmarks and capped browsing history, plus `SharedPreferences` (`BrowserPreferences`) for theme and search engine selection.

## Build Instructions

1. Ensure Android SDK (Compile SDK 36, Min SDK 24) and JDK 11+ are configured.
2. Run unit and Robolectric tests:
   ```bash
   gradle :app:testDebugUnitTest
   ```
3. Build the Debug APK:
   ```bash
   gradle :app:assembleDebug
   ```
   Output APK path: `app/build/outputs/apk/debug/app-debug.apk`
4. Build the Release APK:
   ```bash
   gradle :app:assembleRelease
   ```

## Performance Testing Checklist

- **Cold Startup & Lazy WebView**: Launch the app and verify the Home screen renders immediately without allocating a `WebView` process until an `http://` or `https://` URL is opened.
- **Single-WebView Tab Switching**: Open 4+ tabs and switch between them while monitoring Android Studio Memory Profiler; verify only one `WebView` instance exists in the view hierarchy and closed tabs free their saved `Bundle`.
- **Zero Background Cookie Polling**: Open Android Studio CPU Profiler on the Cookie Manager screen and confirm zero CPU/IO activity occurs unless the screen is opened, **Refresh** is tapped, or a cookie is deleted.
- **Cookie Deletion Verification**: Test deleting an individual cookie (including `__Host-` / `HttpOnly` / domain cookies), **Clear Site**, and **Clear All**, then tap **Refresh** and reload the page to confirm removal.
- **Compatibility Fallback**: Test on an older Android System WebView version (or verify `GET_COOKIE_INFO` badge) to confirm Compatibility Mode displays basic cookies cleanly without crashing.
- **RTL & Theme Switching**: Switch device language to Arabic (`ar`) and toggle System/Light/Dark themes to verify layout mirroring, LTR alignment on URLs/cookie paths, and WebView darkening.
