package io.github.jnbp.watchmixer.face

import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** Turns a [Design] into shapes. All measures are for a dial of radius 94. */
class SceneBuilder(private val design: Design, private val palette: Palette, private val fields: Fields = Fields(), private val nightAccent: String = palette.accent) {
    private val ink = palette.ink
    private val accent = opaque(palette.accent)
    private val handColor = opaque(palette.hands ?: palette.ink)
    private val analog = design.display == Display.ANALOG || design.display == Display.BOTH

    /** Numerals leave less room in the middle. */
    private val crowded = analog && design.numerals != Numerals.NONE

    /** The field at the bottom and the stacked minutes need the place of the small seconds. */
    private val seconds = when {
        // Digits stand below the centre of a dial with hands, where the small dial would be.
        design.seconds == Seconds.DIGITS && analog -> if (Field.BOTTOM in fields || design.display == Display.BOTH) Seconds.HAND else Seconds.DIGITS
        design.seconds != Seconds.SMALL_DIAL -> design.seconds
        design.display == Display.STACKED -> Seconds.RING
        Field.BOTTOM in fields -> if (analog) Seconds.HAND else Seconds.RING
        else -> Seconds.SMALL_DIAL
    }

    // Above and below the centre there is room for one thing each: a field, the small seconds, the
    // small digital time or the date. What finds no place is left out.
    private val lowerFree = Field.BOTTOM !in fields && seconds != Seconds.SMALL_DIAL && !(analog && seconds == Seconds.DIGITS)
    private val upperFree = Field.TOP !in fields
    private val smallTimeY: Float? = if (design.display != Display.BOTH) null else if (upperFree) -34f else if (lowerFree) 34f else null
    private val dateRight = design.date == DateStyle.WINDOW_RIGHT && analog && Field.RIGHT !in fields
    private val belowTaken = design.date != DateStyle.NONE && !dateRight
    private val extraY: Float? = when {
        design.extra == Extra.NONE || design.display == Display.STACKED -> null
        upperFree && smallTimeY != -34f -> if (crowded) -36f else -46f
        lowerFree && smallTimeY != 34f && !belowTaken -> if (crowded) 38f else 46f
        else -> null
    }
    private val dateY: Float? = when {
        lowerFree && smallTimeY != 34f -> if (crowded) 38f else 46f
        upperFree && smallTimeY != -34f && extraY == null -> -36f
        else -> null
    }
    private val dateMiddle = design.date != DateStyle.NONE && design.display != Display.STACKED && (design.date != DateStyle.WINDOW_RIGHT || !analog) && dateY != null

    /** From the centre to the fields left and right, with a small distance. */
    private val sideRoom = (fields.edge - fields.size) / PIXELS - 3f

    /** The line along the rim lies outside of everything, or inside of the seconds if they run there too. */
    private val rimR = if (seconds == Seconds.RING) 86.5f else 91.5f

    /** Marks and numerals move in to make room for that line. */
    private val room = if (design.rim == Rim.NONE) 1f else (rimR - 3.5f) / 91f

    private val smooth = if (design.glide) Turn.SECOND_SMOOTH else Turn.SECOND

    fun build(): Scene {
        val ground = ground()
        return Scene(opaque(palette.dial), ground + dial(), hands(), alwaysOn(), ground = ground.size)
    }

    // ---- dial ----

    private fun ground(): List<Layer> = buildList {
        // Wider than the screen, so a shifted dial never shows an edge.
        add(still(Disc(0f, 0f, 100f, opaque(palette.dial))))
        addAll(surface())
    }

    private fun dial(): List<Layer> = buildList {
        add(still(*rim().toTypedArray()))
        add(Layer(Turn.NONE, marks(design.markers, ink)))
        if (analog) add(Layer(Turn.NONE, numerals(design.numerals, opaque(ink))))
        add(Layer(Turn.NONE, date()))
        if (seconds == Seconds.SMALL_DIAL) {
            add(still(Disc(0f, SMALL_Y, 18f, opaque(palette.dial)), Ring(0f, SMALL_Y, 18f, 1f, opaque(ink))))
            add(Layer(Turn.NONE, ticks(12, 16f, 4f, 0.06f, opaque(ink), trim = false), y = SMALL_Y))
        }
        addAll(extra())
        add(Layer(Turn.NONE, digits()))
    }.filter { it.shapes.isNotEmpty() }

    private fun surface(): List<Layer> {
        val soft = tint(ink, 0x1f)
        return when (design.surface) {
            Surface.PLAIN -> emptyList()
            Surface.SPLIT -> listOf(Layer(Turn.HOUR, listOf(Slice(100f, 180f, 360f, soft))))
            Surface.RAYS -> listOf(Layer(Turn.NONE, List(24) { Slice(100f, it * 15f, it * 15f + 7.5f, tint(ink, 0x12)) }))
            Surface.INNER -> listOf(still(Disc(0f, 0f, 54f, soft)))
            Surface.HOLES -> listOf(
                Layer(Turn.NONE, listOf(14f to 8, 26f to 15, 38f to 22, 50f to 29, 62f to 36).flatMap { (r, count) -> dots(count, r, 4.4f, tint(ink, 0x38)) }),
            )
            Surface.GROOVES -> listOf(Layer(Turn.NONE, List(10) { Ring(0f, 0f, 8f + it * 7, 1.6f, soft) }))
            Surface.SWEEP -> listOf(still(Slice(100f, 0f, 0f, soft, endTurn = Turn.MINUTE)))
            Surface.GRADIENT -> listOf(still(Cover("wm_gradient", opaque(ink))))
            Surface.EDGE -> listOf(still(Cover("wm_edge", opaque(ink))))
            Surface.BRUSHED -> listOf(still(Cover("wm_brushed", opaque(ink))))
            Surface.WOOD -> listOf(still(Cover("wm_wood", opaque(ink))))
            Surface.HILLS -> landscape("wm_hills")
            Surface.MOUNTAINS -> landscape("wm_mountains")
            Surface.SEA -> landscape("wm_sea")
            Surface.CITY -> landscape("wm_city")
            // A veil in the colour of the dial keeps the marks readable.
            Surface.PHOTO -> listOf(still(Cover(Cover.PHOTO, "#ffffffff"), Disc(0f, 0f, 100f, tint(palette.dial, 0x59))))
        }
    }

    /** The sun is highest at noon and the moon at midnight. In the evening they sink behind the hills. */
    private fun landscape(name: String) = listOf(
        Layer(
            Turn.DAY,
            // Further out they keep clear of the weather and the other signs.
            (if (extraY != null && extraY < 0) 73f else 56f).let { r ->
                listOf(Disc(0f, r, 8.5f, blend(palette.dial, palette.accent, 0.75f)), Disc(0f, -r, 7.5f, blend(palette.dial, ink, 0.5f)), Disc(3.4f, -r - 2, 6.6f, opaque(palette.dial)))
            },
            y = 8f,
        ),
        still(Cover("${name}_1", blend(palette.dial, ink, 0.12f)), Cover("${name}_2", blend(palette.dial, ink, 0.22f)), Cover("${name}_3", blend(palette.dial, ink, 0.34f))),
    )

    // ---- values of the watch ----

    private fun rim(): List<Shape> {
        val track = tint(ink, 0x26)
        // Both halves grow from the bottom to the top.
        fun arc(value: Turn, color: String, start: Float, sweep: Float, backwards: Boolean) = listOf(
            RimArc(rimR, 3f, track, Turn.FULL, start, sweep), RimArc(rimR, 3f, color, value, start, sweep, backwards),
        )
        return when (design.rim) {
            Rim.NONE -> emptyList()
            Rim.BATTERY -> arc(Turn.BATTERY, accent, 0f, 360f, false)
            Rim.STEPS -> arc(Turn.STEPS, accent, 0f, 360f, false)
            Rim.BOTH -> arc(Turn.STEPS, accent, 187f, 166f, false) + arc(Turn.BATTERY, opaque(ink), 7f, 166f, true)
            Rim.DAY -> arc(Turn.DAY, accent, 0f, 360f, false)
        }
    }

    private fun extra(): List<Layer> {
        val y = extraY ?: return emptyList()
        return when (design.extra) {
            Extra.NONE -> emptyList()
            Extra.MOON -> moon(y)
            Extra.WEEKDAYS -> weekdays(y)
            Extra.WEATHER -> Sky.entries.map { Layer(Turn.NONE, sky(it, -12f, y), shown = Shown.Weather(it)) } +
                Layer(Turn.NONE, listOf(Label(LabelValue.Temperature, 12f, y, 12f, opaque(ink), design.font)), shown = Shown.WeatherKnown)
        }
    }

    /** The row starts with the first day of the week where the phone is at home. */
    private fun weekdays(y: Float): List<Layer> {
        val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
        val days = List(7) { first.plus(it.toLong()) }
        fun letter(day: DayOfWeek, index: Int, color: String) =
            Label(LabelValue.Fixed(day.getDisplayName(TextStyle.NARROW_STANDALONE, Locale.getDefault()).take(1)), (index - 3) * 8.2f, y, 7.6f, color, design.font)
        return listOf(Layer(Turn.NONE, days.mapIndexed { index, day -> letter(day, index, blend(palette.dial, ink, 0.62f)) })) + days.mapIndexed { index, day ->
            Layer(Turn.NONE, listOf(Disc((index - 3) * 8.2f, y, 5f, accent), letter(day, index, opaque(palette.dial))), shown = Shown.Weekday(day.value % 7 + 1))
        }
    }

    private fun moon(y: Float): List<Layer> {
        val r = 10f
        val dark = blend(palette.dial, ink, 0.2f)
        val light = opaque(ink)
        // The shadow ends in half an ellipse, which adds to the bright half or takes away from it.
        return listOf(still(Disc(0f, y, r, dark))) + (1..7).map { phase ->
            val half = if (phase < 4) Slice(r, 0f, 180f, light, y = y) else Slice(r, 180f, 360f, light, y = y)
            val shapes = when (phase) {
                2, 6 -> listOf(half)
                4 -> listOf(Disc(0f, y, r, light))
                else -> listOf(half, Oval(0f, y, r * 1.2f, 2 * r, if (phase == 1 || phase == 7) dark else light))
            }
            Layer(Turn.NONE, shapes, shown = Shown.Moon(phase))
        }
    }

    /** A sign for the weather around [x], [y], about 16 wide. */
    private fun sky(sky: Sky, x: Float, y: Float): List<Shape> {
        val color = opaque(ink)
        val soft = blend(palette.dial, ink, 0.55f)
        fun sun(x: Float, y: Float, r: Float) = List(8) { index ->
            val (dx, dy) = point(1f, index * 45f)
            Line(x + dx * r * 1.5f, y + dy * r * 1.5f, x + dx * r * 2.1f, y + dy * r * 2.1f, 1.3f, accent)
        } + Disc(x, y, r, accent)
        fun cloud(y: Float, color: String) = listOf(Disc(x - 3.6f, y + 0.6f, 3.4f, color), Disc(x + 0.6f, y - 1.4f, 4.6f, color), Disc(x + 4.6f, y + 1f, 3f, color), Box(x + 0.4f, y + 2.4f, 11f, 3.2f, 1.6f, color))
        return when (sky) {
            Sky.SUN -> sun(x, y, 3.8f)
            Sky.MOON -> listOf(Disc(x, y, 6f, color), Disc(x + 3f, y - 2f, 5.2f, opaque(palette.dial)))
            Sky.PARTLY -> sun(x + 3f, y - 3f, 3f) + cloud(y + 2f, color)
            Sky.CLOUDS -> cloud(y, color)
            Sky.FOG -> List(3) { Line(x - 6f, y - 4f + it * 4f, x + 6f, y - 4f + it * 4f, 1.6f, if (it == 1) color else soft) }
            Sky.RAIN -> cloud(y - 2f, color) + List(3) { Line(x - 3f + it * 3.6f, y + 4f, x - 4.4f + it * 3.6f, y + 8f, 1.3f, accent) }
            Sky.SNOW -> cloud(y - 2f, color) + List(3) { Disc(x - 3.4f + it * 3.6f, y + if (it == 1) 7.4f else 5.4f, 1.2f, soft) }
            Sky.THUNDER -> cloud(y - 2f, color) + listOf(Line(x + 1.6f, y + 2.6f, x - 1.2f, y + 6f, 1.5f, accent), Line(x - 1.4f, y + 5.6f, x + 2f, y + 5.6f, 1.5f, accent), Line(x + 1.8f, y + 5.2f, x - 0.8f, y + 9f, 1.5f, accent))
            Sky.WIND -> listOf(Line(x - 6f, y - 3.6f, x + 4f, y - 3.6f, 1.6f, color), Line(x - 4f, y, x + 6.6f, y, 1.6f, soft), Line(x - 6f, y + 3.6f, x + 2f, y + 3.6f, 1.6f, color))
        }
    }

    private fun marks(markers: Markers, color: String): List<Shape> {
        val full = opaque(color)
        val soft = tint(color, 0x99)
        return when (markers) {
            Markers.FINE -> ticks(60, 88f, 5f, 0.08f, soft) + ticks(12, 86f, 9f, 0.04f, full)
            Markers.TRACK -> listOf(Ring(0f, 0f, 91f * room, 0.8f, soft), Ring(0f, 0f, 83f * room, 0.8f, soft)) +
                ticks(60, 87f, 8f, 0.08f, soft) + ticks(12, 87f, 8f, 0.05f, full)
            Markers.LONG -> ticks(60, 89f, 4f, 0.08f, soft) + ticks(12, 76f, 29f, 0.022f, full)
            Markers.BLOCK -> ticks(12, 81f, 17f, 0.12f, full)
            Markers.DOTS -> dots(60, 86f * room, 3f, soft) + dots(12, 86f * room, 7.5f, full)
            Markers.HOURS -> ticks(12, 84f, 13f, 0.035f, full)
            Markers.DOUBLE -> ticks(60, 88f, 5f, 0.08f, soft) + ticks(12, 83f, 15f, 0.04f, full) + double(83f * room, 7.5f * room, full)
            Markers.PEARLS -> dots(24, 86f * room, 5f, soft) + dots(4, 86f * room, 9f, full)
            Markers.DASHES -> ticks(60, 86f, 9f, 0.14f, soft) + ticks(4, 86f, 9f, 0.02f, full)
            Markers.QUARTERS -> ticks(4, 79f, 24f, 0.022f, full) + dots(12, 86f * room, 4f, full).filterIndexed { index, _ -> index % 3 != 0 }
            Markers.NONE -> emptyList()
        }
    }

    /** A second stroke beside the one at twelve. */
    private fun double(r: Float, half: Float, color: String): List<Shape> =
        if (isField(0)) emptyList() else listOf(-3.4f, 3.4f).map { Line(it, -r - half, it, -max(r - half, if (hasNumeral(0)) numeralEdge else 0f), 1.8f, color) }

    /** Strokes of [length] around the radius [r], each filling [part] of its step. */
    private fun ticks(count: Int, radius: Float, long: Float, part: Float, color: String, trim: Boolean = true): List<Shape> = List(count) { index ->
        val r = if (trim) radius * room else radius
        val length = if (trim) long * room else long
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
            // Large ones move in a little, so that they keep away from the marks.
            val (x, y) = point((r - (numeralScale - 1) * 8) * room, hour * 30f)
            return Label(LabelValue.Fixed(text), x, y, size * numeralScale * room, color, design.font)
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

    private val numeralScale get() = when (design.numeralSize) {
        Scale.SMALL -> 0.8f
        Scale.NORMAL -> 1f
        Scale.LARGE -> 1.2f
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
        val places = listOfNotNull(dateY.takeIf { dateMiddle }, smallTimeY, extraY)
        return (hour == 3 && dateRight) || (hour in listOf(11, 0, 1) && places.any { it < 0 }) || (hour in listOf(5, 6, 7) && places.any { it > 0 })
    }

    /** How far out the numerals reach, with some air. */
    private val numeralEdge: Float get() = when (design.numerals) {
        Numerals.MINUTES -> 81f
        Numerals.HOURS_24 -> 79f
        else -> 77f
    } * room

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
            Display.ANALOG -> if (seconds == Seconds.DIGITS) listOf(Label(LabelValue.Seconds, 0f, if (crowded) 38f else 46f, 15f, accent, design.font)) else emptyList()
            Display.DIGITAL -> {
                val small = seconds == Seconds.DIGITS
                val size = (if (sides) minOf(20f, sideRoom * 0.75f) else if (small) 42f else 50f) / design.font.wide
                // Beside the time there is only room for the seconds as long as no field sits there.
                listOfNotNull(
                    Label(LabelValue.Time, if (small && !sides) -9f else 0f, if (small && sides) -4f else 0f, size, color, design.font),
                    if (!small) null
                    else if (sides) Label(LabelValue.Seconds, 0f, 12f, 11f, accent, design.font)
                    else Label(LabelValue.Seconds, 60f, size * 0.17f, size * 0.42f, accent, design.font),
                )
            }
            Display.STACKED -> {
                val size = minOf(if (ends) 34f else if (sides) 50f else 70f, if (sides) sideRoom * 1.45f else 70f)
                listOf(
                    Label(LabelValue.Hours, 0f, -size * STACK, size, color, design.font),
                    Label(LabelValue.Minutes, 0f, size * STACK, size, accent, design.font),
                ) + if (seconds == Seconds.DIGITS && !sides) listOf(Label(LabelValue.Seconds, size * 0.62f + 14f, size * (STACK + 0.12f), size * 0.27f, color, design.font)) else emptyList()
            }
            Display.BOTH -> listOfNotNull(smallTimeY?.let { Label(LabelValue.Time, 0f, it, 17f, accent, design.font) })
        }
    }

    // ---- hands ----

    private fun hands(): List<Layer> = buildList {
        if (analog) addAll(pair(design.hands, handColor, outline = null).map(::gliding))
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
            Seconds.DOT -> add(Layer(smooth, listOf(Disc(0f, if (design.rim == Rim.NONE) -89f else -90f, 4f, if (design.rim == Rim.NONE) accent else opaque(ink)))))
            Seconds.SMALL_DIAL -> add(Layer(smooth, listOf(Bar(1.8f, -4f, 14f, 0.9f, accent)), y = SMALL_Y))
            Seconds.DIGITS, Seconds.NONE -> Unit
        }
        if (analog && seconds != Seconds.HAND && seconds != Seconds.LOOP) add(still(Disc(0f, 0f, 3.6f, handColor)))
    }

    /** With gliding seconds the other hands do not jump either. */
    private fun gliding(layer: Layer): Layer {
        if (!design.glide) return layer
        return Layer(if (layer.turn == Turn.HOUR) Turn.HOUR_SMOOTH else Turn.MINUTE_SMOOTH, layer.shapes)
    }

    /** Hour and minute hand, filled or, for the always-on screen, as an [outline]. */
    private fun pair(hands: Hands, color: String, outline: Float?): List<Layer> = shape(hands, color, outline).map { layer -> Layer(layer.turn, layer.shapes.map(::sized)) }

    private val handLength = when (design.handLength) {
        Scale.SMALL -> 0.84f
        Scale.NORMAL -> 1f
        Scale.LARGE -> 1.08f
    }
    private val handWidth = when (design.handWidth) {
        Scale.SMALL -> 0.7f
        Scale.NORMAL -> 1f
        Scale.LARGE -> 1.35f
    }

    /** A part of a hand in the length and width of this look. What lies behind the centre keeps its length. */
    private fun sized(shape: Shape): Shape {
        fun long(y: Float) = if (y > 0) y * handLength else y
        return when (shape) {
            is Bar -> shape.copy(width = shape.width * handWidth, from = long(shape.from), to = long(shape.to), round = shape.round * handWidth)
            is Ring -> shape.copy(y = -long(-shape.y), width = shape.width * handWidth)
            is Picture -> shape.copy(length = handLength, width = handWidth)
            else -> shape
        }
    }

    private fun shape(hands: Hands, color: String, outline: Float?): List<Layer> {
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
            Hands.SWORD -> picture(PictureHand.SWORD_HOUR, PictureHand.SWORD_MINUTE)
            Hands.ARROW -> picture(PictureHand.ARROW_HOUR, PictureHand.ARROW_MINUTE)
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

    /** [part] of [second] in [first], with nothing shining through. */
    private fun blend(first: String, second: String, part: Float): String {
        fun channel(color: String, at: Int) = color.substring(at, at + 2).toInt(16)
        return "#ff" + listOf(1, 3, 5).joinToString("") { "%02x".format(Locale.ROOT, (channel(first, it) * (1 - part) + channel(second, it) * part).roundToInt()) }
    }

    private fun opaque(color: String) = tint(color, 0xff)
    private fun tint(color: String, alpha: Int) = "#%02x".format(Locale.ROOT, alpha) + color.removePrefix("#")

    companion object {
        /** Pixels per unit on a dial 450 wide. */
        const val PIXELS = 225f / Scene.RADIUS
        private const val SMALL_Y = 46f

        /** Half the distance between stacked hours and minutes, for a size of 1. */
        private const val STACK = 0.44f
        private val ROMAN = listOf("XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI")
    }
}
