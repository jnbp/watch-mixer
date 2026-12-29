package io.github.jnbp.watchmixer.wear

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.Wearable
import java.io.File
import java.time.LocalDate

/** What the phone has set for the fields. It is kept here, so the fields work without the phone. */
class FieldValues(private val context: Context) {
    private val store = context.getSharedPreferences("fields", Context.MODE_PRIVATE)
    private val photoFile = File(context.filesDir, "field_photo.png")

    val text: String get() = store.getString("text", null).orEmpty()

    /** The day the countdown runs to, or null. */
    val countdown: LocalDate? get() = store.getLong("countdown", -1).takeIf { it >= 0 }?.let(LocalDate::ofEpochDay)
    val zone: String get() = store.getString("zone", null) ?: "UTC"
    val date: String get() = store.getString("date", null) ?: "EEE d"
    val goal: Int get() = store.getInt("goal", 8).coerceAtLeast(1)

    /** The taps of today. A new day starts at zero. */
    var count: Int
        get() = if (store.getLong("countDay", 0) == LocalDate.now().toEpochDay()) store.getInt("count", 0) else 0
        set(value) = store.edit { putInt("count", value).putLong("countDay", LocalDate.now().toEpochDay()) }

    /** The photo as a disc of the size of a field. */
    fun photo(): Bitmap? {
        val photo = (if (photoFile.exists()) BitmapFactory.decodeFile(photoFile.path) else null)?.scale(SIZE, SIZE) ?: return null
        val disc = createBitmap(SIZE, SIZE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        Canvas(disc).drawCircle(SIZE / 2f, SIZE / 2f, SIZE / 2f, paint)
        return disc
    }

    /** Takes over what the phone has laid down. Blocks, so only off the main thread. */
    fun take(data: DataMap) {
        store.edit {
            putString("text", data.getString("text"))
            putLong("countdown", data.getLong("countdown", -1))
            putString("zone", data.getString("zone"))
            putString("date", data.getString("date"))
            putInt("goal", data.getInt("goal", 8))
        }
        val photo = data.getAsset("photo")
        if (photo == null) {
            photoFile.delete()
        } else {
            Tasks.await(Wearable.getDataClient(context).getFdForAsset(photo)).inputStream.use { input -> photoFile.outputStream().use { input.copyTo(it) } }
        }
        refresh()
    }

    /** Lets the watch face ask the fields again. */
    fun refresh() = SERVICES.forEach { refresh(it) }

    fun refresh(service: Class<*>) = ComplicationDataSourceUpdateRequester.create(context, ComponentName(context, service)).requestUpdateAll()

    companion object {
        const val SIZE = 264
        private val SERVICES = listOf(
            OwnTextService::class.java, CountdownService::class.java, OwnDateService::class.java, SecondZoneService::class.java, PhotoService::class.java, CounterService::class.java,
        )
    }
}
