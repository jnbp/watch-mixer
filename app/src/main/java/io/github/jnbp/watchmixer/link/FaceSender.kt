package io.github.jnbp.watchmixer.link

import android.content.Context
import android.util.Log
import io.github.jnbp.watchmixer.apk.FaceMaker
import io.github.jnbp.watchmixer.data.DeviceNotes
import io.github.jnbp.watchmixer.data.Library
import io.github.jnbp.watchmixer.data.LibraryJson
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

    /** With [now], the id of a look, "Automatic" shows that one until the next watch face without it. Returns a line for the log. */
    suspend fun send(context: Context, library: Library, now: Long?): String = turn.withLock {
        val link = WatchLink(context)
        val watch = link.watch() ?: throw NoWatch()
        val notes = DeviceNotes(context)
        val colors = ColorWatch.colors(context)
        val contents = contents(context, library)
        val face = FaceMaker(context).make(library, now)
        notes.nowLook = now
        share(context, library)
        link.send(watch.node, face)
        notes.sentColors = colors
        notes.sentContents = contents
        ColorWatch.wait(context)
        "${library.looks.size} looks, built in ${face.buildMillis} ms, checked in ${face.validateMillis} ms, ${face.file.length() / 1024} KB, sent to ${watch.node.displayName}"
    }

    /**
     * Tells apart what needs a new watch face. The values of the fields are not part of it, because they
     * reach the watch on their own.
     */
    fun contents(context: Context, library: Library): String {
        val relevant = library.copy(colors = emptyList(), fields = library.fields.copy(values = FieldValues()))
        val photo = if (library.looks.any { it.design.surface == Surface.PHOTO }) OwnPhoto.version(context) else 0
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
