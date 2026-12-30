package io.github.jnbp.watchmixer

import io.github.jnbp.watchmixer.data.LookCode
import io.github.jnbp.watchmixer.data.SavedLook
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.Surface
import io.github.jnbp.watchmixer.face.Templates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LookCodeTest {
    @Test
    fun aLookSurvivesTheLink() {
        for (template in Templates.all) {
            val look = SavedLook(0, template.id, "Für dich", template.design)
            val link = LookCode.write(look)
            assertTrue("${link.length}", link.length < 1_100)
            assertEquals(look, LookCode.read(link))
        }
    }

    @Test
    fun ownFilesStayAtHome() {
        val design = Templates.all.first().design.copy(font = FaceFont.OWN, surface = Surface.PHOTO)
        val read = LookCode.read(LookCode.write(SavedLook(5, null, null, design)))!!
        assertEquals(FaceFont.OUTFIT, read.design.font)
        assertEquals(Surface.PLAIN, read.design.surface)
    }

    @Test
    fun anythingElseIsNoLook() {
        for (text in listOf("", "https://example.com", "watchmixer://look?d=", "watchmixer://look?d=abc", "watchmixer://look?d=" + "A".repeat(5000))) assertNull(text, LookCode.read(text))
    }
}
