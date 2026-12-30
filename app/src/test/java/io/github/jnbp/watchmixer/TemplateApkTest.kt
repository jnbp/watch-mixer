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

    @Test
    fun theOwnPhotoReplacesOnlyItsStandIn() {
        val template = File.createTempFile("template", ".apk")
        val target = File.createTempFile("target", ".apk")
        val pictures = File("../watchface/src/main/res/drawable-nodpi").listFiles()!!.toList() + File("../shared/res/drawable-nodpi").listFiles()!!
        ZipOutputStream(template.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("res/a.xml"))
            zip.write("<WatchFace/>".toByteArray())
            for (picture in pictures) {
                zip.putNextEntry(ZipEntry("res/${picture.name}"))
                zip.write(picture.readBytes())
            }
        }
        val photo = "a photo".toByteArray()
        val other = "another photo".toByteArray()
        val preview = "a preview".toByteArray()
        TemplateApk.fill(template, "<WatchFace/>", preview, target, ownPhotos = mapOf(0 to photo, 2 to other))
        ZipFile(target).use { zip ->
            for (picture in pictures) {
                val expected = if (picture.name == "wm_photo.png") photo else if (picture.name == "wm_photo_3.png") other else if (picture.name == "preview.png") preview else picture.readBytes()
                assertArrayEquals(picture.name, expected, zip.getInputStream(zip.getEntry("res/${picture.name}")).use { it.readBytes() })
            }
        }
        template.delete()
        target.delete()
    }
}
