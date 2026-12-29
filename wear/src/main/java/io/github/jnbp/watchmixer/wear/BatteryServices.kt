package io.github.jnbp.watchmixer.wear

import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.SmallImage
import androidx.wear.watchface.complications.data.SmallImageComplicationData
import androidx.wear.watchface.complications.data.SmallImageType
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService

private const val UNKNOWN = "–"

private fun plain(text: String) = PlainComplicationText.Builder(text).build()

/** A percentage with the symbol of the device it belongs to. */
abstract class OneBatteryService(private val icon: Int) : SuspendingComplicationDataSourceService() {
    abstract suspend fun percent(): Int?

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? = data(request.complicationType, percent())

    override fun getPreviewData(type: ComplicationType): ComplicationData? = data(type, 82)

    private fun data(type: ComplicationType, percent: Int?): ComplicationData? {
        val text = percent?.toString() ?: UNKNOWN
        val description = plain(getString(R.string.percent, text))
        val image = MonochromaticImage.Builder(Icon.createWithResource(this, icon)).build()
        return when (type) {
            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder((percent ?: 0).toFloat(), 0f, 100f, description)
                .setText(plain(text)).setMonochromaticImage(image).build()
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(plain(text), description).setMonochromaticImage(image).build()
            else -> null
        }
    }
}

class PhoneBatteryService : OneBatteryService(R.drawable.ic_phone) {
    override suspend fun percent() = Batteries.phone(this)
}

class WatchBatteryService : OneBatteryService(R.drawable.ic_watch) {
    override suspend fun percent() = Batteries.watch(this)
}

/** Watch and phone in one field, drawn by [BatteryPainter] because no complication type has two values. */
class BothBatteriesService : SuspendingComplicationDataSourceService() {
    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? =
        data(request.complicationType, Batteries.watch(this), Batteries.phone(this))

    override fun getPreviewData(type: ComplicationType): ComplicationData? = data(type, 64, 82)

    private fun data(type: ComplicationType, watch: Int, phone: Int?): ComplicationData? {
        val description = plain(getString(R.string.battery_description, phone?.toString() ?: UNKNOWN, watch))
        return when (type) {
            ComplicationType.SMALL_IMAGE -> {
                val picture = Icon.createWithBitmap(BatteryPainter.draw(this, watch, phone))
                SmallImageComplicationData.Builder(SmallImage.Builder(picture, SmallImageType.PHOTO).build(), description).build()
            }
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(plain("$watch·${phone ?: UNKNOWN}"), description).build()
            else -> null
        }
    }
}
