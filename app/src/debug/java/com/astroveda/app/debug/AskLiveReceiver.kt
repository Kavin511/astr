package com.astroveda.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.astroveda.app.data.ask.AskClient

/** Makes this debug process answer Ask from live Gemini: adb shell am broadcast -n com.devstudioworks.pushya/com.astroveda.app.debug.AskLiveReceiver */
class AskLiveReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AskClient.liveInDebug = true
    }
}
