package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.AmixBrowserRoot
import com.example.ui.state.BrowserViewModel
import com.example.ui.theme.AmixBrowserTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val browserViewModel: BrowserViewModel = viewModel()
      val uiState by browserViewModel.uiState.collectAsStateWithLifecycle()

      AmixBrowserTheme(themeMode = uiState.themeMode) {
        AmixBrowserRoot(
          uiState = uiState,
          viewModel = browserViewModel,
        )
      }
    }
  }
}
