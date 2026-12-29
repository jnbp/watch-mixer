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
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.Asset
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.Wearable
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What the phone has set for the fields. It is kept here, so the fields work without the phone. */
class FieldValues(private val context: Context) {
    private val store = context.getSharedPreferences("fields", Context.MODE_PRIVATE)
    private val photoFile = File(context.filesDir, "field_photo.png")
    private val pictures = File(context.filesDir, "looks")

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

    /** One more. After the goal the next tap starts over. */
    fun countOne() {
        count = if (count >= goal) 0 else count + 1
        refresh(CounterService::class.java)
    }

    /** The looks on the phone, each with its id and name. */
    val looks: List<Pair<String, String>>
        get() = store.getString("looks", null).orEmpty().lines().filter { it.isNotEmpty() }.map { it.substringBefore(' ') to it.substringAfter(' ') }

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
            putString("looks", data.getString("looks"))
            // The look the watch has asked for, or nothing for the usual order.
            putString("current", data.getString("now"))
        }
        val photo = data.getAsset("photo")
        if (photo == null) photoFile.delete() else keep(photo, photoFile)
        pictures.mkdirs()
        val known = looks.map { it.first }
        pictures.listFiles()?.filter { it.nameWithoutExtension !in known }?.forEach { it.delete() }
        for (id in known) data.getAsset("look_$id")?.let { keep(it, File(pictures, "$id.png")) }
        changeCount.value++
        refresh()
    }

    private fun keep(asset: Asset, file: File) =
        Tasks.await(Wearable.getDataClient(context).getFdForAsset(asset)).inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }

    fun picture(look: String): Bitmap? = File(pictures, "$look.png").takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    /** The look "Automatic" shows, as far as this app knows: the one chosen here, or the first. */
    var current: String?
        get() = store.getString("current", null)?.takeIf { id -> looks.any { it.first == id } } ?: looks.firstOrNull()?.first
        set(value) = store.edit { putString("current", value) }

    /** Lets the watch face ask the fields again, and the system the tiles. */
    fun refresh() {
        SERVICES.forEach { refresh(it) }
        for (tile in listOf(CountdownTile::class.java, CounterTile::class.java, LooksTile::class.java)) TileService.getUpdater(context).requestUpdate(tile)
    }

    fun refresh(service: Class<*>) = ComplicationDataSourceUpdateRequester.create(context, ComponentName(context, service)).requestUpdateAll()

    companion object {
        const val SIZE = 264
        private val changeCount = MutableStateFlow(0)

        /** Rises whenever something new came from the phone. */
        val changes: StateFlow<Int> = changeCount
        private val SERVICES = listOf(
            OwnTextService::class.java, CountdownService::class.java, OwnDateService::class.java, SecondZoneService::class.java, PhotoService::class.java, CounterService::class.java,
        )
    }
}
