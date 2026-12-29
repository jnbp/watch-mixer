package io.github.jnbp.watchmixer.link

import android.content.Context
import com.google.android.gms.wearable.Asset
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import io.github.jnbp.watchmixer.face.FieldValues
import kotlinx.coroutines.tasks.await

/** Lays the values of the fields down for the watch. They arrive once it is in reach, and nothing has to run for that. */
object FieldLink {
    suspend fun share(context: Context, values: FieldValues, photo: ByteArray?) {
        val request = PutDataMapRequest.create("/fields").apply {
            dataMap.putString("text", values.text)
            dataMap.putLong("countdown", values.countdown ?: -1)
            dataMap.putString("zone", values.zone)
            dataMap.putString("date", values.date.pattern)
            dataMap.putInt("goal", values.goal)
            if (photo != null) dataMap.putAsset("photo", Asset.createFromBytes(photo))
        }
        Wearable.getDataClient(context).putDataItem(request.asPutDataRequest().setUrgent()).await()
    }
}
