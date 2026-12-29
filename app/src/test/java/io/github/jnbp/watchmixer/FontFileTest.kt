package io.github.jnbp.watchmixer

import io.github.jnbp.watchmixer.data.DigitSize
import io.github.jnbp.watchmixer.data.FontFile
import java.io.File
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FontFileTest {
    private val outfit = File("../shared/res/font/wm_outfit.ttf").readBytes()

    private fun units(font: ByteArray): Int {
        val buffer = ByteBuffer.wrap(font)
        val head = (0 until buffer.getShort(4)).map { 12 + 16 * it }.first { String(font, it, 4) == "head" }
        return buffer.getShort(buffer.getInt(head + 8) + 18).toInt()
    }

    @Test
    fun wideDigitsBecomeSmaller() {
        val fitted = FontFile.fit(outfit, DigitSize(width = 2.32f, bottom = 0f, top = 0.7f))
        assertEquals(units(outfit) * 2f, units(fitted).toFloat(), 2f)
        assertEquals(outfit.size, fitted.size)
    }

    @Test
    fun missingCharactersAreFound() {
        assertTrue(FontFile.draws(outfit, "0123456789:"))
        assertFalse(FontFile.draws(outfit, "1\u4e00"))
    }

    @Test
    fun onlyFontsAreTaken() {
        assertTrue(FontFile.isFont(outfit))
        assertFalse(FontFile.isFont("no font, just some text".toByteArray()))
    }
}
