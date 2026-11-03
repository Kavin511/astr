package com.astroveda.app.notif

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.astroveda.app.data.ReminderSettings

/** POST_NOTIFICATIONS runtime-permission state (Android 13+). */
object NotificationPermission {

    /** True when notifications need a runtime grant that hasn't been given yet. */
    fun needsRuntimePermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
}

/**
 * Returns a function that asks for the notification permission. It reports
 * true at once when no runtime grant is needed; otherwise it records
 * [ReminderSettings.permissionAsked], shows the system dialog and reports the
 * user's answer to [onResult].
 */
@Composable
fun rememberNotificationPermissionRequester(onResult: (granted: Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        currentOnResult(granted)
    }
    return remember(context, launcher) {
        {
            if (!NotificationPermission.needsRuntimePermission(context)) {
                currentOnResult(true)
            } else {
                ReminderSettings.permissionAsked = true
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
