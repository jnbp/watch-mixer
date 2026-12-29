package io.github.jnbp.watchmixer.face

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Turns a [Design] into shapes. All measures are for a dial of radius 94. */
class SceneBuilder(private val design: Design, private val palette: Palette, private val fields: Fields = Fields(), private val nightAccent: String = palette.accent) {
    private val ink = palette.ink
    private val accent = opaque(palette.accent)
    private val analog = design.display == Display.ANALOG || design.display == Display.BOTH

    /** Numerals leave less room in the middle. */
    private val crowded = analog && design.numerals != Numerals.NONE

    /** The field at the bottom and the stacked minutes need the place of the small seconds. */
    private val seconds = when {
        design.seconds != Seconds.SMALL_DIAL -> design.seconds
        design.display == Display.STACKED -> Seconds.RING
        Field.BOTTOM in fields -> if (analog) Seconds.HAND else Seconds.RING
        else -> Seconds.SMALL_DIAL
    }

    // Above and below the centre there is room for one thing each: a field, the small seconds, the
    // small digital time or the date. What finds no place is left out.
    private val lowerFree = Field.BOTTOM !in fields && seconds != Seconds.SMALL_DIAL
    private val upperFree = Field.TOP !in fields
    private val smallTimeY: Float? = if (design.display != Display.BOTH) null else if (upperFree) -34f else if (lowerFree) 34f else null
    private val dateY: Float? = when {
        lowerFree && smallTimeY != 34f -> if (crowded) 38f else 46f
        upperFree && smallTimeY != -34f -> -36f
        else -> null
    }
    private val dateRight = design.date == DateStyle.WINDOW_RIGHT && analog && Field.RIGHT !in fields
    private val dateMiddle = design.date != DateStyle.NONE && design.display != Display.STACKED && (design.date != DateStyle.WINDOW_RIGHT || !analog) && dateY != null

    /** From the centre to the fields left and right, with a small distance. */
    private val sideRoom = (fields.edge - fields.size) / PIXELS - 3f

    private val smooth = if (design.glide) Turn.SECOND_SMOOTH else Turn.SECOND

    fun build() = Scene(opaque(palette.dial), dial(), hands(), alwaysOn(), ground = if (design.surface == Surface.PLAIN) 1 else 2)

    // ---- dial ----

    private fun dial(): List<Layer> = buildList {
        // Wider than the screen, so a shifted dial never shows an edge.
        add(still(Disc(0f, 0f, 100f, opaque(palette.dial))))
        add(surface())
        add(Layer(Turn.NONE, marks(design.markers, ink)))
        if (analog) add(Layer(Turn.NONE, numerals(design.numerals, opaque(ink))))
        add(Layer(Turn.NONE, date()))
        if (seconds == Seconds.SMALL_DIAL) {
            add(still(Disc(0f, SMALL_Y, 18f, opaque(palette.dial)), Ring(0f, SMALL_Y, 18f, 1f, opaque(ink))))
            add(Layer(Turn.NONE, ticks(12, 16f, 4f, 0.06f, opaque(ink), trim = false), y = SMALL_Y))
        }
        add(Layer(Turn.NONE, digits()))
    }.filter { it.shapes.isNotEmpty() }

    private fun surface(): Layer {
        val soft = tint(ink, 0x1f)
        return when (design.surface) {
            Surface.PLAIN -> still()
            Surface.SPLIT -> Layer(Turn.HOUR, listOf(Slice(100f, 180f, 360f, soft)))
            Surface.RAYS -> Layer(Turn.NONE, List(24) { Slice(100f, it * 15f, it * 15f + 7.5f, tint(ink, 0x12)) })
            Surface.INNER -> still(Disc(0f, 0f, 54f, soft))
            Surface.HOLES -> Layer(
                Turn.NONE,
                listOf(14f to 8, 26f to 15, 38f to 22, 50f to 29, 62f to 36).flatMap { (r, count) -> dots(count, r, 4.4f, tint(ink, 0x38)) },
            )
            Surface.GROOVES -> Layer(Turn.NONE, List(10) { Ring(0f, 0f, 8f + it * 7, 1.6f, soft) })
            Surface.SWEEP -> still(Slice(100f, 0f, 0f, soft, endTurn = Turn.MINUTE))
        }
    }

    private fun marks(markers: Markers, color: String): List<Shape> {
        val full = opaque(color)
        val soft = tint(color, 0x99)
        return when (markers) {
            Markers.FINE -> ticks(60, 88f, 5f, 0.08f, soft) + ticks(12, 86f, 9f, 0.04f, full)
            Markers.TRACK -> listOf(Ring(0f, 0f, 91f, 0.8f, soft), Ring(0f, 0f, 83f, 0.8f, soft)) +
                ticks(60, 87f, 8f, 0.08f, soft) + ticks(12, 87f, 8f, 0.05f, full)
            Markers.LONG -> ticks(60, 89f, 4f, 0.08f, soft) + ticks(12, 76f, 29f, 0.022f, full)
            Markers.BLOCK -> ticks(12, 81f, 17f, 0.12f, full)
            Markers.DOTS -> dots(60, 86f, 3f, soft) + dots(12, 86f, 7.5f, full)
            Markers.QUARTERS -> ticks(4, 79f, 24f, 0.022f, full) + dots(12, 86f, 4f, full).filterIndexed { index, _ -> index % 3 != 0 }
            Markers.NONE -> emptyList()
        }
    }

    /** Strokes of [length] around the radius [r], each filling [part] of its step. */
    private fun ticks(count: Int, r: Float, length: Float, part: Float, color: String, trim: Boolean = true): List<Shape> = List(count) { index ->
        val angle = index * 360f / count
        val hour = if (trim && index * 12 % count == 0) index * 12 / count else -1
        // A field or a numeral cuts the stroke in front of it short.
        val limit = if (isField(hour)) (fields.edge + fields.gap) / PIXELS else if (hasNumeral(hour)) numeralEdge else 0f
        val inner = max(r - length / 2, limit)
        val (x1, y1) = point(r + length / 2, angle)
        val (x2, y2) = point(inner, angle)
        Line(x1, y1, x2, y2, part * 2 * PI.toFloat() * r / count, color)
    }

    private fun dots(count: Int, r: Float, size: Float, color: String): List<Shape> = List(count) { index ->
        val (x, y) = point(r, index * 360f / count)
        Disc(x, y, size / 2, color)
    }

    private fun numerals(numerals: Numerals, color: String): List<Shape> = (0 until 12).flatMap { hour ->
        if (!hasNumeral(hour)) return@flatMap emptyList()
        val twelve = if (hour == 0) 12 else hour
        fun at(text: String, r: Float, size: Float): Shape {
            val (x, y) = point(r, hour * 30f)
            return Label(LabelValue.Fixed(text), x, y, size, color, design.font)
        }
        when (numerals) {
            Numerals.ARABIC -> listOf(at("$twelve", 66f, 16f))
            Numerals.ARABIC_QUARTERS -> listOf(at("$twelve", 61f, 26f))
            Numerals.ROMAN -> listOf(at(ROMAN[hour], 66f, 13.5f))
            Numerals.ROMAN_QUARTERS -> listOf(at(ROMAN[hour], 61f, 22f))
            Numerals.MINUTES -> listOf(at(if (hour == 0) "60" else "${hour * 5}".padStart(2, '0'), 73f, 12f))
            Numerals.HOURS_24 -> buildList {
                add(at("$twelve", 70f, 13f))
                if (!innerTaken(hour)) add(at(if (hour == 0) "24" else "${hour + 12}", 50f, 8f))
            }
            Numerals.NONE -> emptyList()
        }
    }

    private fun isField(hour: Int) = fields.sources.keys.any { it.hour == hour }

    private fun hasNumeral(hour: Int): Boolean = analog && hour >= 0 && !isField(hour) && !(hour == 6 && seconds == Seconds.SMALL_DIAL) && when (design.numerals) {
        Numerals.NONE -> false
        // They are large, so the date takes the place of one of them.
        Numerals.ARABIC_QUARTERS, Numerals.ROMAN_QUARTERS ->
            hour % 3 == 0 && !(hour == 3 && dateRight) && !(dateMiddle && design.date == DateStyle.LARGE && hour == (if (dateY!! > 0) 6 else 0))
        else -> true
    }

    private val quarters = design.numerals == Numerals.ARABIC_QUARTERS || design.numerals == Numerals.ROMAN_QUARTERS

    /** The inner ring of the 24 hours leaves out what lies under the date or the small time. */
    private fun innerTaken(hour: Int): Boolean {
        val places = listOfNotNull(dateY.takeIf { dateMiddle }, smallTimeY)
        return (hour == 3 && dateRight) || (hour in listOf(11, 0, 1) && places.any { it < 0 }) || (hour in listOf(5, 6, 7) && places.any { it > 0 })
    }

    /** How far out the numerals reach, with some air. */
    private val numeralEdge: Float get() = when (design.numerals) {
        Numerals.MINUTES -> 81f
        Numerals.HOURS_24 -> 79f
        else -> 77f
    }

    // ---- date and digital time ----

    private fun date(): List<Shape> {
        val font = design.font
        fun window(x: Float, y: Float) = listOf(
            Box(x, y, 20f, 16f, 2.5f, opaque(ink)),
            Label(LabelValue.Day, x, y, 12.5f, opaque(palette.dial), font),
        )
        if (dateRight) return window(if (crowded && !quarters) 42f else 58f, 0f)
        if (!dateMiddle) return emptyList()
        val y = dateY ?: return emptyList()
        return when (design.date) {
            DateStyle.TEXT -> listOf(Label(LabelValue.WeekdayAndDay, 0f, y, 11.5f, opaque(ink), font))
            DateStyle.LARGE -> listOf(Label(LabelValue.Day, 0f, y, 28f, opaque(ink), font))
            else -> window(0f, y)
        }
    }

    private fun digits(): List<Shape> {
        val sides = Field.LEFT in fields || Field.RIGHT in fields
        val ends = Field.TOP in fields || Field.BOTTOM in fields
        val color = opaque(ink)
        return when (design.display) {
            Display.ANALOG -> emptyList()
            Display.DIGITAL -> listOf(Label(LabelValue.Time, 0f, 0f, if (sides) minOf(20f, sideRoom * 0.75f) else 50f, color, design.font))
            Display.STACKED -> {
                val size = minOf(if (ends) 34f else if (sides) 50f else 70f, if (sides) sideRoom * 1.45f else 70f)
                listOf(
                    Label(LabelValue.Hours, 0f, -size * STACK, size, color, design.font),
                    Label(LabelValue.Minutes, 0f, size * STACK, size, accent, design.font),
                )
            }
            Display.BOTH -> listOfNotNull(smallTimeY?.let { Label(LabelValue.Time, 0f, it, 17f, accent, design.font) })
        }
    }

    // ---- hands ----

    private fun hands(): List<Layer> = buildList {
        if (analog) addAll(pair(design.hands, opaque(ink), outline = null))
        when (seconds) {
            Seconds.HAND -> if (analog) {
                add(Layer(smooth, listOf(Bar(1.6f, -22f, 82f, 0.8f, accent))))
                add(still(Disc(0f, 0f, 4.6f, accent)))
            }
            Seconds.LOOP -> if (analog) {
                add(Layer(smooth, listOf(Bar(1.4f, -20f, 56f, 0.7f, accent), Ring(0f, -62f, 6f, 2f, accent), Bar(1.4f, 68f, 84f, 0.7f, accent))))
                add(still(Disc(0f, 0f, 4.6f, accent)))
            }
            Seconds.RING -> add(still(RimArc(91.5f, 3f, accent, smooth)))
            Seconds.DOT -> add(Layer(smooth, listOf(Disc(0f, -89f, 4f, accent))))
            Seconds.SMALL_DIAL -> add(Layer(smooth, listOf(Bar(1.8f, -4f, 14f, 0.9f, accent)), y = SMALL_Y))
            Seconds.NONE -> Unit
        }
        if (analog && seconds != Seconds.HAND && seconds != Seconds.LOOP) add(still(Disc(0f, 0f, 3.6f, opaque(ink))))
    }

    /** Hour and minute hand, filled or, for the always-on screen, as an [outline]. */
    private fun pair(hands: Hands, color: String, outline: Float?): List<Layer> {
        fun bars(hour: Bar, minute: Bar) = listOf(Layer(Turn.HOUR, listOf(hour)), Layer(Turn.MINUTE, listOf(minute)))
        fun picture(hour: PictureHand, minute: PictureHand) =
            if (outline != null) thin(color) else listOf(Layer(Turn.HOUR, listOf(Picture(hour, color))), Layer(Turn.MINUTE, listOf(Picture(minute, color))))
        return when (hands) {
            Hands.STRAIGHT -> bars(Bar(6.4f, -10f, 44f, 1f, color, outline), Bar(4.4f, -12f, 74f, 1f, color, outline))
            Hands.BATON -> bars(Bar(7.6f, -6f, 44f, 3.8f, color, outline), Bar(5.6f, -6f, 74f, 2.8f, color, outline))
            Hands.FLOATING -> bars(Bar(7f, 20f, 50f, 1.5f, color, outline), Bar(5f, 20f, 78f, 1.5f, color, outline))
            Hands.OUTLINE -> bars(Bar(9f, 8f, 46f, 4.5f, color, outline ?: 2.6f), Bar(7f, 8f, 76f, 3.5f, color, outline ?: 2.4f))
            Hands.NEEDLE -> picture(PictureHand.NEEDLE_HOUR, PictureHand.NEEDLE_MINUTE)
            Hands.KITE -> picture(PictureHand.KITE_HOUR, PictureHand.KITE_MINUTE)
            Hands.CIRCLE -> if (outline != null) {
                thin(color)
            } else {
                listOf(
                    Layer(Turn.HOUR, listOf(Bar(3.4f, -10f, 29f, 1.7f, color), Ring(0f, -36f, 7f, 3f, color), Bar(3.4f, 43f, 52f, 1.7f, color))),
                    Layer(Turn.MINUTE, listOf(Bar(2.8f, -10f, 50f, 1.4f, color), Ring(0f, -56f, 6f, 2.6f, color), Bar(2.8f, 62f, 79f, 1.4f, color))),
                )
            }
        }
    }

    private fun thin(color: String) = listOf(
        Layer(Turn.HOUR, listOf(Bar(3f, 0f, 46f, 1.5f, color))),
        Layer(Turn.MINUTE, listOf(Bar(2.2f, 0f, 76f, 1.1f, color))),
    )

    // ---- always-on ----

    /** Black with few thin lines: well below the 15 percent of lit pixels that Google Play allows. */
    private fun alwaysOn(): List<Layer> = buildList {
        val grey = "#ff8b918f"
        val white = "#ffe4e7e6"
        if (design.display == Display.STACKED) {
            val size = if (fields.sources.isEmpty()) 64f else minOf(34f, sideRoom * 1.45f)
            add(still(Label(LabelValue.Hours, 0f, -size * STACK, size, white, FaceFont.OUTFIT), Label(LabelValue.Minutes, 0f, size * STACK, size, grey, FaceFont.OUTFIT)))
        } else if (!analog || design.alwaysOn == AlwaysOn.DIGITAL) {
            val sides = Field.LEFT in fields || Field.RIGHT in fields
            add(still(Label(LabelValue.Time, 0f, 0f, if (sides) minOf(20f, sideRoom * 0.75f) else 46f, white, FaceFont.OUTFIT)))
        } else {
            val color = if (design.alwaysOn == AlwaysOn.COLOR) opaque(nightAccent) else white
            when (design.alwaysOn) {
                AlwaysOn.NUMERALS -> add(Layer(Turn.NONE, numerals(design.numerals, "#ffa9afad")))
                AlwaysOn.COLOR -> add(Layer(Turn.NONE, dots(12, 86f, 5f, color)))
                AlwaysOn.HANDS, AlwaysOn.DIGITAL -> Unit
                AlwaysOn.MARKERS, AlwaysOn.OUTLINE -> add(Layer(Turn.NONE, ticks(12, 86f, 8f, 0.03f, grey)))
            }
            addAll(if (design.alwaysOn == AlwaysOn.OUTLINE || design.alwaysOn == AlwaysOn.COLOR) pair(design.hands, color, outline = 1.6f) else thin(color))
        }
    }.filter { it.shapes.isNotEmpty() }

    private fun still(vararg shapes: Shape) = Layer(Turn.NONE, shapes.toList())

    private fun point(r: Float, degrees: Float): Pair<Float, Float> {
        val angle = degrees * PI / 180
        return (r * sin(angle)).toFloat() to (-r * cos(angle)).toFloat()
    }

    private fun opaque(color: String) = tint(color, 0xff)
    private fun tint(color: String, alpha: Int) = "#%02x".format(alpha) + color.removePrefix("#")

    companion object {
        /** Pixels per unit on a dial 450 wide. */
        const val PIXELS = 225f / Scene.RADIUS
        private const val SMALL_Y = 46f

        /** Half the distance between stacked hours and minutes, for a size of 1. */
        private const val STACK = 0.44f
        private val ROMAN = listOf("XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI")
    }
}
