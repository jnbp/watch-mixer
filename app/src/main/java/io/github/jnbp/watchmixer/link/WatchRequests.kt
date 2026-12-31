package io.github.jnbp.watchmixer.link

import android.os.BatteryManager
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import java.io.IOException
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking

/**
 * Only runs when the watch asks: for the charge of the phone while a battery field is in use, for another look, or to tell how
 * sending went.
 */
class WatchRequests : WearableListenerService() {
    override fun onRequest(nodeId: String, path: String, request: ByteArray): Task<ByteArray>? = when (path) {
        "/battery" -> {
            val percent = getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            thread { ColorWatch.check(applicationContext) }
            Tasks.forResult(byteArrayOf(percent.coerceIn(0, 100).toByte()))
        }
        "/look" -> show(String(request), nodeId)
        else -> null
    }

    /** The app may be closed when the watch answers. */
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path == "/result") FaceSender.answered(applicationContext, event.sourceNodeId, String(event.data))
    }

    /** Sends the watch face once more, now with the look the watch asks for. */
    private fun show(id: String, watch: String): Task<ByteArray> {
        val answer = TaskCompletionSource<ByteArray>()
        thread {
            val result = try {
                runBlocking {
                    FaceSender.send(applicationContext, watch, reset = true) { library ->
                        library.looks.firstOrNull { "${it.id}" == id }?.id ?: throw IOException("No look $id")
                    }
                }
                "ok"
            } catch (e: Exception) {
                Log.w("WatchMixer", "Look not sent", e)
                "failed"
            }
            answer.setResult(result.toByteArray())
        }
        return answer.task
    }
}
