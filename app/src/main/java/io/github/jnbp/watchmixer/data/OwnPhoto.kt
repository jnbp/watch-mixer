package io.github.jnbp.watchmixer.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.net.Uri
import androidx.core.graphics.get
import java.io.ByteArrayOutputStream
import java.io.File

/** The photo the user has picked for the dial. There is one, and all looks that use it share it. */
object OwnPhoto {
    /** As wide and high as a watch face. */
    private const val SIZE = 450

    /** So many points in each direction are enough to find the colours of a photo. */
    private const val POINTS = 48

    private fun file(context: Context) = File(context.filesDir, "own_photo.png")

    /** Changes with every picked photo. */
    fun version(context: Context): Int = file(context).lastModified().hashCode()

    fun exists(context: Context): Boolean = file(context).exists()

    fun bytes(context: Context): ByteArray? = file(context).takeIf { it.exists() }?.readBytes()

    fun picture(context: Context): Bitmap? = file(context).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    /** Keeps the middle of the photo behind [uri] in the size of a watch face. */
    fun load(context: Context, uri: Uri) {
        val bytes = ByteArrayOutputStream().also { square(context, uri, SIZE).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        // Written aside first, so that no half photo stays behind.
        val new = File(context.cacheDir, "own_photo.png")
        new.writeBytes(bytes)
        new.copyTo(file(context), overwrite = true)
        new.delete()
    }

    /** The colours of points spread over the photo behind [uri]. */
    fun points(context: Context, uri: Uri): IntArray {
        val picture = square(context, uri, POINTS)
        return IntArray(POINTS * POINTS) { picture[it % POINTS, it / POINTS] }
    }

    private fun square(context: Context, uri: Uri, size: Int): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            val scale = size.toFloat() / minOf(info.size.width, info.size.height)
            val width = maxOf(size, (info.size.width * scale).toInt())
            val height = maxOf(size, (info.size.height * scale).toInt())
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSize(width, height)
            decoder.crop = Rect((width - size) / 2, (height - size) / 2, (width - size) / 2 + size, (height - size) / 2 + size)
        }
}
