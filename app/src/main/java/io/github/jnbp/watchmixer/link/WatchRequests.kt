package io.github.jnbp.watchmixer.link

import android.os.BatteryManager
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.WearableListenerService
import io.github.jnbp.watchmixer.apk.FaceMaker
import io.github.jnbp.watchmixer.data.DeviceNotes
import io.github.jnbp.watchmixer.data.LibraryStore
import java.io.IOException
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking

/** Only runs when the watch asks: for the charge of the phone while a battery field is in use, or for another look. */
class WatchRequests : WearableListenerService() {
    override fun onRequest(nodeId: String, path: String, request: ByteArray): Task<ByteArray>? = when (path) {
        "/battery" -> {
            val percent = getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ColorWatch.check(applicationContext)
            Tasks.forResult(byteArrayOf(percent.coerceIn(0, 100).toByte()))
        }
        "/look" -> show(String(request))
        else -> null
    }

    /** Sends the watch face once more, now with the look the watch asks for. */
    private fun show(id: String): Task<ByteArray> {
        val answer = TaskCompletionSource<ByteArray>()
        thread {
            val result = try {
                runBlocking {
                    val library = LibraryStore(applicationContext).load()
                    val look = library.looks.firstOrNull { "${it.id}" == id } ?: throw IOException("No look $id")
                    val link = WatchLink(applicationContext)
                    val watch = link.watch() ?: throw IOException("No watch in reach")
                    val colors = ColorWatch.colors(applicationContext)
                    link.send(watch.node, FaceMaker(applicationContext).make(library, now = look.id))
                    DeviceNotes(applicationContext).sentColors = colors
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
