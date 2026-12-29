package io.github.jnbp.watchmixer.data

import android.content.Context
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import java.io.File

/** The font file the user has loaded. There is one, and all looks that use it share it. */
object OwnFont {
    private const val LARGEST = 3_000_000
    private const val NEEDED = "0123456789:"

    private fun file(context: Context) = File(context.filesDir, "own_font.ttf")

    /** Changes with every loaded file. */
    fun version(context: Context): Int = file(context).lastModified().hashCode()

    fun exists(context: Context): Boolean = file(context).exists()

    fun bytes(context: Context): ByteArray? = file(context).takeIf { it.exists() }?.readBytes()

    fun typeface(context: Context): Typeface? = file(context).takeIf { it.exists() }?.let { open(it) }

    /** Takes over the font behind [uri]. False if it is none, too large or has no digits. */
    fun load(context: Context, uri: Uri): Boolean {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val data = ByteArray(LARGEST + 1)
            var size = 0
            while (size < data.size) {
                val read = input.read(data, size, data.size - size)
                if (read < 0) break
                size += read
            }
            data.copyOf(size)
        } ?: return false
        if (bytes.size > LARGEST || !FontFile.isFont(bytes)) return false
        try {
            if (!FontFile.draws(bytes, NEEDED)) return false
        } catch (_: IndexOutOfBoundsException) {
            // A damaged file points outside of itself.
            return false
        }
        val test = File(context.cacheDir, "test_font.ttf")
        try {
            test.writeBytes(bytes)
            val digits = measure(open(test) ?: return false) ?: return false
            test.writeBytes(FontFile.fit(bytes, digits))
            measure(open(test) ?: return false) ?: return false
            test.copyTo(file(context), overwrite = true)
            return true
        } finally {
            test.delete()
        }
    }

    private fun measure(typeface: Typeface): DigitSize? {
        val paint = Paint().apply { textSize = 1000f; this.typeface = typeface }
        val zero = Rect().also { paint.getTextBounds("0", 0, 1, it) }
        if (zero.isEmpty) return null
        return DigitSize(paint.measureText("12") / 1000, -zero.bottom / 1000f, -zero.top / 1000f)
    }

    private fun open(file: File): Typeface? = try {
        Typeface.Builder(file).build()
    } catch (_: RuntimeException) {
        null
    }
}
