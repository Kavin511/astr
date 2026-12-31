package com.astroveda.app.wear

import android.content.Context
import android.net.Uri
import android.text.format.DateFormat
import androidx.compose.runtime.snapshotFlow
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.PanchangSettings
import com.astroveda.app.data.ProfileStore
import com.astroveda.app.data.UserProfile
import com.astroveda.wearlink.WearLink
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.PutDataRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

/** Keeps the JeeveAstro watch app's copy of today and the next days current through the Wear OS Data Layer. */
object WatchSync {
    private const val DAILY = "watch_sync_daily"
    private const val NOW = "watch_sync_now"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun start(context: Context) {
        val app = context.applicationContext
        WorkManager.getInstance(app).enqueueUniquePeriodicWork(
            DAILY, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<WatchSyncWorker>(1, TimeUnit.DAYS).build(),
        )
        scope.launch {
            ProfileStore.restored.first { it }
            snapshotFlow { listOf(UserProfile.chart, UserProfile.chartConfig, PanchangSettings.city, AstroSettings.language) }
                .collect { syncSoon(app) }
        }
    }

    fun syncSoon(context: Context) {
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            NOW, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<WatchSyncWorker>().setInitialDelay(3, TimeUnit.SECONDS).build(),
        )
    }
}

class WatchSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        withTimeoutOrNull(5_000) { ProfileStore.restored.first { it } }
        val chart = UserProfile.chart
        val city = PanchangSettings.city
        try {
            val data = Wearable.getDataClient(applicationContext)
            if (chart == null || city == null) {
                await(data.deleteDataItems(Uri.Builder().scheme(PutDataRequest.WEAR_URI_SCHEME).authority("*").path(WearLink.DATA_PATH).build()))
                return Result.success()
            }
            val watches = await(
                Wearable.getCapabilityClient(applicationContext)
                    .getCapability(WearLink.WATCH_CAPABILITY, CapabilityClient.FILTER_ALL),
            ).nodes
            if (watches.isEmpty()) return Result.success()
            val today = Instant.now().atZone(ZoneId.of(city.tz)).toLocalDate()
            val payload = watchToday(
                AstroSettings.language,
                DateFormat.is24HourFormat(applicationContext),
                city,
                chart,
                computeDays(chart, UserProfile.chartConfig, city, today),
            )
            val request = PutDataMapRequest.create(WearLink.DATA_PATH).apply {
                dataMap.putByteArray(WearLink.KEY_PAYLOAD, WearLink.encode(payload))
            }.asPutDataRequest()
            await(data.putDataItem(request))
        } catch (e: ExecutionException) {
            if (e.cause is ApiException) return Result.success()
            throw e
        }
        return Result.success()
    }

    private fun <T> await(task: Task<T>): T = Tasks.await(task, 30, TimeUnit.SECONDS)
}

/** Answers the watch app's request for data when it has none for today. */
class WatchRequestService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path == WearLink.REQUEST_PATH) WatchSync.syncSoon(this)
    }
}
