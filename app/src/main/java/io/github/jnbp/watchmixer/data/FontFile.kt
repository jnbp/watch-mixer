package io.github.jnbp.watchmixer.data

import java.nio.ByteBuffer
import kotlin.math.roundToInt

/** How large the digits of a font are, in parts of its size. [bottom] and [top] are those of the zero. */
class DigitSize(val width: Float, val bottom: Float, val top: Float)

/** Changes a few numbers in a font file, so that every font sits on the dial like the built-in ones. */
object FontFile {
    private const val TRUETYPE = 0x00010000
    private const val TRUETYPE_APPLE = 0x74727565
    private const val OPENTYPE = 0x4f54544f

    /** The width of "12" and the height of the digits that the dials are made for. */
    private const val WIDTH = 1.16f
    private const val HEIGHT = 0.74f

    fun isFont(bytes: ByteArray): Boolean = bytes.size > 12 && ByteBuffer.wrap(bytes).getInt(0) in listOf(TRUETYPE, TRUETYPE_APPLE, OPENTYPE)

    /** Whether the font itself draws all these characters. Android would quietly take missing ones from another font. */
    fun draws(bytes: ByteArray, text: String): Boolean {
        val font = ByteBuffer.wrap(bytes)
        val cmap = tables(font)["cmap"] ?: return false
        val maps = (0 until minOf(font.getShort(cmap + 2).toInt(), 32)).map { cmap + font.getInt(cmap + 4 + 8 * it + 4) }.distinct()
        return text.all { character -> maps.any { glyph(font, it, character.code) != 0 } }
    }

    /** The number of the glyph in a table of format 4 or 12, which all current fonts have. */
    private fun glyph(font: ByteBuffer, map: Int, code: Int): Int {
        fun number(at: Int) = font.getShort(at).toInt() and 0xffff
        when (number(map)) {
            4 -> {
                val doubled = number(map + 6)
                for (at in 0 until doubled step 2) {
                    if (number(map + 14 + at) < code) continue
                    val start = number(map + 16 + doubled + at)
                    if (start > code) return 0
                    val delta = number(map + 16 + 2 * doubled + at)
                    val offsetAt = map + 16 + 3 * doubled + at
                    val offset = number(offsetAt)
                    if (offset == 0) return code + delta and 0xffff
                    val found = number(offsetAt + offset + 2 * (code - start))
                    return if (found == 0) 0 else found + delta and 0xffff
                }
            }
            12 -> for (group in 0 until font.getInt(map + 12)) {
                val at = map + 16 + 12 * group
                if (code in font.getInt(at)..font.getInt(at + 4)) return font.getInt(at + 8) + code - font.getInt(at)
            }
        }
        return 0
    }

    private fun tables(font: ByteBuffer): Map<String, Int> = (0 until font.getShort(4)).associate { index ->
        val record = 12 + 16 * index
        String(font.array(), record, 4, Charsets.US_ASCII) to font.getInt(record + 8)
    }

    /** A copy with digits that fit the dial and lines that are centred on them. */
    fun fit(bytes: ByteArray, digits: DigitSize): ByteArray {
        val font = ByteBuffer.wrap(bytes.copyOf())
        val tables = tables(font)
        val head = tables["head"] ?: return bytes
        val before = font.getShort(head + 18).toInt() and 0xffff
        // The outlines of OpenType fonts carry a size of their own, so only the others can be scaled here.
        val wanted = if ("glyf" in tables) minOf(WIDTH / digits.width, HEIGHT / (digits.top - digits.bottom), 1.3f) else 1f
        val units = (before / wanted).roundToInt().coerceIn(16, 16384)
        val scale = before / units.toFloat()
        font.putShort(head + 18, units.toShort())
        val middle = (digits.bottom + digits.top) / 2 * scale
        val ascent = ((middle + 0.62f) * units).roundToInt().toShort()
        val descent = ((middle - 0.62f) * units).roundToInt().toShort()
        tables["hhea"]?.let { font.putShort(it + 4, ascent).putShort(it + 6, descent).putShort(it + 8, 0) }
        tables["OS/2"]?.let {
            font.putShort(it + 68, ascent).putShort(it + 70, descent).putShort(it + 72, 0)
            font.putShort(it + 74, ascent).putShort(it + 76, (-descent).toShort())
        }
        return font.array()
    }
}
