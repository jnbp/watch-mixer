package io.github.jnbp.watchmixer.link

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import io.github.jnbp.watchmixer.apk.FacePackage
import java.io.DataOutputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** The connection to the watch app. Paths and formats are mirrored in the watch app's PhoneLink. */
class WatchLink(context: Context) {
    private val packageName = context.packageName
    private val remote = RemoteActivityHelper(context)
    private val capabilities = Wearable.getCapabilityClient(context)
    private val channels = Wearable.getChannelClient(context)
    private val nodes = Wearable.getNodeClient(context)
    private val messages = Wearable.getMessageClient(context)

    /**
     * [announced]: the watch app is known to be there. False shortly after it was installed.
     * [current]: it is as new as this app needs it.
     */
    class Watch(val node: Node, val announced: Boolean, val current: Boolean)

    /**
     * The connected watch: the one with the id [wanted] if it is in reach, or else one with the watch app first. It can take minutes until a watch announces
     * a newly installed app, so without an announcement any connected watch is taken.
     */
    suspend fun watch(wanted: String?): Watch? = try {
        find(wanted)
    } catch (e: ApiException) {
        // A phone that was never paired with a watch does not offer the connection at all.
        if (e.statusCode == CommonStatusCodes.API_NOT_CONNECTED) null else throw e
    }

    /** All watches in reach, in an order that does not change by itself. */
    suspend fun watches(): List<Node> = try {
        nodes.connectedNodes.await().sortedBy { it.id }
    } catch (e: ApiException) {
        if (e.statusCode == CommonStatusCodes.API_NOT_CONNECTED) emptyList() else throw e
    }

    private suspend fun find(wanted: String?): Watch? {
        val withApp = capabilities.getCapability("watch_mixer_watch", CapabilityClient.FILTER_REACHABLE).await().nodes
        val picked = wanted?.let { id -> withApp.firstOrNull { it.id == id } ?: this.nodes.connectedNodes.await().firstOrNull { it.id == id } }
        val nodes = withApp.ifEmpty { this.nodes.connectedNodes.await() }
        val node = picked ?: nodes.firstOrNull { it.isNearby } ?: nodes.firstOrNull() ?: return null
        val current = capabilities.getCapability(CURRENT, CapabilityClient.FILTER_REACHABLE).await().nodes
        return Watch(node, announced = withApp.any { it.id == node.id }, current = current.any { it.id == node.id })
    }

    /** Opens the watch app, or its page in the Play Store on the watch. Throws if nothing opened. */
    suspend fun open(watch: Node, store: Boolean) {
        val address = if (store) "market://details?id=$packageName" else "watchmixer://open"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(address)).addCategory(Intent.CATEGORY_BROWSABLE)
        withContext(Dispatchers.IO) { remote.startRemoteActivity(intent, watch.id).get(15, TimeUnit.SECONDS) }
    }

    /** Token, length and bytes in one stream. The watch answers later with a message, see [results]. */
    suspend fun send(watch: Node, face: FacePackage) = withContext(Dispatchers.IO) {
        val channel = withTimeout(20_000) { channels.openChannel(watch.id, "/face").await() }
        // Writing blocks and cannot be cancelled. If it hangs, closing the channel ends it.
        val guard = launch {
            delay(60_000)
            channels.close(channel)
        }
        try {
            val stream = withTimeout(20_000) { channels.getOutputStream(channel).await() }
            DataOutputStream(stream.buffered()).use { out ->
                out.writeUTF(face.token)
                out.writeInt(face.file.length().toInt())
                face.file.inputStream().use { it.copyTo(out) }
            }
        } finally {
            guard.cancel()
        }
    }

    /** What a watch reports: its id and a text. */
    fun results(): Flow<Pair<String, String>> = callbackFlow {
        val listener = MessageClient.OnMessageReceivedListener { event ->
            if (event.path == "/result") trySend(event.sourceNodeId to String(event.data))
        }
        messages.addListener(listener)
        awaitClose { messages.removeListener(listener) }
    }

    private companion object {
        /** What a watch app of the same generation announces, in wear.xml. Both numbers rise together. */
        const val CURRENT = "watch_mixer_watch_2"
    }
}
