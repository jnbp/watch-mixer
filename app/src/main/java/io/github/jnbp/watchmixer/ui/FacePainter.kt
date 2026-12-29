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
import io.github.jnbp.watchmixer.face.Disc
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.Field
import io.github.jnbp.watchmixer.face.FieldSource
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
import io.github.jnbp.watchmixer.face.Sky
import io.github.jnbp.watchmixer.face.Slice
import io.github.jnbp.watchmixer.face.Turn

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
) {
    fun angle(turn: Turn): Float = when (turn) {
        Turn.NONE -> 0f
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
            fields(this, fields)
            (if (ambient) scene.alwaysOn else scene.hands).forEach { layer(this, it, time) }
        }
    }

    fun picture(size: Int, scene: Scene, time: FaceTime, fields: Fields): Bitmap =
        createBitmap(size, size).also { draw(Canvas(it), size.toFloat(), scene, time, fields) }

    /** One layer around the origin, as large as the [Scene]. With [shadow] it is drawn in that colour alone. */
    fun layer(canvas: Canvas, layer: Layer, time: FaceTime, shadow: Int? = null) = canvas.withSave {
        if (!time.shows(layer.shown)) return@withSave
        this@FacePainter.shadow = shadow
        translate(0f, layer.y)
        rotate(time.angle(layer.turn))
        layer.shapes.forEach { shape(this, it, time) }
        this@FacePainter.shadow = null
    }

    fun fields(canvas: Canvas, fields: Fields) = fields.sources.forEach { (field, source) -> complication(canvas, field, source, fields) }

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
                canvas.drawArc(-shape.r, -shape.r, shape.r, shape.r, start - 90, length, false, stroke(shape.width, round = true))
            }
            is Label -> text(canvas, words(shape.value, time), shape.x, shape.y, shape.size, font(shape.font))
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
                if (shape.resource != Cover.PHOTO) paint.colorFilter = tints.getOrPut(shape.color) { PorterDuffColorFilter(shape.color.toColorInt(), PorterDuff.Mode.SRC_IN) }
                canvas.drawBitmap(it, null, whole, paint)
                paint.colorFilter = null
            }
        }
    }

    private fun words(value: LabelValue, time: FaceTime): String = when (value) {
        is LabelValue.Fixed -> value.text
        LabelValue.Hours -> time.hourText
        LabelValue.Minutes -> time.minuteText
        LabelValue.Seconds -> time.second.toInt().toString().padStart(2, '0')
        LabelValue.Time -> "${time.hourText}:${time.minuteText}"
        LabelValue.Day -> "${time.day}"
        LabelValue.WeekdayAndDay -> "${time.weekday} ${time.day}"
        LabelValue.Temperature -> "21°"
    }

    /** Centred like on the watch, which centres the whole line and not the letters. */
    private fun text(canvas: Canvas, text: String, x: Float, y: Float, size: Float, font: Typeface?) {
        paint.typeface = font
        paint.textSize = size
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(text, x, y - (paint.ascent() + paint.descent()) / 2, paint)
    }

    // ---- complications, with sample values ----

    private fun complication(canvas: Canvas, field: Field, source: FieldSource, fields: Fields) = canvas.withSave {
        val r = fields.size / SceneBuilder.PIXELS / 2
        val distance = fields.edge / SceneBuilder.PIXELS - r
        when (field) {
            Field.LEFT -> translate(-distance, 0f)
            Field.RIGHT -> translate(distance, 0f)
            Field.TOP -> translate(0f, -distance)
            Field.BOTTOM -> translate(0f, distance)
        }
        // From here on the field is 88 wide, like in WatchFaceXml.
        scale(r / 44, r / 44)
        fill("#ff15191c")
        drawCircle(0f, 0f, 44f, paint)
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
            FieldSource.PHOTO -> cover(Cover.PHOTO)?.let {
                path.rewind()
                path.addCircle(0f, 0f, 44f, Path.Direction.CW)
                clipPath(path)
                fill("#ffffffff")
                paint.isFilterBitmap = true
                drawBitmap(it, null, RectF(-44f, -44f, 44f, 44f), paint)
            } ?: icon(this, R.drawable.ic_photo, 0f, 0f, 40f)
            FieldSource.COUNTER -> battery(this, R.drawable.ic_counter, 3f / fields.values.goal.coerceAtLeast(3), "3")
            else -> {
                val text = source.sample(fields.values)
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
        covers -= Cover.PHOTO
    }

    private fun cover(resource: String): Bitmap? = covers.getOrPut(resource) {
        val id = when (resource) {
            "wm_gradient" -> R.drawable.wm_gradient
            "wm_edge" -> R.drawable.wm_edge
            "wm_brushed" -> R.drawable.wm_brushed
            "wm_wood" -> R.drawable.wm_wood
            "wm_hills_1" -> R.drawable.wm_hills_1
            "wm_hills_2" -> R.drawable.wm_hills_2
            "wm_hills_3" -> R.drawable.wm_hills_3
            "wm_mountains_1" -> R.drawable.wm_mountains_1
            "wm_mountains_2" -> R.drawable.wm_mountains_2
            "wm_mountains_3" -> R.drawable.wm_mountains_3
            "wm_sea_1" -> R.drawable.wm_sea_1
            "wm_sea_2" -> R.drawable.wm_sea_2
            "wm_sea_3" -> R.drawable.wm_sea_3
            "wm_city_1" -> R.drawable.wm_city_1
            "wm_city_2" -> R.drawable.wm_city_2
            "wm_city_3" -> R.drawable.wm_city_3
            else -> return@getOrPut OwnPhoto.picture(context)
        }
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
