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
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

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
