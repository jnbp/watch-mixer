package io.github.jnbp.watchmixer.wear

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** Leads to the phone app: opens it, or its page in the Play Store on the phone if it is missing. */
class PhoneApp(private val context: Context) {
    enum class Result { OPENED, NO_PHONE, FAILED }

    suspend fun open(): Result = try {
        val withApp = Wearable.getCapabilityClient(context).getCapability("watch_mixer_phone", CapabilityClient.FILTER_REACHABLE).await().nodes
        val phone = withApp.firstOrNull() ?: Wearable.getNodeClient(context).connectedNodes.await().firstOrNull()
        when {
            phone == null -> Result.NO_PHONE
            withApp.isNotEmpty() && start(phone.id, "watchmixer://open") -> Result.OPENED
            // Right after installing it, the phone app may not be known yet. Its page has a button to open it.
            start(phone.id, "market://details?id=${context.packageName}") -> Result.OPENED
            else -> Result.FAILED
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("WatchMixer", "Phone not reached", e)
        Result.FAILED
    }

    /** Asks the phone to show the look with this [id] and waits until it is on its way. */
    suspend fun show(id: String): Result = try {
        val phone = Wearable.getCapabilityClient(context).getCapability("watch_mixer_phone", CapabilityClient.FILTER_REACHABLE).await().nodes.firstOrNull()
        if (phone == null) {
            Result.NO_PHONE
        } else {
            val answer = withTimeout(40_000) { Wearable.getMessageClient(context).sendRequest(phone.id, "/look", id.toByteArray()).await() }
            if (String(answer) == "ok") Result.OPENED.also { FieldValues(context).current = id } else Result.FAILED
        }
    } catch (e: TimeoutCancellationException) {
        Result.FAILED
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("WatchMixer", "Look not switched", e)
        Result.FAILED
    }

    /** Tells the phone that the face was switched on, so its setup guide can go on. */
    suspend fun activated() {
        try {
            for (node in Wearable.getNodeClient(context).connectedNodes.await()) {
                Wearable.getMessageClient(context).sendMessage(node.id, "/result", "switched on, active: true".toByteArray()).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.i("WatchMixer", "Phone not told: $e")
        }
    }

    private suspend fun start(node: String, address: String): Boolean = withContext(Dispatchers.IO) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(address)).addCategory(Intent.CATEGORY_BROWSABLE)
        try {
            RemoteActivityHelper(context).startRemoteActivity(intent, node).get(15, TimeUnit.SECONDS)
            true
        } catch (e: Exception) {
            Log.w("WatchMixer", "Not opened on the phone: $address", e)
            false
        }
    }
}
