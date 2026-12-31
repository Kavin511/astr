package com.astroveda.wear

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.astroveda.wearlink.WearLink
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.PutDataRequest
import com.google.android.gms.wearable.Wearable

/**
 * Debug builds only: writes a payload file from the app's files folder into the
 * Data Layer as the phone would (`--es file name`), or deletes it (`--ez clear true`).
 */
class DebugDataReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val data = Wearable.getDataClient(context)
        if (intent.getBooleanExtra("clear", false)) {
            data.deleteDataItems(Uri.Builder().scheme(PutDataRequest.WEAR_URI_SCHEME).authority("*").path(WearLink.DATA_PATH).build())
            return
        }
        val bytes = intent.getStringExtra("file")?.let { context.filesDir.resolve(it).readBytes() }
            ?: intent.getStringExtra("b64")?.let { Base64.decode(it, Base64.DEFAULT) }
            ?: return
        data.putDataItem(
            PutDataMapRequest.create(WearLink.DATA_PATH).apply { dataMap.putByteArray(WearLink.KEY_PAYLOAD, bytes) }
                .asPutDataRequest().setUrgent(),
        )
    }
}
