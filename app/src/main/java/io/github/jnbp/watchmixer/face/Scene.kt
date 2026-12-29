package io.github.jnbp.watchmixer.face

/**
 * A drawn watch face, as shapes that both the phone and the watch face format can draw. The centre
 * is 0,0, y points down, and the edge of the screen is [RADIUS] away.
 */
class Scene(
    val background: String,
    val dial: List<Layer>,
    val hands: List<Layer>,
    val alwaysOn: List<Layer>,
    /** So many of the [dial] layers are its surface, below marks and numerals. */
    val ground: Int,
) {
    companion object {
        const val RADIUS = 94f
    }
}

/** An angle that follows the time. */
enum class Turn { NONE, HOUR, MINUTE, SECOND, SECOND_SMOOTH }

/** Shapes that turn together. With [y] the whole layer sits lower, for the small seconds. */
class Layer(val turn: Turn, val shapes: List<Shape>, val y: Float = 0f)

/** Colours are "#aarrggbb". */
sealed interface Shape {
    val color: String
}

data class Disc(val x: Float, val y: Float, val r: Float, override val color: String) : Shape

data class Ring(val x: Float, val y: Float, val r: Float, val width: Float, override val color: String) : Shape

data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val width: Float, override val color: String) : Shape

/** An upright bar from [from] to [to] above the centre, filled or as an outline. */
data class Bar(val width: Float, val from: Float, val to: Float, val round: Float, override val color: String, val outline: Float? = null) : Shape

/** A filled box around [x], [y]. */
data class Box(val x: Float, val y: Float, val width: Float, val height: Float, val round: Float, override val color: String) : Shape

/** A slice of a disc. [end] follows [endTurn] if that is set. Angles start at twelve. */
data class Slice(val r: Float, val start: Float, val end: Float, override val color: String, val endTurn: Turn = Turn.NONE) : Shape

/** A line along the rim from twelve to the angle of [end]. */
data class RimArc(val r: Float, val width: Float, override val color: String, val end: Turn) : Shape

/** Centred on [x], [y]. */
data class Label(val value: LabelValue, val x: Float, val y: Float, val size: Float, override val color: String, val font: FaceFont) : Shape

/** A hand that is no plain bar. The package holds it as a white picture, see tools/hand_pictures.py. */
data class Picture(val hand: PictureHand, override val color: String) : Shape

/** Corner points as x, y pairs. The pictures show the box from -6 to 6 and from -84 to 16. */
enum class PictureHand(val resource: String, vararg val points: Float) {
    NEEDLE_HOUR("hand_needle_hour", -4f, 8f, 0f, -46f, 4f, 8f),
    NEEDLE_MINUTE("hand_needle_minute", -3.4f, 10f, 0f, -78f, 3.4f, 10f),
    KITE_HOUR("hand_kite_hour", -5f, 0f, 0f, -50f, 5f, 0f, 0f, 12f),
    KITE_MINUTE("hand_kite_minute", -4f, 0f, 0f, -80f, 4f, 0f, 0f, 14f),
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
    data object Time : LabelValue
    data object Day : LabelValue
    data object WeekdayAndDay : LabelValue
}
