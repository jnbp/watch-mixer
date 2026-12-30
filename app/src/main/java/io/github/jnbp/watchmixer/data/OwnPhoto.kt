package io.github.jnbp.watchmixer.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.net.Uri
import androidx.core.graphics.get
import io.github.jnbp.watchmixer.face.Design
import java.io.ByteArrayOutputStream
import java.io.File

/** The photos the user has picked for the dial. They fill the places from 0 one after the other. */
object OwnPhoto {
    /** As wide and high as a watch face. */
    private const val SIZE = 450

    /** So many points in each direction are enough to find the colours of a photo. */
    private const val POINTS = 48

    private fun file(context: Context, place: Int) = File(context.filesDir, if (place == 0) "own_photo.png" else "own_photo_${place + 1}.png")

    fun count(context: Context): Int = (0 until Design.MAX_PHOTOS).takeWhile { file(context, it).exists() }.size

    /** Changes with every picked photo. */
    fun version(context: Context): Int = (0 until Design.MAX_PHOTOS).map { file(context, it).lastModified() }.hashCode()

    fun bytes(context: Context, place: Int = 0): ByteArray? = file(context, place).takeIf { it.exists() }?.readBytes()

    fun picture(context: Context, place: Int): Bitmap? = file(context, place).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    /** Keeps the middle of the photo behind [uri] in the size of a watch face. */
    fun load(context: Context, uri: Uri, place: Int) {
        val bytes = ByteArrayOutputStream().also { square(context, uri, SIZE).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        // Written aside first, so that no half photo stays behind.
        val new = File(context.cacheDir, "own_photo.png")
        new.writeBytes(bytes)
        new.copyTo(file(context, place), overwrite = true)
        new.delete()
    }

    /** Takes the photo out of [place]. The ones behind it move up. */
    fun remove(context: Context, place: Int) {
        val count = count(context)
        for (next in place + 1 until count) file(context, next).copyTo(file(context, next - 1), overwrite = true)
        file(context, count - 1).delete()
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
