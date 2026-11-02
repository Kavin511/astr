package com.astroveda.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.ReadingTopic
import com.astroveda.app.notif.DailyReminder
import com.astroveda.app.theme.MyApplicationTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

  // Deep-link target from a notification tap (e.g. the daily reminder → TODAY).
  // Compose-observable so a tap while the app is already open re-routes live.
  private var deepLinkTopic by mutableStateOf<ReadingTopic?>(null)

  private val requestNotifications =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* best-effort */ }

  override fun onCreate(savedInstanceState: Bundle?) {
    // Branded splash (Android 12+ system splash, backported below). Must be
    // installed before super.onCreate().
    installSplashScreen()
    super.onCreate(savedInstanceState)
    deepLinkTopic = topicFromIntent(intent)
    maybeRequestNotificationPermission()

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
      MyApplicationTheme(darkTheme = false) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
          MainNavigation(
            deepLinkTopic = deepLinkTopic,
            onConsumeDeepLink = { deepLinkTopic = null },
          )
        }
      }
    }
  }

  // A notification tapped while the app is already running arrives here.
  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    topicFromIntent(intent)?.let { deepLinkTopic = it }
  }

  // Re-check Play on every resume so a subscription bought on another device,
  // cancelled from the Play app, or restored elsewhere lands here immediately.
  override fun onResume() {
    super.onResume()
    CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
      PremiumStore.refresh()
    }
  }

  /** Map a notification intent extra to the reading topic it should open. */
  private fun topicFromIntent(intent: Intent?): ReadingTopic? =
    when (intent?.getStringExtra(DailyReminder.EXTRA_OPEN_TOPIC)) {
      DailyReminder.TOPIC_TODAY -> ReadingTopic.TODAY
      else -> null
    }

  private fun maybeRequestNotificationPermission() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val granted = ContextCompat.checkSelfPermission(
      this, Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
    if (!granted) requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
  }
}
