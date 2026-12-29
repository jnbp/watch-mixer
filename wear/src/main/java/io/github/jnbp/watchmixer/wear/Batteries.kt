package io.github.jnbp.watchmixer.wear

import android.content.Context
import android.os.BatteryManager
import android.util.Log
import androidx.core.content.edit
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

object Batteries {
    /** The last answer of the phone counts this long when the phone is out of reach. */
    private const val KEEP_MILLIS = 45 * 60_000L

    fun watch(context: Context): Int =
        context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)

    /** The charge of the phone in percent, or null when it is not known. */
    suspend fun phone(context: Context): Int? {
        val store = context.getSharedPreferences("battery", Context.MODE_PRIVATE)
        val fresh = try {
            withTimeout(5_000) { ask(context) }
        } catch (e: TimeoutCancellationException) {
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.i("WatchMixer", "Phone battery unknown: $e")
            null
        }
        val now = System.currentTimeMillis()
        if (fresh != null) {
            store.edit { putInt("percent", fresh).putLong("time", now) }
            return fresh
        }
        return if (now - store.getLong("time", 0) in 0..KEEP_MILLIS) store.getInt("percent", 0) else null
    }

    private suspend fun ask(context: Context): Int? {
        val nodes = Wearable.getNodeClient(context).connectedNodes.await()
        val phone = nodes.firstOrNull { it.isNearby } ?: nodes.firstOrNull() ?: return null
        return Wearable.getMessageClient(context).sendRequest(phone.id, "/battery", ByteArray(0)).await().firstOrNull()?.toInt()
    }
}
