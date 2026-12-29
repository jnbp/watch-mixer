package io.github.jnbp.watchmixer.wear

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.icu.util.TimeZone
import android.os.BatteryManager
import androidx.annotation.DrawableRes
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationText
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.CountDownTimeReference
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.SmallImage
import androidx.wear.watchface.complications.data.SmallImageComplicationData
import androidx.wear.watchface.complications.data.SmallImageType
import androidx.wear.watchface.complications.data.TimeDifferenceComplicationText
import androidx.wear.watchface.complications.data.TimeDifferenceStyle
import androidx.wear.watchface.complications.data.TimeFormatComplicationText
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private fun plain(text: String) = PlainComplicationText.Builder(text).build()

/** A field that shows a short text, with a symbol above it if there is an [icon]. */
abstract class TextService(@param:DrawableRes private val icon: Int?) : SuspendingComplicationDataSourceService() {
    abstract fun text(values: FieldValues): ComplicationText

    /** What the list of fields on the watch shows. */
    abstract val sample: String

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? = data(request.complicationType, text(FieldValues(this)))

    override fun getPreviewData(type: ComplicationType): ComplicationData? = data(type, plain(sample))

    private fun data(type: ComplicationType, text: ComplicationText): ComplicationData? {
        if (type != ComplicationType.SHORT_TEXT) return null
        val builder = ShortTextComplicationData.Builder(text, text)
        icon?.let { builder.setMonochromaticImage(MonochromaticImage.Builder(Icon.createWithResource(this, it)).build()) }
        return builder.build()
    }
}

class OwnTextService : TextService(null) {
    override val sample = "Hello"
    override fun text(values: FieldValues): ComplicationText = plain(values.text.ifEmpty { "–" })
}

/** The days up to a date. The watch counts them down itself, without asking this app. */
class CountdownService : TextService(R.drawable.ic_countdown) {
    override val sample = "12"
    override fun text(values: FieldValues): ComplicationText {
        val day = values.countdown ?: return plain("–")
        if (!day.isAfter(LocalDate.now())) return plain("0")
        val end = day.atStartOfDay(ZoneId.systemDefault()).toInstant()
        return TimeDifferenceComplicationText.Builder(TimeDifferenceStyle.SHORT_SINGLE_UNIT, CountDownTimeReference(end)).setMinimumTimeUnit(TimeUnit.DAYS).build()
    }
}

class OwnDateService : TextService(null) {
    override val sample = "29.12."
    override fun text(values: FieldValues): ComplicationText = TimeFormatComplicationText.Builder(values.date).build()
}

class SecondZoneService : TextService(R.drawable.ic_zone) {
    override val sample = "04:08"
    override fun text(values: FieldValues): ComplicationText = TimeFormatComplicationText.Builder("HH:mm").setTimeZone(TimeZone.getTimeZone(values.zone)).build()
}

/** How warm the battery of the watch is, which hints at heavy work or a hot day. */
class TemperatureService : TextService(R.drawable.ic_temperature) {
    override val sample = "31°"
    override fun text(values: FieldValues): ComplicationText {
        val tenths = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        return plain(if (tenths == 0) "–" else "${(tenths / 10f).roundToInt()}°")
    }
}

/** A field that is one picture. */
abstract class PictureService : SuspendingComplicationDataSourceService() {
    abstract fun picture(): Bitmap?
    abstract fun description(): String

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? = data(request.complicationType)

    override fun getPreviewData(type: ComplicationType): ComplicationData? = data(type)

    private fun data(type: ComplicationType): ComplicationData? {
        if (type != ComplicationType.SMALL_IMAGE) return null
        val picture = picture() ?: MoonPainter.draw(0)
        return SmallImageComplicationData.Builder(SmallImage.Builder(Icon.createWithBitmap(picture), SmallImageType.PHOTO).build(), plain(description())).build()
    }
}

class MoonService : PictureService() {
    override fun picture() = MoonPainter.draw(MoonPainter.phase(System.currentTimeMillis()))
    override fun description() = getString(R.string.moon)
}

class PhotoService : PictureService() {
    override fun picture() = FieldValues(this).photo()
    override fun description() = getString(R.string.photo)
}

/** Counts taps up to a goal for the day, glasses of water for example. */
class CounterService : SuspendingComplicationDataSourceService() {
    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val values = FieldValues(this)
        return data(request.complicationType, values.count, values.goal)
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? = data(type, 3, 8)

    private fun data(type: ComplicationType, count: Int, goal: Int): ComplicationData? {
        if (type != ComplicationType.RANGED_VALUE) return null
        val tap = PendingIntent.getBroadcast(this, 0, Intent(this, CounterTap::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return RangedValueComplicationData.Builder(count.coerceAtMost(goal).toFloat(), 0f, goal.toFloat(), plain(getString(R.string.counter_state, count, goal)))
            .setText(plain("$count")).setMonochromaticImage(MonochromaticImage.Builder(Icon.createWithResource(this, R.drawable.ic_counter)).build())
            .setTapAction(tap).build()
    }
}

/** One more. After the goal the next tap starts over. */
class CounterTap : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val values = FieldValues(context)
        values.count = if (values.count >= values.goal) 0 else values.count + 1
        values.refresh(CounterService::class.java)
    }
}
