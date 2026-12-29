package io.github.jnbp.watchmixer.link

import android.content.Context
import android.graphics.Bitmap
import com.google.android.gms.wearable.Asset
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import io.github.jnbp.watchmixer.data.Library
import io.github.jnbp.watchmixer.ui.FacePainter
import io.github.jnbp.watchmixer.ui.FaceTime
import io.github.jnbp.watchmixer.ui.phonePalette
import io.github.jnbp.watchmixer.ui.scene
import io.github.jnbp.watchmixer.ui.templateName
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/** Lays the values of the fields and the names of the looks down for the watch. They arrive once it is in reach, and nothing has to run for that. */
object FieldLink {
    suspend fun share(context: Context, library: Library, now: Long?, photo: ByteArray?) {
        val values = library.fields.values
        val pictures = pictures(context, library)
        val request = PutDataMapRequest.create("/fields").apply {
            dataMap.putString("text", values.text)
            dataMap.putLong("countdown", values.countdown ?: -1)
            dataMap.putString("zone", values.zone)
            dataMap.putString("date", values.date.pattern)
            dataMap.putInt("goal", values.goal)
            dataMap.putString("now", now?.toString().orEmpty())
            // One line for each look: its id and its name.
            dataMap.putString("looks", library.looks.joinToString("\n") { "${it.id} ${it.name ?: context.getString(templateName(it.template))}" })
            for ((id, picture) in pictures) dataMap.putAsset("look_$id", Asset.createFromBytes(picture))
            if (photo != null) dataMap.putAsset("photo", Asset.createFromBytes(photo))
        }
        Wearable.getDataClient(context).putDataItem(request.asPutDataRequest().setUrgent()).await()
    }

    /** A small picture of every look, for the list in the watch app. */
    private suspend fun pictures(context: Context, library: Library): Map<Long, ByteArray> = withContext(Dispatchers.Default) {
        val painter = FacePainter(context)
        val phone = phonePalette(context)
        // Always the same time, so that unchanged looks do not travel again.
        val time = FaceTime()
        library.looks.associate { look ->
            val picture = painter.picture(PICTURE, look.design.scene(phone, library.fields, time.hour), time, library.fields)
            look.id to ByteArrayOutputStream().also { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        }
    }

    private const val PICTURE = 220
}
