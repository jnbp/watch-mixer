package io.github.jnbp.watchmixer

import io.github.jnbp.watchmixer.face.ColorSet
import io.github.jnbp.watchmixer.face.ColorSets
import io.github.jnbp.watchmixer.face.Colors
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Mode
import io.github.jnbp.watchmixer.face.Palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorsTest {
    @Test
    fun aColorSurvivesTheWayThroughTheSliders() {
        val colors = ColorSets.all.flatMap { listOf(it.light, it.dark) }.flatMap { listOf(it.dial, it.ink, it.accent) } + listOf("#000000", "#ffffff", "#ff0000", "#00ff00", "#0000ff", "#808080")
        for (color in colors) {
            val (hue, saturation, brightness) = Colors.toHsv(color)
            assertEquals(color, Colors.fromHsv(hue, saturation, brightness))
        }
    }

    @Test
    fun coloursForAllWatchesStayAsTheyWereMixed() {
        val mixed = Palette(dial = "#7a1420", ink = "#ffffff", accent = "#e0b060")
        for (mode in Mode.entries) {
            val design = Design(mode = mode).tried(Trial(ColorSet("own_1", mixed, mixed)))
            assertEquals(Mode.DARK, design.mode)
            assertEquals(mixed, design.colors.dark)
        }
        assertEquals(Design(), Design().tried(null))
        assertTrue(Design().tried(Trial(null)).black)
    }

    @Test
    fun blackOnWhiteHasTheHighestContrast() {
        assertEquals(21f, Colors.contrast("#000000", "#ffffff"), 0.01f)
        assertEquals("#000000", Colors.readable("#ffe08a"))
    }

    @Test
    fun coloursOfAPhotoStayReadable() {
        val photos = listOf(
            IntArray(2304) { if (it % 5 == 0) 0xd0602a else 0x7a9cc0 },
            IntArray(2304) { if (it % 9 == 0) 0xf2c14e else 0x14202c },
            IntArray(2304) { 0x808080 },
            IntArray(2304) { it * 7919 and 0xffffff },
            IntArray(2304) { 0xffffff },
            IntArray(2304) { 0 },
        )
        for (photo in photos) {
            val palette = Colors.ofPhoto(photo)
            assertTrue("$palette", Colors.contrast(palette.dial, palette.ink) >= 7f)
            assertTrue("$palette", Colors.contrast(palette.dial, palette.accent) >= 3f)
        }
    }
}
