package com.example.ui.components

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.example.data.url.UrlUtils
import com.example.ui.state.BrowserViewModel
import com.example.ui.state.WebViewCommand

private const val DESKTOP_USER_AGENT =
  "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewContainer(
  activeTabId: String,
  initialUrl: String,
  desktopMode: Boolean,
  isDarkTheme: Boolean,
  viewModel: BrowserViewModel,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val currentTabId by rememberUpdatedState(activeTabId)

  val webView = remember {
    WebView(context).apply {
      layoutParams =
        ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        )

      CookieManager.getInstance().setAcceptCookie(true)
      CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

      settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        databaseEnabled = true
        useWideViewPort = true
        loadWithOverviewMode = true
        builtInZoomControls = true
        displayZoomControls = false
        setSupportZoom(true)
        allowFileAccess = false
        allowContentAccess = false
        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
          safeBrowsingEnabled = true
        }
      }

      webViewClient =
        object : WebViewClient() {
          override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?,
          ): Boolean {
            val targetUri = request?.url ?: return false
            val scheme = targetUri.scheme?.lowercase().orEmpty()
            if (scheme == "http" || scheme == "https") {
              return false
            }
            if (scheme == "mailto" || scheme == "tel") {
              try {
                val intent = Intent(Intent.ACTION_VIEW, targetUri)
                context.startActivity(intent)
              } catch (_: ActivityNotFoundException) {
                // Ignore if no handler exists
              }
              return true
            }
            return true
          }

          override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            if (!url.isNullOrBlank() && !UrlUtils.isHomeUrl(url)) {
              viewModel.onPageStarted(url)
            }
          }

          override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            if (!url.isNullOrBlank() && !UrlUtils.isHomeUrl(url)) {
              viewModel.onPageFinished(
                url = url,
                title = view?.title,
                canGoBack = view?.canGoBack() == true,
                canGoForward = view?.canGoForward() == true,
              )
            }
          }
        }

      webChromeClient =
        object : WebChromeClient() {
          override fun onProgressChanged(view: WebView?, newProgress: Int) {
            super.onProgressChanged(view, newProgress)
            viewModel.onProgressChanged(
              progress = newProgress,
              canGoBack = view?.canGoBack() == true,
              canGoForward = view?.canGoForward() == true,
            )
          }

          override fun onReceivedTitle(view: WebView?, title: String?) {
            super.onReceivedTitle(view, title)
            if (!title.isNullOrBlank()) {
              viewModel.onTitleReceived(title)
            }
          }
        }

      setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimetype)
        viewModel.requestDownload(
          url = url,
          fileName = fileName,
          mimeType = mimetype,
          userAgent = userAgent,
        )
      }

      if (UrlUtils.isHttpOrHttps(initialUrl)) {
        val saved = viewModel.getSavedStateForTab(activeTabId)
        if (saved != null) {
          restoreState(saved)
        } else {
          loadUrl(initialUrl)
        }
      }
    }
  }

  // Sync dark theme preference safely with WebSettingsCompat
  LaunchedEffect(isDarkTheme) {
    runCatching {
      if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
        WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, isDarkTheme)
      } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
        @Suppress("DEPRECATION")
        WebSettingsCompat.setForceDark(
          webView.settings,
          if (isDarkTheme) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF,
        )
      }
    }
  }

  // Sync desktop user-agent toggle
  LaunchedEffect(desktopMode) {
    webView.settings.userAgentString = if (desktopMode) DESKTOP_USER_AGENT else null
  }

  // Execute imperative commands from ViewModel
  LaunchedEffect(webView) {
    viewModel.webViewCommands.collect { command ->
      when (command) {
        is WebViewCommand.LoadUrl -> {
          if (UrlUtils.isHttpOrHttps(command.url)) {
            webView.loadUrl(command.url)
          }
        }
        WebViewCommand.Reload -> webView.reload()
        WebViewCommand.StopLoading -> webView.stopLoading()
        WebViewCommand.GoBack -> if (webView.canGoBack()) webView.goBack()
        WebViewCommand.GoForward -> if (webView.canGoForward()) webView.goForward()
        is WebViewCommand.ApplyDesktopMode -> {
          webView.settings.userAgentString = if (command.enabled) DESKTOP_USER_AGENT else null
        }
        is WebViewCommand.SwitchTab -> {
          command.fromTabId?.let { outgoingId ->
            viewModel.saveWebViewStateForTab(outgoingId, webView)
          }
          webView.stopLoading()
          webView.settings.userAgentString =
            if (command.toTab.desktopMode) DESKTOP_USER_AGENT else null
          if (UrlUtils.isHttpOrHttps(command.toTab.url)) {
            val saved = viewModel.getSavedStateForTab(command.toTab.id)
            if (saved == null || webView.restoreState(saved) == null) {
              webView.loadUrl(command.toTab.url)
            }
          } else {
            webView.loadUrl("about:blank")
          }
        }
      }
    }
  }

  // Lifecycle observer + full resource release on dispose
  DisposableEffect(lifecycleOwner, webView) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> webView.onResume()
        Lifecycle.Event.ON_PAUSE -> webView.onPause()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      viewModel.saveWebViewStateForTab(currentTabId, webView)
      webView.stopLoading()
      webView.webChromeClient = null
      (webView.parent as? ViewGroup)?.removeView(webView)
      webView.destroy()
    }
  }

  AndroidView(
    factory = { webView },
    modifier = modifier.fillMaxSize(),
  )
}
