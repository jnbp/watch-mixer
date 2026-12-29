package io.github.jnbp.watchmixer.apk

import java.io.DataInputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Puts a new watch face document and preview picture into the template package.
 *
 * Files in res/raw and pictures are stored in an APK as they are, so no resource compiler is
 * needed on the phone. Everything else (manifest, names, fonts) stays as Gradle built it.
 */
object TemplateApk {
    private const val DOCUMENT_START = "<WatchFace"

    fun fill(template: File, document: String, preview: ByteArray?, target: File) {
        ZipFile(template).use { zip ->
            val entries = zip.entries().asSequence().filterNot { it.isDirectory || isSignature(it.name) }.toList()
            // Found by content: a release build may shorten the path res/raw/watchface.xml.
            val documentEntry = entries.singleOrNull { it.name.startsWith("res/") && it.name.endsWith(".xml") && isDocument(zip, it) }
                ?: error("The template has no watch face document")
            val previewEntry = entries.singleOrNull { it.name.startsWith("res/") && it.name.endsWith(".png") && isPreview(zip, it) }
            ZipOutputStream(target.outputStream().buffered()).use { out ->
                for (entry in entries) {
                    val bytes = when {
                        entry === documentEntry -> document.toByteArray()
                        entry === previewEntry && preview != null -> preview
                        else -> zip.getInputStream(entry).use { it.readBytes() }
                    }
                    val copy = ZipEntry(entry.name).apply { method = entry.method }
                    // resources.arsc has to stay uncompressed.
                    if (entry.method == ZipEntry.STORED) {
                        copy.size = bytes.size.toLong()
                        copy.compressedSize = bytes.size.toLong()
                        copy.crc = CRC32().apply { update(bytes) }.value
                    }
                    out.putNextEntry(copy)
                    out.write(bytes)
                    out.closeEntry()
                }
            }
        }
    }

    private fun isDocument(zip: ZipFile, entry: ZipEntry): Boolean {
        val head = zip.getInputStream(entry).use { stream -> ByteArray(4096).let { String(it, 0, maxOf(0, stream.read(it))) } }
        return DOCUMENT_START in head
    }

    /** The preview is the only square picture. A PNG names its width and height in bytes 16 to 23. */
    private fun isPreview(zip: ZipFile, entry: ZipEntry): Boolean = zip.getInputStream(entry).use { stream ->
        val head = DataInputStream(stream)
        if (head.skipBytes(16) < 16) false else head.readInt() == head.readInt()
    }

    private fun isSignature(name: String) =
        name.startsWith("META-INF/") && (name.endsWith(".SF") || name.endsWith(".RSA") || name.endsWith(".EC") || name.endsWith("/MANIFEST.MF"))
}
