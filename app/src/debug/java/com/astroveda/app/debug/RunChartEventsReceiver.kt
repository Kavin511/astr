package com.astroveda.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.astroveda.app.notif.ChartEventsWorker

/** Runs the weekly timing alert now: adb shell am broadcast -n com.devstudioworks.pushya/com.astroveda.app.debug.RunChartEventsReceiver */
class RunChartEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<ChartEventsWorker>().build())
    }
}
