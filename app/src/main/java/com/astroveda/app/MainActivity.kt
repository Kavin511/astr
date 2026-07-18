package com.astroveda.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import com.astroveda.app.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // App is pinned to a light theme with a white background. Force the system
    // bars to a light appearance (dark icons) regardless of the device's
    // system dark-mode setting so the status/nav icons stay visible.
    // SystemBarStyle.light(scrim, darkScrim): the second (darkScrim) is used
    // by the platform as a fallback on API levels that cannot render dark
    // icons on a light background (e.g. nav bar pre-O_MR1, status bar pre-M).
    val transparentScrim = Color.TRANSPARENT
    val darkScrim = Color.argb(0x80, 0x1B, 0x1B, 0x1B)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.light(transparentScrim, darkScrim),
      navigationBarStyle = SystemBarStyle.light(transparentScrim, darkScrim),
    )
    // Belt-and-braces: ensure the appearance flags are set for dark icons on
    // the white background even if a downstream call mutates the window.
    WindowCompat.getInsetsController(window, window.decorView).apply {
      isAppearanceLightStatusBars = true
      isAppearanceLightNavigationBars = true
    }

    setContent {
      // Brand is white-dominant with amber accents — pin light scheme so the
      // identity shows regardless of the device's system dark-mode setting.
      MyApplicationTheme(darkTheme = false) { Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { MainNavigation() } }
    }
  }
}
