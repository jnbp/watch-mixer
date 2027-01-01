package io.github.jnbp.watchmixer.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Typeface
import androidx.annotation.DrawableRes
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withClip
import androidx.core.graphics.withSave
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.data.OwnFont
import io.github.jnbp.watchmixer.data.OwnPhoto
import io.github.jnbp.watchmixer.face.Bar
import io.github.jnbp.watchmixer.face.Box
import io.github.jnbp.watchmixer.face.Cover
import io.github.jnbp.watchmixer.face.Curved
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Disc
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.Field
import io.github.jnbp.watchmixer.face.FieldSource
import io.github.jnbp.watchmixer.face.FieldValues
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.face.Label
import io.github.jnbp.watchmixer.face.LabelValue
import io.github.jnbp.watchmixer.face.Layer
import io.github.jnbp.watchmixer.face.Line
import io.github.jnbp.watchmixer.face.Oval
import io.github.jnbp.watchmixer.face.Picture
import io.github.jnbp.watchmixer.face.RimArc
import io.github.jnbp.watchmixer.face.Ring
import io.github.jnbp.watchmixer.face.Scene
import io.github.jnbp.watchmixer.face.SceneBuilder
import io.github.jnbp.watchmixer.face.Shape
import io.github.jnbp.watchmixer.face.Shown
import io.github.jnbp.watchmixer.face.Side
import io.github.jnbp.watchmixer.face.Sign
import io.github.jnbp.watchmixer.face.Sky
import io.github.jnbp.watchmixer.face.Slice
import io.github.jnbp.watchmixer.face.Turn
import java.util.Locale

/** The moment a preview shows. */
data class FaceTime(
    val hour: Int = 10,
    val minute: Int = 8,
    val second: Float = 37f,
    val day: Int = 28,
    val weekday: String = "",
    val hours24: Boolean = true,
    /** 1 is Sunday. */
    val dayOfWeek: Int = 2,
    val moon: Int = 1,
    val month: String = "",
) {
    fun angle(turn: Turn): Float = when (turn) {
        Turn.NONE -> 0f
        Turn.HOUR_STEP -> hour % 12 * 30f
        Turn.DATE -> (day - 1) * 360f / 31
        Turn.HOUR -> hour % 12 * 30f + minute * 0.5f
        Turn.MINUTE -> minute * 6f
        Turn.HOUR_SMOOTH -> hour % 12 * 30f + minute * 0.5f + second / 120
        Turn.MINUTE_SMOOTH -> minute * 6f + second * 0.1f
        Turn.SECOND -> second.toInt() * 6f
        Turn.SECOND_SMOOTH -> second * 6f
        Turn.DAY -> hour * 15f + minute * 0.25f
        Turn.BATTERY -> 0.64f * 360
        Turn.STEPS -> 0.72f * 360
        Turn.FULL -> 360f
    }

    /** Only the watch knows its weather, so the preview shows a friendly day. */
    fun shows(shown: Shown?): Boolean = when (shown) {
        null, Shown.WeatherKnown -> true
        is Shown.Weekday -> shown.day == dayOfWeek
        is Shown.Moon -> shown.phase == moon
        is Shown.Weather -> shown.sky == Sky.PARTLY
        is Shown.ForecastKnown -> true
        is Shown.Forecast -> shown.sky == listOf(Sky.SUN, Sky.SUN, Sky.PARTLY, Sky.CLOUDS, Sky.CLOUDS, Sky.RAIN, Sky.RAIN, Sky.CLOUDS)[(shown.hours - 1) % 8]
        is Shown.Photo -> shown.index == hour % shown.count
        is Shown.Bit -> (hourText + minuteText + second.toInt().toString().padStart(2, '0'))[shown.place].digitToInt() and shown.value != 0
    }

    val hourText: String get() = (if (hours24) hour else (hour + 11) % 12 + 1).toString().padStart(2, '0')
    val minuteText: String get() = minute.toString().padStart(2, '0')
}

/** Draws a [Scene] on the phone, with the same shapes the watch gets. */
class FacePainter(private val context: Context) {
    private val fonts = mutableMapOf<FaceFont, Typeface?>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG)
    private val path = Path()
    private val colors = mutableMapOf<String, Int>()
    private val covers = mutableMapOf<String, Bitmap?>()
    private val tints = mutableMapOf<String, PorterDuffColorFilter>()
    private val whole = RectF(-Scene.RADIUS, -Scene.RADIUS, Scene.RADIUS, Scene.RADIUS)
    private var shadow: Int? = null

    /** Fills a square of [size] pixels at the origin. */
    fun draw(canvas: Canvas, size: Float, scene: Scene, time: FaceTime, fields: Fields, ambient: Boolean = false) {
        path.rewind()
        path.addCircle(size / 2, size / 2, size / 2, Path.Direction.CW)
        canvas.withClip(path) {
            translate(size / 2, size / 2)
            scale(size / 2 / Scene.RADIUS, size / 2 / Scene.RADIUS)
            drawColor((if (ambient) "#ff000000" else scene.background).toColorInt())
            if (!ambient) scene.dial.forEach { layer(this, it, time) }
            fields(this, scene.fields, ambient)
            (if (ambient) scene.alwaysOn else scene.hands).forEach { layer(this, it, time) }
        }
    }

    fun picture(size: Int, scene: Scene, time: FaceTime, fields: Fields): Bitmap =
        createBitmap(size, size).also { draw(Canvas(it), size.toFloat(), scene, time, fields) }

    /** One layer around the origin, as large as the [Scene]. With [shadow] it is drawn in that colour alone. */
    fun layer(canvas: Canvas, layer: Layer, time: FaceTime, shadow: Int? = null) = canvas.withSave {
        if (!time.shows(layer.shown)) return@withSave
        this@FacePainter.shadow = shadow
        translate(layer.x, layer.y)
        rotate(if (layer.back) -time.angle(layer.turn) else time.angle(layer.turn))
        layer.shapes.forEach { shape(this, it, time) }
        this@FacePainter.shadow = null
    }

    /** At rest they step back, or stay as thin light signs if the user wants them. */
    fun fields(canvas: Canvas, fields: Fields, resting: Boolean = false) {
        if (resting && !fields.resting) return
        val layer = if (resting) canvas.saveLayerAlpha(-Scene.RADIUS, -Scene.RADIUS, Scene.RADIUS, Scene.RADIUS, 150) else null
        fields.sources.forEach { (field, source) -> complication(canvas, field, source, fields, !resting) }
        if (layer != null) canvas.restoreToCount(layer)
    }

    private fun shape(canvas: Canvas, shape: Shape, time: FaceTime) {
        fill(shape.color)
        when (shape) {
            is Disc -> canvas.drawCircle(shape.x, shape.y, shape.r, paint)
            is Oval -> canvas.drawOval(shape.x - shape.width / 2, shape.y - shape.height / 2, shape.x + shape.width / 2, shape.y + shape.height / 2, paint)
            is Ring -> canvas.drawCircle(shape.x, shape.y, shape.r, stroke(shape.width))
            is Line -> canvas.drawLine(shape.x1, shape.y1, shape.x2, shape.y2, stroke(shape.width))
            is Bar -> {
                shape.outline?.let { stroke(it) }
                canvas.drawRoundRect(-shape.width / 2, -shape.to, shape.width / 2, -shape.from, shape.round, shape.round, paint)
            }
            is Box -> canvas.drawRoundRect(
                shape.x - shape.width / 2, shape.y - shape.height / 2, shape.x + shape.width / 2, shape.y + shape.height / 2, shape.round, shape.round, paint,
            )
            is Slice -> {
                val end = if (shape.endTurn == Turn.NONE) shape.end else time.angle(shape.endTurn)
                canvas.drawArc(shape.x - shape.r, shape.y - shape.r, shape.x + shape.r, shape.y + shape.r, shape.start - 90, end - shape.start, true, paint)
            }
            is RimArc -> {
                val length = time.angle(shape.end) * shape.sweep / 360
                val start = if (shape.backwards) shape.start + shape.sweep - length else shape.start
                canvas.drawArc(shape.x - shape.r, shape.y - shape.r, shape.x + shape.r, shape.y + shape.r, start - 90, length, false, stroke(shape.width, shape.round))
            }
            is Label -> {
                fun write() = text(canvas, words(shape.value, time), shape.x, shape.y, shape.size, font(shape.font), shape.side)
                val halo = shape.halo
                if (halo != null && halo.soft) {
                    // The light itself, and below it once more, so that it is strong enough.
                    paint.setShadowLayer(halo.width, 0f, 0f, halo.color.toColorInt())
                    write()
                    write()
                    paint.clearShadowLayer()
                } else if (halo != null) {
                    fill(halo.color)
                    stroke(halo.width * 2)
                    paint.strokeJoin = Paint.Join.ROUND
                    write()
                    fill(shape.color)
                }
                write()
            }
            is Curved -> {
                path.rewind()
                path.addArc(-shape.r, -shape.r, shape.r, shape.r, shape.at - 90 - 60, 120f)
                paint.typeface = font(shape.font)
                paint.textSize = shape.size
                paint.textAlign = Paint.Align.CENTER
                canvas.drawTextOnPath(words(shape.value, time), path, 0f, 0f, paint)
            }
            is Sign -> cover(shape.resource)?.let {
                val half = shape.size / 2
                paint.isFilterBitmap = true
                paint.colorFilter = tints.getOrPut(shape.color) { PorterDuffColorFilter(shape.color.toColorInt(), PorterDuff.Mode.SRC_IN) }
                canvas.drawBitmap(it, null, RectF(shape.x - half, shape.y - half, shape.x + half, shape.y + half), paint)
                paint.colorFilter = null
            }
            is Picture -> {
                path.rewind()
                shape.hand.points.toList().chunked(2).forEachIndexed { index, (x, y) ->
                    if (index == 0) path.moveTo(x * shape.width, y * shape.length) else path.lineTo(x * shape.width, y * shape.length)
                }
                path.close()
                canvas.drawPath(path, paint)
            }
            is Cover -> cover(shape.resource)?.let {
                paint.color = 0xffffffff.toInt()
                paint.isFilterBitmap = true
                if (!Cover.isPhoto(shape.resource)) paint.colorFilter = tints.getOrPut(shape.color) { PorterDuffColorFilter(shape.color.toColorInt(), PorterDuff.Mode.SRC_IN) }
                val r = Scene.RADIUS * shape.scale
                canvas.drawBitmap(it, null, if (shape.scale == 1f) whole else RectF(-r, -r, r, r), paint)
                paint.colorFilter = null
            }
        }
    }

    private fun words(value: LabelValue, time: FaceTime): String = when (value) {
        is LabelValue.Fixed -> value.text
        LabelValue.Hours -> time.hourText
        LabelValue.Minutes -> time.minuteText
        LabelValue.Seconds -> time.second.toInt().toString().padStart(2, '0')
        LabelValue.Time, LabelValue.Clock -> "${time.hourText}:${time.minuteText}"
        LabelValue.Day -> "${time.day}"
        LabelValue.WeekdayAndDay -> "${time.weekday} ${time.day}"
        LabelValue.Temperature -> "21°"
        LabelValue.Weekday -> time.weekday
        LabelValue.DayAndMonth -> if (Locale.getDefault().country == "US") "${time.month} ${time.day}" else "${time.day} ${time.month}"
        LabelValue.Battery -> "64%"
        LabelValue.Steps -> "4512"
        LabelValue.WeatherName -> context.getString(R.string.weather_sample)
        is LabelValue.Digit -> (time.hourText + time.minuteText).substring(value.place, value.place + 1)
        is LabelValue.HourAhead -> (time.hour + value.hours).let { if (time.hours24) "${it % 24}" else "${(it + 11) % 12 + 1}" }
        is LabelValue.TemperatureAhead -> "${listOf(21, 22, 22, 21, 20, 18, 17, 16)[(value.hours - 1) % 8]}°"
    }

    /** Centred like on the watch, which centres the whole line and not the letters. */
    private fun text(canvas: Canvas, text: String, x: Float, y: Float, size: Float, font: Typeface?, side: Side = Side.CENTER) {
        paint.typeface = font
        paint.textSize = size
        paint.textAlign = when (side) {
            Side.START -> Paint.Align.LEFT
            Side.CENTER -> Paint.Align.CENTER
            Side.END -> Paint.Align.RIGHT
        }
        canvas.drawText(text, x, y - (paint.ascent() + paint.descent()) / 2, paint)
    }

    // ---- complications, with sample values ----

    private fun complication(canvas: Canvas, field: Field, source: FieldSource, fields: Fields, bubble: Boolean) = canvas.withSave {
        val r = fields.size / SceneBuilder.PIXELS / 2
        val distance = fields.edge / SceneBuilder.PIXELS - r
        when (field) {
            Field.LEFT -> translate(-distance, 0f)
            Field.RIGHT -> translate(distance, 0f)
            Field.TOP -> translate(0f, -distance)
            Field.BOTTOM -> translate(0f, distance)
        }
        scale(r / 44, r / 44)
        complication(this, source, fields.values, bubble)
    }

    /** One field around the origin. It is 88 wide, like in WatchFaceXml. */
    fun complication(canvas: Canvas, source: FieldSource, values: FieldValues, bubble: Boolean = true) = canvas.withSave {
        fill("#ff15191c")
        if (bubble) drawCircle(0f, 0f, 44f, paint)
        when (source) {
            FieldSource.BOTH_BATTERIES -> {
                halfRing(this, 99f, 1f, 0.64f)
                halfRing(this, 81f, -1f, 0.82f)
                icon(this, R.drawable.ic_watch, -13f, -13f, 16f)
                icon(this, R.drawable.ic_phone, 13f, -13f, 16f)
                sample(this, "64", -13f, 8f, 18f)
                sample(this, "82", 13f, 8f, 18f)
            }
            FieldSource.WATCH_BATTERY -> battery(this, R.drawable.ic_watch, 0.64f, "64")
            FieldSource.PHONE_BATTERY -> battery(this, R.drawable.ic_phone, 0.82f, "82")
            FieldSource.MOON -> moon(this, sampleTime(context).moon)
            FieldSource.PHOTO -> cover(Cover.photo(0))?.let {
                path.rewind()
                path.addCircle(0f, 0f, 44f, Path.Direction.CW)
                clipPath(path)
                fill("#ffffffff")
                paint.isFilterBitmap = true
                drawBitmap(it, null, RectF(-44f, -44f, 44f, 44f), paint)
            } ?: icon(this, R.drawable.ic_photo, 0f, 0f, 40f)
            FieldSource.COUNTER -> battery(this, R.drawable.ic_counter, 3f / values.goal.coerceAtLeast(3), "3")
            else -> {
                val text = source.sample(values)
                val size = if (text.length > 4) 21f else if (text.length > 2) 23f else 27f
                val symbol = source.icon
                if (symbol != null) icon(this, symbol, 0f, -17f, 20f)
                sample(this, text, 0f, if (symbol != null) 10f else 0f, if (symbol != null) minOf(size, 25f) else size)
            }
        }
    }

    private fun moon(canvas: Canvas, phase: Int) {
        val r = 28f
        fill("#ff3a4147")
        canvas.drawCircle(0f, 0f, r, paint)
        if (phase == 0) return
        fill("#fff2f1ea")
        if (phase == 4) return canvas.drawCircle(0f, 0f, r, paint)
        canvas.drawArc(-r, -r, r, r, if (phase < 4) -90f else 90f, 180f, true, paint)
        if (phase == 2 || phase == 6) return
        if (phase == 1 || phase == 7) fill("#ff3a4147")
        canvas.drawOval(-r * 0.6f, -r, r * 0.6f, r, paint)
    }

    private fun battery(canvas: Canvas, @DrawableRes icon: Int, level: Float, text: String) {
        fill("#40ffffff")
        canvas.drawCircle(0f, 0f, 37f, stroke(4f))
        fill("#ffffffff")
        canvas.drawArc(-37f, -37f, 37f, 37f, -90f, level * 360, false, stroke(4f, round = true))
        icon(canvas, icon, 0f, -17f, 20f)
        sample(canvas, text, 0f, 10f, 25f)
    }

    private fun halfRing(canvas: Canvas, start: Float, direction: Float, level: Float) {
        fill("#40ffffff")
        canvas.drawArc(-37f, -37f, 37f, 37f, start, direction * 162, false, stroke(4f, round = true))
        fill("#ffffffff")
        canvas.drawArc(-37f, -37f, 37f, 37f, start, direction * 162 * level, false, stroke(4f, round = true))
    }

    private fun sample(canvas: Canvas, text: String, x: Float, y: Float, size: Float) {
        fill("#ffffffff")
        text(canvas, text, x, y, size, Typeface.DEFAULT_BOLD)
    }

    private fun icon(canvas: Canvas, @DrawableRes id: Int, x: Float, y: Float, size: Float) = canvas.withSave {
        // Drawables take whole numbers only, so they are drawn larger and scaled down.
        translate(x - size / 2, y - size / 2)
        scale(size / 96, size / 96)
        context.getDrawable(id)?.apply { setBounds(0, 0, 96, 96) }?.draw(this)
    }

    /** Forgets the own font and the own photo, after another file was loaded. */
    fun ownFilesChanged() {
        fonts -= FaceFont.OWN
        covers.keys.removeAll { Cover.isPhoto(it) }
    }

    private fun cover(resource: String): Bitmap? = covers.getOrPut(resource) {
        val id = PICTURES[resource] ?: return@getOrPut (0 until Design.MAX_PHOTOS).firstOrNull { Cover.photo(it) == resource }?.let { OwnPhoto.picture(context, it) }
        BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false })
    }

    fun font(font: FaceFont): Typeface? = fonts.getOrPut(font) {
        (if (font == FaceFont.OWN) OwnFont.typeface(context) else null) ?: ResourcesCompat.getFont(
            context,
            when (font) {
                FaceFont.JOST -> R.font.wm_jost
                FaceFont.OUTFIT -> R.font.wm_outfit
                FaceFont.BODONI -> R.font.wm_bodoni
                FaceFont.OSWALD -> R.font.wm_oswald
                FaceFont.MONO -> R.font.wm_mono
                FaceFont.FREDOKA -> R.font.wm_fredoka
                FaceFont.SALON -> R.font.wm_salon
                FaceFont.GROTESK -> R.font.wm_grotesk
                FaceFont.HEADLINE -> R.font.wm_headline
                FaceFont.FUTURE -> R.font.wm_future
                FaceFont.DISCO -> R.font.wm_disco
                FaceFont.HANDWRITING -> R.font.wm_handwriting
                FaceFont.FINE -> R.font.wm_fine
                FaceFont.BOLD -> R.font.wm_bold
                FaceFont.ANGULAR -> R.font.wm_angular
                FaceFont.COCKPIT -> R.font.wm_cockpit
                FaceFont.PIXEL -> R.font.wm_pixel
                FaceFont.ROUND -> R.font.wm_round
                FaceFont.BOOK -> R.font.wm_book
                FaceFont.LINES -> R.font.wm_lines
                FaceFont.TALL -> R.font.wm_tall
                FaceFont.DOTS -> R.font.wm_dots
                FaceFont.SEGMENTS -> R.font.wm_segments
                FaceFont.OWN -> R.font.wm_own
            },
        )
    }

    private fun fill(color: String) {
        paint.style = Paint.Style.FILL
        paint.color = shadow ?: colors.getOrPut(color) { color.toColorInt() }
    }

    private fun stroke(width: Float, round: Boolean = false): Paint {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT
        return paint
    }
}

/** Every picture a [Scene] can ask for by its name. */
internal val PICTURES: Map<String, Int> = mapOf(
    "wm_gradient" to R.drawable.wm_gradient, "wm_edge" to R.drawable.wm_edge, "wm_brushed" to R.drawable.wm_brushed,
    "wm_wood" to R.drawable.wm_wood, "wm_hills_1" to R.drawable.wm_hills_1, "wm_hills_2" to R.drawable.wm_hills_2,
    "wm_hills_3" to R.drawable.wm_hills_3, "wm_mountains_1" to R.drawable.wm_mountains_1, "wm_mountains_2" to R.drawable.wm_mountains_2,
    "wm_mountains_3" to R.drawable.wm_mountains_3, "wm_sea_1" to R.drawable.wm_sea_1, "wm_sea_2" to R.drawable.wm_sea_2,
    "wm_sea_3" to R.drawable.wm_sea_3, "wm_city_1" to R.drawable.wm_city_1, "wm_city_2" to R.drawable.wm_city_2,
    "wm_city_3" to R.drawable.wm_city_3, "wm_matrix" to R.drawable.wm_matrix, "wm_terrain" to R.drawable.wm_terrain,
    "wm_blossom_1" to R.drawable.wm_blossom_1, "wm_blossom_2" to R.drawable.wm_blossom_2, "wm_sign_message" to R.drawable.wm_sign_message,
    "wm_sign_call" to R.drawable.wm_sign_call, "wm_sign_heart" to R.drawable.wm_sign_heart, "wm_sign_calendar" to R.drawable.wm_sign_calendar,
    "wm_sign_music" to R.drawable.wm_sign_music, "wm_sign_alarm" to R.drawable.wm_sign_alarm, "wm_sign_battery" to R.drawable.wm_sign_battery,
    "wm_sign_settings" to R.drawable.wm_sign_settings, "wm_sign_steps" to R.drawable.wm_sign_steps, "wm_sky_sun" to R.drawable.wm_sky_sun,
    "wm_sky_moon" to R.drawable.wm_sky_moon, "wm_sky_partly" to R.drawable.wm_sky_partly, "wm_sky_clouds" to R.drawable.wm_sky_clouds,
    "wm_sky_fog" to R.drawable.wm_sky_fog, "wm_sky_rain" to R.drawable.wm_sky_rain, "wm_sky_snow" to R.drawable.wm_sky_snow,
    "wm_sky_thunder" to R.drawable.wm_sky_thunder, "wm_sky_wind" to R.drawable.wm_sky_wind, "wm_fan_1" to R.drawable.wm_fan_1,
    "wm_fan_2" to R.drawable.wm_fan_2, "wm_swirl" to R.drawable.wm_swirl, "wm_bubbles_1" to R.drawable.wm_bubbles_1,
    "wm_bubbles_2" to R.drawable.wm_bubbles_2, "wm_spray" to R.drawable.wm_spray, "wm_waves" to R.drawable.wm_waves,
    "wm_stripes" to R.drawable.wm_stripes, "wm_hammered" to R.drawable.wm_hammered, "wm_stars" to R.drawable.wm_stars,
    "wm_flower_1" to R.drawable.wm_flower_1, "wm_flower_2" to R.drawable.wm_flower_2, "wm_smoke" to R.drawable.wm_smoke,
    "wm_glow" to R.drawable.wm_glow, "wm_rays_1" to R.drawable.wm_rays_1, "wm_rays_2" to R.drawable.wm_rays_2, "wm_gear" to R.drawable.wm_gear, "wm_triangle" to R.drawable.wm_triangle,
)
