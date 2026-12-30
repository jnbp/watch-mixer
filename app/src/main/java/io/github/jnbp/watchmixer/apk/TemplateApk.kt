package io.github.jnbp.watchmixer.apk

import java.io.DataInputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Puts a new watch face document, a preview picture, an own font and own photos into the template package.
 *
 * Files in res/raw and pictures are stored in an APK as they are, so no resource compiler is
 * needed on the phone. Everything else (manifest, names, the other fonts) stays as Gradle built it.
 */
object TemplateApk {
    private const val DOCUMENT_START = "<WatchFace"

    /** Written into the names of the stand-in for an own font. */
    private val OWN_FONT = "WatchMixerOwnFont".toByteArray()

    /** The stand-ins for own photos are known by their size, see tools/surface_pictures.py. */
    private val PHOTO_HEIGHTS = listOf(449, 447, 446, 445)

    fun fill(template: File, document: String, preview: ByteArray?, target: File, ownFont: ByteArray? = null, ownPhotos: Map<Int, ByteArray> = emptyMap()) {
        ZipFile(template).use { zip ->
            val entries = zip.entries().asSequence().filterNot { it.isDirectory || isSignature(it.name) }.toList()
            // Found by content: a release build may shorten the path res/raw/watchface.xml.
            val documentEntry = entries.singleOrNull { it.name.startsWith("res/") && it.name.endsWith(".xml") && isDocument(zip, it) }
                ?: error("The template has no watch face document")
            val previewEntry = entries.singleOrNull { it.name.startsWith("res/") && it.name.endsWith(".png") && isPreview(zip, it) }
            val fontEntry = if (ownFont == null) null else entries.singleOrNull { it.name.startsWith("res/") && it.name.endsWith(".ttf") && isOwnFont(zip, it) }
                ?: error("The template has no place for an own font")
            val photoEntries = ownPhotos.entries.associate { (place, photo) ->
                val entry = entries.singleOrNull { it.name.startsWith("res/") && it.name.endsWith(".png") && size(zip, it) == 450 to PHOTO_HEIGHTS[place] }
                (entry ?: error("The template has no place for own photo $place")) to photo
            }
            ZipOutputStream(target.outputStream().buffered()).use { out ->
                for (entry in entries) {
                    val bytes = when {
                        entry === documentEntry -> document.toByteArray()
                        ownFont != null && entry === fontEntry -> ownFont
                        entry in photoEntries -> photoEntries.getValue(entry)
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

    /** The preview is the only square picture. */
    private fun isPreview(zip: ZipFile, entry: ZipEntry): Boolean = size(zip, entry)?.let { (width, height) -> width == height } == true

    /** A PNG names its width and height in bytes 16 to 23. */
    private fun size(zip: ZipFile, entry: ZipEntry): Pair<Int, Int>? = zip.getInputStream(entry).use { stream ->
        val head = DataInputStream(stream)
        if (head.skipBytes(16) < 16) null else head.readInt() to head.readInt()
    }

    private fun isOwnFont(zip: ZipFile, entry: ZipEntry): Boolean {
        val bytes = zip.getInputStream(entry).use { it.readBytes() }
        return (0..bytes.size - OWN_FONT.size).any { start -> OWN_FONT.indices.all { bytes[start + it] == OWN_FONT[it] } }
    }

    private fun isSignature(name: String) =
        name.startsWith("META-INF/") && (name.endsWith(".SF") || name.endsWith(".RSA") || name.endsWith(".EC") || name.endsWith("/MANIFEST.MF"))
}
