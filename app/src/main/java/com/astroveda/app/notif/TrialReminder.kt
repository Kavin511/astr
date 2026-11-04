package com.astroveda.app.notif

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.astroveda.app.R
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.ui.premium.PremiumCopy
import com.astroveda.app.ui.premium.PremiumText
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Local notification [LEAD] before a free trial converts, telling the user
 * the date and amount Google Play will charge. Tapping it opens Play's
 * manage-subscription page.
 */
object TrialReminder {
    const val CHANNEL_ID = "trial_reminder"
    val LEAD: Duration = Duration.ofHours(48)

    private const val NOTIFICATION_ID = 1002
    private const val WORK_NAME = "premium_trial_reminder"
    internal const val KEY_TRIAL_END = "trial_end_millis"
    internal const val KEY_PRICE = "price"

    /** Schedule the reminder for a trial ending at [trialEnd] that then charges [price]. */
    fun schedule(context: Context, trialEnd: Instant, price: String) {
        val delay = trialReminderDelay(Instant.now(), trialEnd) ?: return
        val request = OneTimeWorkRequestBuilder<TrialReminderWorker>()
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(KEY_TRIAL_END to trialEnd.toEpochMilli(), KEY_PRICE to price))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    internal fun post(context: Context, trialEnd: Instant, price: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        val t = PremiumText.forLanguage(AstroSettings.language)
        createChannel(context, t.reminderChannel, t.reminderChannelDescription)

        val date = PremiumCopy.formatDate(
            trialEnd.atZone(ZoneId.systemDefault()).toLocalDate(),
            PremiumCopy.locale(AstroSettings.language),
        )
        val body = PremiumCopy.fill(t.reminderBody, "price" to price, "date" to date)
        val manage = Intent(Intent.ACTION_VIEW, Uri.parse(PremiumStore.managementUrl(context.packageName)))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(
            context, NOTIFICATION_ID, manage,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(t.reminderTitle)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    private fun createChannel(context: Context, name: String, description: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_DEFAULT)
            .apply { this.description = description }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}

/** Time from [now] until [TrialReminder.LEAD] before [trialEnd], or null when that moment has passed. */
internal fun trialReminderDelay(now: Instant, trialEnd: Instant): Duration? =
    Duration.between(now, trialEnd.minus(TrialReminder.LEAD)).takeIf { !it.isNegative && !it.isZero }

/** Posts the trial reminder unless the user has already turned off auto-renew. */
class TrialReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (PremiumStore.willRenew() == false) return Result.success()
        val trialEnd = Instant.ofEpochMilli(inputData.getLong(TrialReminder.KEY_TRIAL_END, 0L))
        val price = inputData.getString(TrialReminder.KEY_PRICE) ?: return Result.success()
        TrialReminder.post(applicationContext, trialEnd, price)
        return Result.success()
    }
}
