package io.github.jnbp.watchmixer.data

import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.Surface
import io.github.jnbp.watchmixer.face.Templates
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream

/** A look as a link, small enough for a QR code. Everything is in the link itself, nothing is stored anywhere. */
object LookCode {
    private const val START = "watchmixer://look?d="

    /** Longer texts are no look, whatever somebody has put into a code. */
    private const val LONGEST = 4_000
    private const val LARGEST = 20_000

    fun write(look: SavedLook): String {
        // The own font and the own photos stay on this phone.
        val design = with(look.design) {
            copy(
                font = if (font == FaceFont.OWN) FaceFont.OUTFIT else font, valuesFont = valuesFont.takeIf { it != FaceFont.OWN }, inscriptionFont = inscriptionFont.takeIf { it != FaceFont.OWN },
                surface = if (surface == Surface.PHOTO || surface == Surface.PHOTOS) Surface.PLAIN else surface, photo = 0, photos = 1,
            )
        }
        val packed = ByteArrayOutputStream()
        DeflaterOutputStream(packed).use { it.write(LibraryJson.writeLook(look.copy(id = 0, design = design)).toByteArray()) }
        return START + Base64.getUrlEncoder().withoutPadding().encodeToString(packed.toByteArray())
    }

    /** The look in a link, or null if it holds none. */
    fun read(link: String): SavedLook? {
        if (!link.startsWith(START) || link.length > LONGEST) return null
        return try {
            val packed = Base64.getUrlDecoder().decode(link.removePrefix(START))
            val text = InflaterInputStream(packed.inputStream()).use { input ->
                val bytes = ByteArray(LARGEST)
                var size = 0
                while (size < bytes.size) {
                    val read = input.read(bytes, size, bytes.size - size)
                    if (read < 0) break
                    size += read
                }
                String(bytes, 0, size)
            }
            LibraryJson.readLook(text).let { look ->
                look.copy(template = look.template?.takeIf { Templates.byId(it) != null }, name = look.name?.replace(Regex("\\s+"), " ")?.trim()?.take(30)?.ifEmpty { null })
            }
        } catch (_: Exception) {
            null
        }
    }
}
