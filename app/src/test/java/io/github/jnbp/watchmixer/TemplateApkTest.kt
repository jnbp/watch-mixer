package io.github.jnbp.watchmixer

import io.github.jnbp.watchmixer.apk.TemplateApk
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Test

class TemplateApkTest {
    private fun font(name: String) = File("../shared/res/font/$name.ttf").readBytes()

    /** A release build shortens the paths, so the stand-in is known by its content alone. */
    @Test
    fun theOwnFontReplacesOnlyItsStandIn() {
        val template = File.createTempFile("template", ".apk")
        val target = File.createTempFile("target", ".apk")
        val files = mapOf("res/a.xml" to "<WatchFace/>".toByteArray(), "res/b.ttf" to font("wm_own"), "res/c.ttf" to font("wm_outfit"))
        ZipOutputStream(template.outputStream()).use { zip ->
            for ((name, bytes) in files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
            }
        }
        TemplateApk.fill(template, "<WatchFace/>", null, target, font("wm_lines"))
        ZipFile(target).use { zip ->
            fun content(name: String) = zip.getInputStream(zip.getEntry(name)).use { it.readBytes() }
            assertArrayEquals(font("wm_lines"), content("res/b.ttf"))
            assertArrayEquals(font("wm_outfit"), content("res/c.ttf"))
        }
        template.delete()
        target.delete()
    }
}
