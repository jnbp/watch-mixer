package io.github.jnbp.watchmixer.link

import android.os.BatteryManager
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.WearableListenerService

/** Only runs when the watch asks, which it does only while a battery field is in use. */
class PhoneBatteryResponder : WearableListenerService() {
    override fun onRequest(nodeId: String, path: String, request: ByteArray): Task<ByteArray>? {
        if (path != "/battery") return null
        val percent = getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return Tasks.forResult(byteArrayOf(percent.coerceIn(0, 100).toByte()))
    }
}
