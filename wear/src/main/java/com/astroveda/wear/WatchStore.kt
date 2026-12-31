package com.astroveda.wear

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.wear.tiles.TileService
import com.astroveda.wearlink.WatchToday
import com.astroveda.wearlink.WearLink
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.tasks.await

/** The phone's latest [WatchToday], kept on the watch so the tile and app work without the phone. */
object WatchStore {
    private const val PREFS = "watch_today"
    private const val KEY = "payload"
    private const val KEY_ASKED = "asked_at"
    private const val ASK_EVERY_MS = 15 * 60_000L

    fun read(context: Context): WatchToday? =
        prefs(context).getString(KEY, null)
            ?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() }
            ?.let(WearLink::decode)

    fun write(context: Context, bytes: ByteArray?) {
        val stored = prefs(context).getString(KEY, null)
        if (stored == bytes?.let { Base64.encodeToString(it, Base64.NO_WRAP) }) return
        prefs(context).edit().apply {
            if (bytes == null) remove(KEY) else putString(KEY, Base64.encodeToString(bytes, Base64.NO_WRAP))
        }.apply()
        TileService.getUpdater(context).requestUpdate(TodayTileService::class.java)
    }

    /** Copies the Data Layer item the phone last wrote, for when the app was installed after the phone wrote it. */
    suspend fun pull(context: Context) {
        val uri = Uri.Builder().scheme(PutDataRequest.WEAR_URI_SCHEME).authority("*").path(WearLink.DATA_PATH).build()
        val items = runCatching { Wearable.getDataClient(context).getDataItems(uri).await() }.getOrNull() ?: return
        try {
            val bytes = items.firstOrNull()?.let { DataMapItem.fromDataItem(it).dataMap.getByteArray(WearLink.KEY_PAYLOAD) }
            if (bytes != null) write(context, bytes)
        } finally {
            items.release()
        }
    }

    /** Asks the phone app to send today's data, at most every 15 minutes. */
    suspend fun askPhone(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val p = prefs(context)
        if (nowMs - p.getLong(KEY_ASKED, 0L) in 0 until ASK_EVERY_MS) return
        val nodes = runCatching { Wearable.getNodeClient(context).connectedNodes.await() }.getOrNull() ?: return
        val messages = Wearable.getMessageClient(context)
        val sent = nodes.count { node -> runCatching { messages.sendMessage(node.id, WearLink.REQUEST_PATH, null).await() }.isSuccess }
        if (sent > 0) p.edit().putLong(KEY_ASKED, nowMs).apply()
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
