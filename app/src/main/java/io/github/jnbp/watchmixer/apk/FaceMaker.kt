package io.github.jnbp.watchmixer.apk

import android.content.Context
import android.graphics.Bitmap
import io.github.jnbp.watchmixer.data.Library
import io.github.jnbp.watchmixer.data.OwnPhoto
import io.github.jnbp.watchmixer.face.FaceSpec
import io.github.jnbp.watchmixer.face.Look
import io.github.jnbp.watchmixer.face.Occasions
import io.github.jnbp.watchmixer.face.Schedule
import io.github.jnbp.watchmixer.face.Templates
import io.github.jnbp.watchmixer.ui.FacePainter
import io.github.jnbp.watchmixer.ui.colorsWith
import io.github.jnbp.watchmixer.ui.phonePalette
import io.github.jnbp.watchmixer.ui.sampleTime
import io.github.jnbp.watchmixer.ui.scene
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Makes one watch face out of everything in the [Library]. */
class FaceMaker(private val context: Context) {
    /** With [now], the id of a look, "Automatic" shows that one until the next watch face is sent. */
    suspend fun make(library: Library, now: Long? = null, round: Int = 0): FacePackage {
        val spec = spec(library, now).copy(round = round)
        return FacePackager(context).build(spec, preview(spec))
    }

    private fun spec(library: Library, now: Long?): FaceSpec {
        val phone = phonePalette(context)
        // Photos can be missing on a new phone.
        val photos = OwnPhoto.count(context)
        val looks = library.looks.take(FaceSpec.MAX_LOOKS).map { it.copy(design = it.design.withPhotos(photos)) }
        fun known(id: Long) = looks.indexOfFirst { it.id == id }.takeIf { it >= 0 }
        fun index(id: Long) = known(id) ?: 0
        return FaceSpec(
            looks = looks.mapIndexed { index, look ->
                val colors = look.design.colorsWith(phone)
                // Names have to be in the package already, so looks with a name of their own are numbered.
                Look(if (look.name == null && look.template != null && Templates.byId(look.template) != null) "look_${look.template}" else "look_${index + 1}", look.design, colors.light, colors.dark)
            },
            fields = library.fields,
            schedule = library.plan.takeIf { it.on }?.let { Schedule(index(it.work), index(it.weekend), index(it.otherwise), it.from, it.to) },
            occasions = Occasions(known(library.plan.weather), known(library.plan.lowBattery)),
            now = now?.let(::known),
            change = library.change,
            changeAlways = library.changeAlways,
        )
    }

    /** The picture the watch shows in its list of watch faces. */
    private suspend fun preview(spec: FaceSpec): ByteArray = withContext(Dispatchers.Default) {
        val time = sampleTime(context)
        val scene = spec.looks[spec.now ?: 0].design.scene(phonePalette(context), spec.fields, time.hour)
        val picture = FacePainter(context).picture(450, scene, time, spec.fields)
        ByteArrayOutputStream().also { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }
}
