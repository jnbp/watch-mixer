package io.github.jnbp.watchmixer.face

/**
 * A drawn watch face, as shapes that both the phone and the watch face format can draw. The centre
 * is 0,0, y points down, and the edge of the screen is [RADIUS] away.
 */
data class Scene(
    val background: String,
    val dial: List<Layer>,
    val hands: List<Layer>,
    val alwaysOn: List<Layer>,
    /** So many of the [dial] layers are its surface, below marks and numerals. */
    val ground: Int,
    /** The fields of the watch as this look shows them. */
    val fields: Fields = Fields(),
) {
    companion object {
        const val RADIUS = 94f
    }
}

/** An angle that follows the time or another value of the watch. [DAY] turns once in 24 hours, [DATE] once in 31 days, [HOUR_STEP] only at the full hour, and [FULL] is a whole turn. */
enum class Turn { NONE, HOUR_STEP, DATE, HOUR, HOUR_SMOOTH, MINUTE, MINUTE_SMOOTH, SECOND, SECOND_SMOOTH, DAY, BATTERY, STEPS, FULL }

/** What the weather looks like, with the condition codes of the watch face format. */
enum class Sky(vararg val codes: Int, val day: Boolean? = null) {
    SUN(1, 8, day = true), MOON(1, 8, day = false), PARTLY(14), CLOUDS(2), FOG(3, 13), RAIN(4, 6, 12), SNOW(5, 7, 10, 11), THUNDER(9), WIND(15),
}

/** When a layer is there. */
sealed interface Shown {
    /** 1 is Sunday, like in the watch face format and in Calendar. */
    data class Weekday(val day: Int) : Shown

    /** From 0, the new moon, over 4, the full moon, to 7. */
    data class Moon(val phase: Int) : Shown
    data class Weather(val sky: Sky) : Shown
    data object WeatherKnown : Shown

    /** The forecast for so many hours from now. */
    data class Forecast(val hours: Int, val sky: Sky) : Shown
    data class ForecastKnown(val hours: Int) : Shown

    /** The photo number [index] of [count], one after the other from hour to hour. */
    data class Photo(val index: Int, val count: Int) : Shown

    /** The digit number [place] of hours, minutes and seconds, from 0 to 5, holds this [value], which is a power of two. */
    data class Bit(val place: Int, val value: Int) : Shown
}

/** Shapes that turn together around [x], [y], which is the centre of the dial for all but the small hands. With [back] they turn against the clock. */
data class Layer(val turn: Turn, val shapes: List<Shape>, val y: Float = 0f, val shown: Shown? = null, val x: Float = 0f, val back: Boolean = false)

/** Colours are "#aarrggbb". */
sealed interface Shape {
    val color: String
}

data class Disc(val x: Float, val y: Float, val r: Float, override val color: String) : Shape

/** A filled ellipse around [x], [y]. */
data class Oval(val x: Float, val y: Float, val width: Float, val height: Float, override val color: String) : Shape

data class Ring(val x: Float, val y: Float, val r: Float, val width: Float, override val color: String) : Shape

data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val width: Float, override val color: String) : Shape

/** An upright bar from [from] to [to] above the centre, filled or as an outline. */
data class Bar(val width: Float, val from: Float, val to: Float, val round: Float, override val color: String, val outline: Float? = null) : Shape

/** A filled box around [x], [y]. */
data class Box(val x: Float, val y: Float, val width: Float, val height: Float, val round: Float, override val color: String) : Shape

/** A slice of a disc around [x], [y]. [end] follows [endTurn] if that is set. Angles start at twelve. */
data class Slice(val r: Float, val start: Float, val end: Float, override val color: String, val endTurn: Turn = Turn.NONE, val x: Float = 0f, val y: Float = 0f) : Shape

/**
 * A line along the rim, or around [x], [y], that starts at [start] and grows with [end] until it fills [sweep] degrees.
 * [backwards] it grows from its far end, against the clock.
 */
data class RimArc(
    val r: Float, val width: Float, override val color: String, val end: Turn, val start: Float = 0f, val sweep: Float = 360f, val backwards: Boolean = false,
    val x: Float = 0f, val y: Float = 0f, val round: Boolean = true,
) : Shape

enum class Side { START, CENTER, END }

/** Its middle, or the [side] it starts from, is at [x], [y]. */
data class Label(
    val value: LabelValue, val x: Float, val y: Float, val size: Float, override val color: String, val font: FaceFont, val side: Side = Side.CENTER, val halo: Halo? = null,
) : Shape

/** Light or, if it is not [soft], a line around the letters, so wide on each side. */
data class Halo(val color: String, val width: Float, val soft: Boolean)

/** A text along a circle with its middle at the angle [at]. Its letters stand on the circle and point away from the centre. */
data class Curved(val value: LabelValue, val r: Float, val at: Float, val size: Float, override val color: String, val font: FaceFont) : Shape

/** A small sign around [x], [y]. With an [app], a tap within [reach] opens it. */
data class Sign(val resource: String, val x: Float, val y: Float, val size: Float, override val color: String, val app: App? = null, val reach: Float = size) : Shape

/** The apps that a watch face can open on any watch, by the name the format has for them. */
enum class App(val sign: String) {
    MESSAGE("wm_sign_message"), PHONE("wm_sign_call"), HEALTH_HEART_RATE("wm_sign_heart"), CALENDAR("wm_sign_calendar"),
    MUSIC_PLAYER("wm_sign_music"), ALARM("wm_sign_alarm"), BATTERY_STATUS("wm_sign_battery"), SETTINGS("wm_sign_settings"),
}

/** A hand that is no plain bar. The package holds it as a white picture, see tools/hand_pictures.py. */
data class Picture(val hand: PictureHand, override val color: String, val length: Float = 1f, val width: Float = 1f) : Shape

/** A picture over the whole dial: a surface in one [color], or the photo as it is. With a [scale] above 1 it reaches beyond the dial. */
data class Cover(val resource: String, override val color: String, val scale: Float = 1f) : Shape {
    companion object {
        private const val PHOTO = "wm_photo"

        /** The name of the own photo number [index], from 0. */
        fun photo(index: Int) = if (index == 0) PHOTO else "${PHOTO}_${index + 1}"
        fun isPhoto(resource: String) = resource.startsWith(PHOTO)
    }
}

/** Corner points as x, y pairs. The pictures show the box from -6 to 6 and from -84 to 16. */
enum class PictureHand(val resource: String, vararg val points: Float) {
    NEEDLE_HOUR("hand_needle_hour", -4f, 8f, 0f, -46f, 4f, 8f),
    NEEDLE_MINUTE("hand_needle_minute", -3.4f, 10f, 0f, -78f, 3.4f, 10f),
    KITE_HOUR("hand_kite_hour", -5f, 0f, 0f, -50f, 5f, 0f, 0f, 12f),
    KITE_MINUTE("hand_kite_minute", -4f, 0f, 0f, -80f, 4f, 0f, 0f, 14f),
    SWORD_HOUR("hand_sword_hour", -1.6f, 10f, -1.6f, 0f, -5.4f, -34f, 0f, -48f, 5.4f, -34f, 1.6f, 0f, 1.6f, 10f),
    SWORD_MINUTE("hand_sword_minute", -1.4f, 12f, -1.4f, 0f, -4f, -62f, 0f, -78f, 4f, -62f, 1.4f, 0f, 1.4f, 12f),
    ARROW_HOUR("hand_arrow_hour", -1.7f, 10f, -1.7f, -35f, -5.8f, -35f, 0f, -49f, 5.8f, -35f, 1.7f, -35f, 1.7f, 10f),
    ARROW_MINUTE("hand_arrow_minute", -1.3f, 12f, -1.3f, -65f, -4.6f, -65f, 0f, -78f, 4.6f, -65f, 1.3f, -65f, 1.3f, 12f),
    LEAF_HOUR("hand_leaf_hour", -1f, 9f, -0.9f, -8f, -2.8f, -16f, -4f, -25f, -4f, -31f, -2.9f, -39f, -1.2f, -45f, 0f, -50f, 1.2f, -45f, 2.9f, -39f, 4f, -31f, 4f, -25f, 2.8f, -16f, 0.9f, -8f, 1f, 9f),
    LEAF_MINUTE("hand_leaf_minute", -0.9f, 12f, -0.8f, -10f, -2.3f, -24f, -3.1f, -38f, -3.1f, -46f, -2.3f, -58f, -1f, -70f, 0f, -78f, 1f, -70f, 2.3f, -58f, 3.1f, -46f, 3.1f, -38f, 2.3f, -24f, 0.8f, -10f, 0.9f, 12f),
    SYRINGE_HOUR("hand_syringe_hour", -1.3f, 9f, -1.3f, -10f, -4.4f, -13f, -4.4f, -35f, -0.8f, -40f, -0.6f, -50f, 0.6f, -50f, 0.8f, -40f, 4.4f, -35f, 4.4f, -13f, 1.3f, -10f, 1.3f, 9f),
    SYRINGE_MINUTE("hand_syringe_minute", -1.1f, 12f, -1.1f, -14f, -3.3f, -18f, -3.3f, -61f, -0.7f, -66f, -0.5f, -79f, 0.5f, -79f, 0.7f, -66f, 3.3f, -61f, 3.3f, -18f, 1.1f, -14f, 1.1f, 12f),
    ;

    companion object {
        const val LEFT = -6f
        const val TOP = -84f
        const val WIDTH = 12f
        const val HEIGHT = 100f
    }
}

sealed interface LabelValue {
    data class Fixed(val text: String) : LabelValue
    data object Hours : LabelValue
    data object Minutes : LabelValue
    data object Seconds : LabelValue
    data object Time : LabelValue

    /** The time once more, as one of the small values. */
    data object Clock : LabelValue
    data object Day : LabelValue
    data object WeekdayAndDay : LabelValue
    data object Temperature : LabelValue
    data object Weekday : LabelValue
    data object DayAndMonth : LabelValue
    data object Battery : LabelValue
    data object Steps : LabelValue
    data object WeatherName : LabelValue

    /** One of the four digits of the time, from 0. */
    data class Digit(val place: Int) : LabelValue

    /** The clock and the temperature so many hours from now. */
    data class HourAhead(val hours: Int) : LabelValue
    data class TemperatureAhead(val hours: Int) : LabelValue
}
