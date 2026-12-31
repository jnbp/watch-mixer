package io.github.jnbp.watchmixer.link

import android.content.Context
import android.util.Log
import io.github.jnbp.watchmixer.apk.FaceMaker
import io.github.jnbp.watchmixer.data.DeviceNotes
import io.github.jnbp.watchmixer.data.Library
import io.github.jnbp.watchmixer.data.LibraryJson
import io.github.jnbp.watchmixer.data.LibraryStore
import io.github.jnbp.watchmixer.data.OwnFont
import io.github.jnbp.watchmixer.data.OwnPhoto
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.FieldValues
import io.github.jnbp.watchmixer.face.Surface
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Brings a watch face to the watch: for the app, for new colours and for a wish from the watch. One after the other. */
object FaceSender {
    /** Two at the same time would write into the same files. */
    private val turn = Mutex()

    class NoWatch : IOException("No watch in reach")

    /**
     * Sends everything as it is stored. With the id of a look from [choose], "Automatic" shows that one until
     * the next watch face without it. It goes to the watch with the id [to], or to the one the user has picked. With
     * [reset] the watch forgets which look the wearer has set in its own menu. Returns a line for the log.
     */
    suspend fun send(context: Context, to: String? = null, reset: Boolean = false, choose: (Library) -> Long? = { null }): String = turn.withLock {
        // Read only now, so that nothing older follows on something newer.
        val library = LibraryStore(context).load()
        val now = choose(library)
        val link = WatchLink(context)
        val notes = DeviceNotes(context)
        val watch = link.watch(to ?: notes.watch) ?: throw NoWatch()
        val colors = ColorWatch.colors(context)
        val contents = contents(context, library)
        if (reset) notes.nextRound(watch.node.id)
        val face = FaceMaker(context).make(library, now, notes.round(watch.node.id))
        // A second watch may ask for a look of its own. What is noted here belongs to the picked one.
        val picked = to == null || to == link.watch(notes.watch)?.node?.id
        if (picked) {
            // The picked one is out of reach, so another one takes its place.
            if (notes.watch != null) notes.watch = watch.node.id
            notes.nowLook = now
            share(context, library)
            // The answer can come before sending returns.
            notes.pendingContents = contents
            notes.pendingWatch = watch.node.id
        }
        link.send(watch.node, face)
        if (picked) notes.sentColors = colors
        ColorWatch.wait(context)
        "${library.looks.size} looks, built in ${face.buildMillis} ms, checked in ${face.validateMillis} ms, ${face.file.length() / 1024} KB, sent to ${watch.node.displayName}"
    }

    /** The watch has answered. What was on its way is there now, or the watch still has what it had. */
    fun answered(context: Context, watch: String, result: String) {
        val notes = DeviceNotes(context)
        // The watch also tells when its face was switched on. Then nothing is on its way.
        val pending = notes.pendingContents ?: return
        if (watch != notes.pendingWatch) return
        if (!result.startsWith("failed")) notes.sentContents = pending
        notes.pendingContents = null
    }

    /**
     * Tells apart what needs a new watch face. The values of the fields are not part of it, because they
     * reach the watch on their own.
     */
    fun contents(context: Context, library: Library): String {
        val relevant = library.copy(colors = emptyList(), fields = library.fields.copy(sources = library.fields.sources.toSortedMap(), values = FieldValues()))
        val photo = if (library.looks.any { it.design.surface == Surface.PHOTO || it.design.surface == Surface.PHOTOS }) OwnPhoto.version(context) else 0
        val font = if (library.looks.any { it.design.font == FaceFont.OWN }) OwnFont.version(context) else 0
        return "${LibraryJson.write(relevant).hashCode()} $photo $font"
    }

    /** Lays down what the fields, the tiles and the watch app show. */
    suspend fun share(context: Context, library: Library) = try {
        FieldLink.share(context, library, DeviceNotes(context).nowLook, OwnPhoto.bytes(context))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // A phone without a watch has nowhere to put them.
        Log.i("WatchMixer", "Field values not shared: $e")
    }
}
