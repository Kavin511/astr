package com.astroveda.wear

import com.astroveda.wearlink.WearLink
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService

/** Stores what the phone app sends and refreshes the tile. */
class PhoneDataService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        events.forEach { event ->
            if (event.dataItem.uri.path != WearLink.DATA_PATH) return@forEach
            when (event.type) {
                DataEvent.TYPE_CHANGED ->
                    WatchStore.write(this, DataMapItem.fromDataItem(event.dataItem).dataMap.getByteArray(WearLink.KEY_PAYLOAD))
                DataEvent.TYPE_DELETED -> WatchStore.write(this, null)
            }
        }
    }
}
