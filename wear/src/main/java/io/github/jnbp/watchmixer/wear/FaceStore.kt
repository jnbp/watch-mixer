package io.github.jnbp.watchmixer.wear

import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelFileDescriptor
import androidx.core.content.edit
import androidx.wear.watchfacepush.WatchFacePushManagerFactory
import java.io.File
import java.security.MessageDigest

/** The watch faces this app has installed, seen through Watch Face Push. */
class FaceStore(private val context: Context) {
    private val preferences = context.getSharedPreferences("face", Context.MODE_PRIVATE)
    private val manager = WatchFacePushManagerFactory.createWatchFacePushManager(context)

    class State(val slotId: String?, val active: Boolean, val freeSlots: Int)

    suspend fun state(): State {
        val list = manager.listWatchFaces()
        val face = list.installedWatchFaceDetails.firstOrNull { it.packageName == FACE_PACKAGE }
        return State(face?.slotId, face != null && manager.isWatchFaceActive(FACE_PACKAGE), list.remainingSlotCount)
    }

    /** Updates the face if it is installed, which also keeps it active, or else adds it. */
    suspend fun install(apk: File, token: String): String {
        val before = state()
        val signer = signer(apk)
        val known = preferences.getString("signer", null)
        if (before.slotId != null && known != null && signer != null && signer != known) {
            // A new phone signs with a new key, and Android accepts no update from another key.
            manager.removeWatchFace(before.slotId)
            preferences.edit { remove("signer") }
            return install(apk, token)
        }
        ParcelFileDescriptor.open(apk, ParcelFileDescriptor.MODE_READ_ONLY).use { file ->
            if (before.slotId != null) manager.updateWatchFace(before.slotId, file, token) else manager.addWatchFace(file, token)
        }
        if (signer != null) preferences.edit { putString("signer", signer) }
        // Right after an update the system may still be swapping the face, so asking again whether
        // it is active could give a wrong answer. An update keeps the state from before.
        val free = manager.listWatchFaces().remainingSlotCount
        val action = if (before.slotId != null) "updated" else "installed"
        return "$action, active: ${before.active}, free slots: $free"
    }

    /** The fingerprint of the key the package is signed with. */
    private fun signer(apk: File): String? =
        context.packageManager.getPackageArchiveInfo(apk.path, PackageManager.GET_SIGNING_CERTIFICATES)
            ?.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
            ?.let { MessageDigest.getInstance("SHA-256").digest(it) }?.joinToString("") { "%02x".format(it) }

    /** Works once per installation of this app; afterwards the wearer picks the face by hand. */
    suspend fun activate(slotId: String) = manager.setWatchFaceAsActive(slotId)

    suspend fun remove(slotId: String) = manager.removeWatchFace(slotId)

    private companion object {
        const val FACE_PACKAGE = "io.github.jnbp.watchmixer.watchfacepush.mixer"
    }
}
