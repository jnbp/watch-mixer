package io.github.jnbp.watchmixer.wear

import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking

/** Receives watch faces and the values of the fields. The system starts it only when the phone sends something. */
class PhoneLink : WearableListenerService() {
    // Called on a background thread of the service. Staying in here keeps the service alive.
    override fun onChannelOpened(channel: ChannelClient.Channel) {
        if (channel.path != "/face") return
        val apk = File.createTempFile("face", ".apk", cacheDir)
        val result = try {
            val token = receive(channel, apk)
            runBlocking { FaceStore(applicationContext).install(apk, token) }
        } catch (e: Exception) {
            Log.e("WatchMixer", "Install failed", e)
            "failed, $e" + (e.cause?.let { ", caused by $it" } ?: "")
        } finally {
            apk.delete()
        }
        Log.i("WatchMixer", result)
        changeCount.value++
        try {
            Tasks.await(Wearable.getMessageClient(this).sendMessage(channel.nodeId, "/result", result.toByteArray()))
        } catch (e: Exception) {
            Log.w("WatchMixer", "Phone not reached", e)
        }
    }

    /** The phone has laid down new values for the fields. */
    override fun onDataChanged(events: DataEventBuffer) {
        val item = events.filter { it.type == DataEvent.TYPE_CHANGED && it.dataItem.uri.path == "/fields" }.lastOrNull()?.dataItem ?: return
        try {
            FieldValues(applicationContext).take(DataMapItem.fromDataItem(item).dataMap)
        } catch (e: Exception) {
            Log.w("WatchMixer", "Field values not taken over", e)
        }
    }

    /** Writes the package to [target] and returns the validation token. */
    private fun receive(channel: ChannelClient.Channel, target: File): String {
        val channels = Wearable.getChannelClient(this)
        DataInputStream(Tasks.await(channels.getInputStream(channel)).buffered()).use { input ->
            val token = input.readUTF()
            val size = input.readInt()
            if (size !in 1..MAX_BYTES) throw IOException("Unexpected size: $size")
            val bytes = ByteArray(size)
            input.readFully(bytes)
            target.writeBytes(bytes)
            return token
        }
    }

    companion object {
        private const val MAX_BYTES = 20 * 1024 * 1024
        private val changeCount = MutableStateFlow(0)

        /** Changes whenever a watch face arrived, so an open screen can refresh. */
        val changes: StateFlow<Int> = changeCount
    }
}
