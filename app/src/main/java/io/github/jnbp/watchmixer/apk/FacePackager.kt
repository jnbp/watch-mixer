package io.github.jnbp.watchmixer.apk

import android.content.Context
import com.google.android.wearable.watchface.validator.client.DwfValidatorFactory
import io.github.jnbp.watchmixer.data.OwnFont
import io.github.jnbp.watchmixer.data.OwnPhoto
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.FaceSpec
import io.github.jnbp.watchmixer.face.Surface
import io.github.jnbp.watchmixer.face.WatchFaceXml
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A signed watch face and the token of Google's validator, without which the watch refuses it. */
class FacePackage(val file: File, val token: String, val buildMillis: Long, val validateMillis: Long)

class FacePackager(private val context: Context) {
    suspend fun build(spec: FaceSpec, preview: ByteArray): FacePackage = withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir, "faces").apply { mkdirs() }
        val template = File(folder, "template.apk")
        val unsigned = File(folder, "unsigned.apk")
        val signed = File(folder, "watchface.apk")
        val start = System.currentTimeMillis()
        context.assets.open("watchface-template.apk").use { input -> template.outputStream().use { input.copyTo(it) } }
        TemplateApk.fill(
            template, WatchFaceXml(spec, context.packageName).write(), preview, unsigned,
            ownFont = if (spec.looks.any { it.design.font == FaceFont.OWN }) OwnFont.bytes(context) else null,
            ownPhotos = spec.looks.flatMap { look ->
                when (look.design.surface) {
                    Surface.PHOTO -> listOf(look.design.photo)
                    Surface.PHOTOS -> List(look.design.photos) { it }
                    else -> emptyList()
                }
            }.distinct().mapNotNull { place -> OwnPhoto.bytes(context, place)?.let { place to it } }.toMap(),
        )
        ApkSigning.sign(unsigned, signed, DeviceKey.signer())
        val built = System.currentTimeMillis()
        val result = DwfValidatorFactory.create().validate(signed, context.packageName)
        if (result.failures().isNotEmpty()) throw IOException("Validator: ${result.failures()}")
        FacePackage(signed, result.validationToken(), built - start, System.currentTimeMillis() - built)
    }
}
