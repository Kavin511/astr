package com.astroveda.app.notif

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.snapshotFlow
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.astroveda.app.MainActivity
import com.astroveda.app.R
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.ReminderSettings
import com.astroveda.app.data.UserProfile
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Local daily-horoscope reminder — the #1 retention lever, delivered with a
 * WorkManager periodic job (survives reboots, no FCM/backend needed). Fires once
 * a day around [REMINDER_HOUR] and posts a notification that deep-links into the
 * TODAY reading via [MainActivity]'s [EXTRA_OPEN_TOPIC] intent extra.
 */
object DailyReminder {
    const val CHANNEL_ID = "daily_horoscope"
    const val EXTRA_OPEN_TOPIC = "open_topic"
    const val TOPIC_TODAY = "today"

    private const val NOTIFICATION_ID = 1001
    private const val WORK_NAME = "daily_horoscope_reminder"

    /**
     * Create the notification channel, named in the app language (no-op below
     * Android O). Safe to re-call: an existing channel takes the new name.
     */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val s = ReminderText.forLanguage(AstroSettings.language)
        val channel = NotificationChannel(
            CHANNEL_ID,
            s.channelName,
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = s.channelDescription }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Re-create the channel under its translated name whenever the app language changes. */
    fun renameChannelOnLanguageChange(context: Context) {
        val app = context.applicationContext
        MainScope().launch {
            snapshotFlow { AstroSettings.language }.drop(1).collect {
                createChannel(app)
                ChartEvents.createChannel(app)
            }
        }
    }

    /**
     * Bring the schedule in line with [ReminderSettings]: schedule (or reschedule
     * to the new time) when enabled, cancel when disabled. Call after any change.
     */
    fun apply(context: Context, keepExisting: Boolean = false) {
        if (ReminderSettings.enabled) schedule(context, keepExisting) else cancel(context)
        ChartEvents.apply(context, keepExisting)
    }

    /** (Re)schedule the once-a-day reminder at the configured local time. */
    private fun schedule(context: Context, keepExisting: Boolean) {
        val request = PeriodicWorkRequestBuilder<DailyHoroscopeWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(initialDelayMillis(), TimeUnit.MILLISECONDS)
            .build()
        val policy = if (keepExisting) {
            ExistingPeriodicWorkPolicy.KEEP
        } else {
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE
        }
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, policy, request)
    }

    private fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    /** Millis until the next configured reminder time in the device's local zone. */
    private fun initialDelayMillis(): Long =
        nextReminderDelayMillis(
            LocalDateTime.now(ZoneId.systemDefault()),
            ReminderSettings.hour, ReminderSettings.minute,
        )

    /** Post the reminder now. Public so verification can trigger it on demand. */
    fun postNow(context: Context) {
        // Respect the runtime permission on Android 13+.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val s = ReminderText.forLanguage(AstroSettings.language)
        val title = reminderTitle(s, UserProfile.givenName, LocalTime.now().hour)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TOPIC, TOPIC_TODAY)
        }
        val pending = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(s.body)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}

/**
 * Millis from [now] until the next occurrence of [hour]:[minute], rolling to
 * tomorrow when that time has already passed today. Pure — unit-testable.
 */
internal fun nextReminderDelayMillis(now: LocalDateTime, hour: Int, minute: Int): Long {
    var next = now.toLocalDate().atTime(LocalTime.of(hour, minute))
    if (!next.isAfter(now)) next = next.plusDays(1)
    return Duration.between(now, next).toMillis()
}

/** WorkManager job that posts the daily reminder. */
class DailyHoroscopeWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        DailyReminder.postNow(applicationContext)
        return Result.success()
    }
}
