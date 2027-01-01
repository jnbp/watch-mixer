package io.github.jnbp.watchmixer.face

import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Turns a [Design] into shapes. All measures are for a dial of radius 94. */
class SceneBuilder(private val design: Design, private val palette: Palette, allFields: Fields = Fields(), private val nightAccent: String = palette.accent) {
    private val ink = palette.ink
    private val accent = opaque(palette.accent)
    private val handColor = opaque(palette.hands ?: palette.ink)

    private val timeField = design.timeField
    private val fields = allFields.copy(sources = design.fieldsOn(allFields))
    private val display = design.display
    private val analog = display == Display.ANALOG || display == Display.BOTH
    private val bezel = design.bezelShown

    /** Forecast and apps lie where otherwise marks and numerals are. */
    private val ringed = design.ring != Around.NONE && design.ring != Around.HOURS_24

    /** The values lie along the rim: as words, or as lines with a word at their end. */
    private val rims = design.infoStyle == InfoStyle.RIMS
    private val rimmed = rims || design.infoStyle == InfoStyle.ARC

    /** The values of the look in the four places. Along the rim they leave these free. */
    private val infos: Map<Field, Info> =
        if (display.ownsDial || ringed || design.infoStyle == InfoStyle.NONE) emptyMap()
        else PLACES.zip(design.infos).filter { (place, info) -> info != Info.NONE && (rims || place != timeField) && (rimmed || place !in fields) }.toMap()

    /** The four places that hold a field or a value of the look. */
    private val taken: Set<Field> = fields.sources.keys + if (rimmed) emptySet() else infos.keys

    /** The ring of the 24 hours lies inside of the numerals, or outside in the place of the marks. */
    private val dayRing = design.ring == Around.HOURS_24 && !display.ownsDial && !(analog && design.numerals == Numerals.HOURS_24)
    private val dayRingInside = dayRing && analog && design.numerals != Numerals.NONE

    /** Numerals leave less room in the middle. */
    private val crowded = analog && design.numerals != Numerals.NONE

    /** The field at the bottom and the stacked minutes need the place of the small seconds. */
    private val seconds = when {
        // Digits stand below the centre of a dial with hands, where the small dial would be.
        design.seconds == Seconds.DIGITS && analog -> if (Field.BOTTOM in taken || display == Display.BOTH) Seconds.HAND else Seconds.DIGITS
        // Hours above, seconds below, and the long hand in the middle is the one of the minutes.
        display == Display.REGULATOR && design.seconds in setOf(Seconds.HAND, Seconds.LOOP, Seconds.SMALL_DIAL) -> Seconds.SMALL_DIAL
        design.seconds != Seconds.SMALL_DIAL -> design.seconds
        display == Display.STACKED || display.ownsDial || design.timeAt == TimePlace.BOTTOM -> Seconds.RING
        Field.BOTTOM in taken -> if (analog) Seconds.HAND else Seconds.RING
        else -> Seconds.SMALL_DIAL
    }

    /** With digits the large moon makes room for them at the top. */
    private val moonLow = design.surface == Surface.FULL_MOON && (display == Display.DIGITAL || display == Display.BOTH)

    /** Nothing else finds a place above or below the centre. */
    private val full = display.ownsDial || ringed || moonLow

    // Above and below the centre there is room for one thing each: a field, the small seconds, the
    // small digital time or the date. What finds no place is left out.
    private val lowerFree = Field.BOTTOM !in taken && timeField != Field.BOTTOM && seconds != Seconds.SMALL_DIAL && !(analog && seconds == Seconds.DIGITS)
    private val upperFree = Field.TOP !in taken && timeField != Field.TOP
    private val smallTimeY: Float? = if (display != Display.BOTH) null else if (lowerFree && design.timePlace == TimePlace.BOTTOM) 34f else if (upperFree) -34f else if (lowerFree) 34f else null
    private val dateRight = design.date == DateStyle.WINDOW_RIGHT && analog && Field.RIGHT !in taken
    private val belowTaken = design.date != DateStyle.NONE && !dateRight
    private val extraY: Float? = when {
        design.extra == Extra.NONE || display == Display.STACKED || full -> null
        // The row of hours is too wide for the room between numerals.
        design.extra == Extra.FORECAST && crowded -> null
        upperFree && smallTimeY != -34f -> if (crowded) -36f else -46f
        lowerFree && smallTimeY != 34f && !belowTaken -> if (crowded) 38f else 46f
        else -> null
    }
    private val dateY: Float? = when {
        lowerFree && smallTimeY != 34f -> if (crowded) 38f else 46f
        upperFree && smallTimeY != -34f && extraY == null -> -36f
        else -> null
    }
    private val dateMiddle = !full && design.date != DateStyle.NONE && display != Display.STACKED && (design.date != DateStyle.WINDOW_RIGHT || !analog) && dateY != null

    /** From the centre to the fields left and right, with a small distance. */
    private val sideRoom = (fields.edge - fields.size) / PIXELS - 3f

    /** The line along the rim lies outside of everything, or inside of the seconds if they run there too. */
    private val rimR = (if (seconds == Seconds.RING || seconds == Seconds.SEGMENTS) 86.5f else 91.5f) - if (bezel == Bezel.NONE) 0f else 16f

    /** The seconds along the rim, inside of a wide ring. */
    private val secondsR = if (bezel == Bezel.NONE) 91.5f else 75.5f

    private val arched get() = if (display == Display.QUARTET) design.infoStyle != InfoStyle.NONE else rimmed && (infos.isNotEmpty() || (display.ownsDial && display in RIMMED))

    /** Marks and numerals move in to make room for that line. */
    private val room = ((if (design.rim == Rim.NONE) (if (bezel == Bezel.NONE) 91f else if (seconds == Seconds.RING || seconds == Seconds.SEGMENTS) 72f else 76f) else rimR - 3.5f) - if (arched) (if (bezel == Bezel.NONE) 9.5f else 12f) else 0f) / 91f

    private val smooth = if (design.glide) Turn.SECOND_SMOOTH else Turn.SECOND

    fun build(): Scene {
        val ground = ground()
        return Scene(opaque(palette.dial), ground + dial(), hands(), alwaysOn(), ground = ground.size, fields = fields)
    }

    // ---- dial ----

    private fun ground(): List<Layer> = buildList {
        // Wider than the screen, so a shifted dial never shows an edge.
        add(still(Disc(0f, 0f, 100f, opaque(palette.dial))))
        addAll(surface())
        addAll(bezel())
    }

    private fun dial(): List<Layer> = buildList {
        add(still(*rim().toTypedArray()))
        if (!ringed && display != Display.DISCS && !(dayRing && !dayRingInside)) add(Layer(Turn.NONE, marks(design.markers, ink)))
        addAll(around())
        if (analog) add(Layer(Turn.NONE, numerals(design.numerals, opaque(ink))))
        add(Layer(Turn.NONE, date()))
        if (seconds == Seconds.SMALL_DIAL) {
            add(still(Disc(0f, SMALL_Y, 18f, opaque(palette.dial)), Ring(0f, SMALL_Y, 18f, 1f, opaque(ink))))
            add(Layer(Turn.NONE, ticks(12, 16f, 4f, 0.06f, opaque(ink), trim = false), y = SMALL_Y))
        }
        addAll(extra())
        add(Layer(Turn.NONE, inscription()))
        addAll(infos())
        if (display.ownsDial) addAll(ownDial()) else add(Layer(Turn.NONE, digits()))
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
            Surface.MATRIX -> listOf(still(Cover("wm_matrix", blend(palette.dial, ink, 0.11f), matrixScale)))
            Surface.TERRAIN -> blend(palette.dial, palette.accent, if (bold) 1f else 0.36f).let { land ->
                listOf(still(Box(0f, 50f, 200f, 100f, 0f, land), Cover("wm_terrain", blend(land.removeRange(1, 3), if (bold) palette.dial else palette.accent, 0.32f))))
            }
            Surface.BLOSSOM -> listOf(
                Layer(Turn.HOUR, listOf(Cover("wm_blossom_1", blend(palette.dial, palette.accent, if (crossed) 0.3f else 0.62f)), Cover("wm_blossom_2", blend(palette.dial, palette.accent, if (crossed) 0.46f else 0.86f)))),
                still(Disc(0f, 0f, 22f, blend(palette.accent, ink, 0.6f))),
            )
            Surface.DAYLIGHT -> listOf(
                still(Slice(SKY, 270f, 450f, blend(palette.dial, palette.accent, 0.5f)), Slice(SKY, 90f, 270f, blend(palette.dial, palette.accent, 0.22f))),
                // Midnight is at the bottom, so by day the sun stands in the upper half.
                Layer(Turn.DAY, listOf(Disc(0f, 48f, 7f, SUN))),
            )
            Surface.FULL_MOON -> (
                // Behind hands and digits it steps back, so that they stay readable.
                if (moonLow && display == Display.DIGITAL) moon(moonY, moonR, light = "#fff1ede0", dark = blend(palette.dial, "#8a877e", 0.4f))
                else moon(moonY, moonR, light = blend(palette.dial, if (darkDial) "#d8d4c8" else "#8f8a7c", 0.4f), dark = blend(palette.dial, if (darkDial) "#d8d4c8" else "#8f8a7c", 0.16f))
                ) + still(*CRATERS.map { (x, y, r) -> Disc(x * moonR, moonY + y * moonR, r * moonR, tint(palette.dial, 0x24)) }.toTypedArray())
            Surface.FAN -> listOf(still(Cover("wm_fan_1", blend(palette.dial, ink, 0.32f)), Cover("wm_fan_2", blend(palette.dial, palette.accent, 0.46f)), Cover("wm_brushed", tint(ink, 0xb0))))
            Surface.SWIRL -> listOf(still(Cover("wm_swirl", blend(palette.dial, ink, 0.42f))))
            Surface.BUBBLES -> listOf(still(Cover("wm_smoke", tint(palette.accent, 0xb0)), Cover("wm_bubbles_1", blend(palette.dial, palette.accent, 0.72f)), Cover("wm_bubbles_2", blend(palette.accent, ink, 0.25f))))
            Surface.SPRAY -> listOf(still(Cover("wm_spray", blend(palette.dial, palette.accent, 0.75f))))
            Surface.WAVES -> listOf(still(Cover("wm_waves", blend(palette.dial, ink, 0.34f))))
            Surface.STRIPES -> listOf(still(Cover("wm_stripes", blend(palette.dial, ink, 0.4f))))
            Surface.HAMMERED -> listOf(still(Cover("wm_hammered", blend(palette.dial, palette.accent, 0.8f))))
            Surface.STARS -> listOf(still(Cover("wm_stars", blend(palette.dial, ink, 0.8f))))
            Surface.FLOWERS -> listOf(still(Cover("wm_flower_1", blend(palette.dial, palette.accent, 0.75f)), Cover("wm_flower_2", blend(palette.accent, ink, 0.45f))))
            Surface.SMOKE -> listOf(still(Cover("wm_smoke", blend(palette.dial, if (darkDial) ink else palette.accent, 0.75f))))
            Surface.DUO -> listOf(still(Slice(100f, 118f, 298f, blend(palette.dial, palette.accent, 0.42f))))
            Surface.GEARS -> {
                // Numerals need the room around them.
                val part = if (crowded) 0.76f else 1f
                fun gear(x: Float, y: Float, size: Float, color: String, turn: Turn, back: Boolean) = Layer(turn, listOf(Sign("wm_gear", 0f, 0f, size * part, color)), x = x * part, y = y * part, back = back)
                val metal = blend(palette.dial, palette.accent, 0.62f)
                listOf(
                    still(Disc(0f, 0f, 62f * part, blend(palette.dial, "#000000", 0.3f)), Ring(0f, 0f, 62f * part, 1.6f, metal)),
                    gear(-22f, -18f, 66f, blend(palette.dial, palette.accent, 0.36f), Turn.MINUTE_SMOOTH, false),
                    gear(24f, 12f, 52f, metal, smooth, true),
                    gear(-12f, 32f, 40f, blend(palette.dial, ink, 0.45f), smooth, false),
                    still(*listOf(-22f to -18f, 24f to 12f, -12f to 32f).map { (x, y) -> Disc(x * part, y * part, 2.6f * part, blend(palette.accent, ink, 0.5f)) }.toTypedArray()),
                )
            }
            Surface.GLOW -> listOf(still(Cover("wm_glow", blend(palette.dial, palette.accent, if (darkDial) 0.62f else 0.5f))))
            // Two rounds of rays, of which one turns: where they cross, new lines come and go.
            Surface.SHIMMER -> listOf(still(Cover("wm_rays_1", blend(palette.dial, ink, 0.34f))), Layer(if (seconds == Seconds.NONE) Turn.MINUTE else smooth, listOf(Cover("wm_rays_2", blend(palette.dial, palette.accent, 0.5f)))))
            // A veil in the colour of the dial keeps the marks readable.
            Surface.PHOTO -> listOf(still(Cover(Cover.photo(design.photo), "#ffffffff")), veil())
            Surface.PHOTOS -> List(design.photos) { index ->
                Layer(Turn.NONE, listOf(Cover(Cover.photo(index), "#ffffffff")), shown = if (design.photos == 1) null else Shown.Photo(index, design.photos))
            } + veil()
        }
    }

    private fun veil() = still(Disc(0f, 0f, 100f, tint(palette.dial, 0x59)))

    private val darkDial get() = Colors.contrast(palette.dial, "#ffffff") > Colors.contrast(palette.dial, "#000000")

    /** The accent fills half of the dial only where nothing else in that colour crosses it. */
    private val bold get() = design.timeAt != TimePlace.TOP && design.timeAt != TimePlace.BOTTOM && (display == Display.STACKED || display == Display.SIDE) && design.rim == Rim.NONE && (seconds == Seconds.DIGITS || seconds == Seconds.NONE)

    /** The second hand or digits lie over the petals. */
    private val crossed get() = !analog || seconds == Seconds.HAND || seconds == Seconds.LOOP

    private val moonY get() = if (moonLow) 18f else 0f
    private val moonR get() = if (moonLow) 40f else 48f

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

    /** Dial or ink, whichever reads better on [fill]. */
    private fun on(fill: String): String {
        val plain = "#" + fill.takeLast(6)
        return opaque(if (Colors.contrast(plain, palette.ink) >= Colors.contrast(plain, palette.dial)) palette.ink else palette.dial)
    }

    /** The wide ring at the edge. It reaches beyond the screen, like the dial. */
    private fun bezel(): List<Layer> {
        val soft = blend(palette.dial, ink, 0.13f)
        val strong = blend(palette.accent, palette.dial, 0.12f)
        fun band(color: String) = Ring(0f, 0f, 89f, 22f, color)
        fun strokes(count: Int, r: Float, long: Float, color: String, skip: (Int) -> Boolean) = List(count) { it }.filterNot(skip).map { index ->
            val (x1, y1) = point(r - long / 2, index * 360f / count)
            val (x2, y2) = point(r + long / 2, index * 360f / count)
            Line(x1, y1, x2, y2, 1.4f, color)
        }
        fun words(count: Int, size: Float, color: String, word: (Int) -> String?) = List(count) { index -> word(index)?.let { Curved(LabelValue.Fixed(it), 86f - size * 0.36f, index * 360f / count, size, color, text) } }.filterNotNull()
        val edge = Ring(0f, 0f, 78f, 0.8f, tint(ink, 0x50))
        return when (bezel) {
            Bezel.NONE -> emptyList()
            Bezel.DIVER -> on(strong).let { color ->
                listOf(still(band(strong), edge, *strokes(12, 86f, 7f, color) { it % 2 == 0 }.toTypedArray(), Sign("wm_triangle", 0f, -86f, 11f, color), *words(6, 11f, color) { if (it == 0) null else "${it * 10}" }.toTypedArray()))
            }
            Bezel.MINUTES -> on(soft).let { color ->
                listOf(still(band(soft), edge, *strokes(60, 85.5f, 5f, tint(color.removeRange(1, 3), 0x99)) { it % 5 == 0 }.toTypedArray(), *words(12, 8.5f, color) { if (it == 0) "60" else "${it * 5}".padStart(2, '0') }.toTypedArray()))
            }
            Bezel.DAY_NIGHT -> listOf(
                still(
                    RimArc(89f, 22f, strong, Turn.FULL, 90f, 180f, round = false), RimArc(89f, 22f, soft, Turn.FULL, 270f, 180f, round = false), edge,
                    // Both colours meet at the sixth and the eighteenth hour, where a number would be hard to read.
                    *List(12) { it }.filter { it % 6 != 3 }.map { index -> Curved(LabelValue.Fixed(if (index == 0) "24" else "${index * 2}"), 82.6f, index * 30f, 9.5f, on(if (index in 4..8) strong else soft), text) }.toTypedArray(),
                ),
                // A hand would cross the digits.
                Layer(Turn.DAY, listOf(if (analog) Picture(PictureHand.ARROW_MINUTE, accent, 0.92f, 0.85f) else Disc(0f, -78f, 3.6f, opaque(ink)))),
            )
            Bezel.MONTH -> on("#" + accent.takeLast(6)).let { color ->
                listOf(
                    still(band(soft), edge, *words(31, 6.6f, on(soft)) { "${it + 1}" }.toTypedArray()),
                    Layer(Turn.DATE, listOf(Disc(0f, -86f, 7f, accent), Curved(LabelValue.Day, 83.3f, 0f, 7.6f, color, text))),
                )
            }
            Bezel.WHEEL -> listOf(
                still(
                    *List(30) { index -> RimArc(89f, 22f, if (index == 0) opaque(ink) else if (index % 2 == 0) strong else soft, Turn.FULL, index * 12f - 6f, 12.2f, round = false) }.toTypedArray(), edge,
                    *List(30) { index -> Curved(LabelValue.Fixed(if (index == 0) "60" else "${index * 2}"), 83.2f, index * 12f, 7.4f, if (index == 0) opaque(palette.dial) else on(if (index % 2 == 0) strong else soft), text) }.toTypedArray(),
                ),
            )
        }
    }

    /** The words of the user, above the centre or, if something else is there, below it. */
    private fun inscription(): List<Shape> {
        val words = design.inscription.trim()
        if (words.isEmpty()) return emptyList()
        val font = (design.inscriptionFont?.takeIf { it.writes } ?: text).let { if (it == FaceFont.DOTS && !DOTTED.matches(words)) FaceFont.OUTFIT else it }
        val wanted = when (design.inscriptionSize) {
            Scale.SMALL -> 6.8f
            Scale.NORMAL -> 8.5f
            Scale.LARGE -> 12f
        }
        val size = minOf(wanted, 78f / (words.length * 0.62f * max(font.wide, 1f)))
        fun at(y: Float) = listOf(Label(LabelValue.Fixed(words), 0f, y, size, opaque(ink), font))
        if (display == Display.PANEL) return at(-58f)
        if (full || display == Display.STACKED || dayRingInside) return emptyList()
        val far = if (analog) (if (crowded) 36f else 40f) * room else 44f
        // Everything else has the first choice.
        val places = listOfNotNull(smallTimeY, extraY, dateY.takeIf { dateMiddle })
        return if (upperFree && places.none { it < 0 }) at(-far) else if (lowerFree && places.none { it > 0 }) at(far) else emptyList()
    }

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
            Extra.MOON -> moon(y, 10f)
            Extra.WEEKDAYS -> weekdays(y)
            Extra.FORECAST -> List(4) { index ->
                val hours = index * 2 + 1
                val x = (index - 1.5f) * 22f
                Sky.entries.map { Layer(Turn.NONE, listOf(Sign("wm_sky_${it.name.lowercase(Locale.ROOT)}", x, y - 5f, 13f, if (it == Sky.SUN) accent else opaque(ink))), shown = Shown.Forecast(hours, it)) } +
                    Layer(Turn.NONE, listOf(Label(LabelValue.TemperatureAhead(hours), x, y + 7f, 8f, opaque(ink), text)), shown = Shown.ForecastKnown(hours))
            }.flatten()
            Extra.WEATHER -> Sky.entries.map { Layer(Turn.NONE, sky(it, -12f, y), shown = Shown.Weather(it)) } +
                Layer(Turn.NONE, listOf(Label(LabelValue.Temperature, 12f, y, 12f, opaque(ink), letters)), shown = Shown.WeatherKnown)
        }
    }

    /** The row starts with the first day of the week where the phone is at home. */
    private fun weekdays(y: Float): List<Layer> {
        val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
        val days = List(7) { first.plus(it.toLong()) }
        fun letter(day: DayOfWeek, index: Int, color: String) =
            Label(LabelValue.Fixed(day.getDisplayName(TextStyle.NARROW_STANDALONE, Locale.getDefault()).take(1)), (index - 3) * 8.2f, y, 7.6f, color, letters)
        return listOf(Layer(Turn.NONE, days.mapIndexed { index, day -> letter(day, index, blend(palette.dial, ink, 0.62f)) })) + days.mapIndexed { index, day ->
            Layer(Turn.NONE, listOf(Disc((index - 3) * 8.2f, y, 5f, accent), letter(day, index, opaque(palette.dial))), shown = Shown.Weekday(day.value % 7 + 1))
        }
    }

    private fun moon(y: Float, r: Float, light: String = opaque(ink), dark: String = blend(palette.dial, ink, 0.2f)): List<Layer> {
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

    // ---- around the middle ----

    private fun around(): List<Layer> = when (design.ring) {
        Around.NONE -> emptyList()
        Around.HOURS_24 -> if (dayRing) dayRing() else emptyList()
        Around.WEATHER -> List(8) { index ->
            val hours = index + 1
            val angle = index * 45f
            val (x, y) = point(63f, angle)
            val (tx, ty) = point(82f, angle)
            // Pictures instead of shapes keep the document small, as there are many of them.
            Sky.entries.map { Layer(Turn.NONE, listOf(Sign("wm_sky_${it.name.lowercase(Locale.ROOT)}", x, y, 18f, if (it == Sky.SUN) accent else opaque(ink))), shown = Shown.Forecast(hours, it)) } + Layer(
                Turn.NONE,
                listOf(
                    Label(LabelValue.TemperatureAhead(hours), tx, ty - 3f, 8.5f, opaque(ink), text),
                    Label(LabelValue.HourAhead(hours), tx, ty + 5f, 6f, blend(palette.dial, ink, 0.6f), text),
                ),
                shown = Shown.ForecastKnown(hours),
            )
        }.flatten()
        Around.APPS, Around.APPS_COLORFUL -> {
            val colorful = design.ring == Around.APPS_COLORFUL
            listOf(
                Layer(
                    Turn.NONE,
                    App.entries.flatMapIndexed { index, app ->
                        val (x, y) = point(68f, index * 45f + 22.5f)
                        listOf(Disc(x, y, 18f, if (colorful) MANY[index] else blend(palette.dial, ink, 0.13f)), Sign(app.sign, x, y, 17f, if (colorful) "#ff14171b" else opaque(ink), app, reach = 34f))
                    },
                ),
            )
        }
    }

    private fun dayRing(): List<Layer> {
        val soft = blend(palette.dial, ink, 0.62f)
        // Midnight is at the bottom, like in the sky of the surface.
        if (dayRingInside) {
            val r = 47f * room
            return listOf(
                still(Disc(0f, 0f, r + 7f, blend(palette.dial, ink, 0.07f)), *(0 until 12).filter { index -> ((index + 6) % 12).let { !innerTaken(it) && !isField(it) } && !(index == 0 && seconds in setOf(Seconds.SMALL_DIAL, Seconds.DIGITS)) }.map { index ->
                    val (x, y) = point(r, index * 30f + 180)
                    Label(LabelValue.Fixed(if (index == 0) "24" else "${index * 2}"), x, y, 6.8f, soft, text)
                }.toTypedArray()),
                Layer(Turn.DAY, listOf(Disc(0f, r - 7f, 1.9f, accent))),
            )
        }
        val r = 86f * room
        return listOf(
            still(*(ticks(24, 73f, 5f, 0.07f, soft, cut = false) + List(8) { index ->
                val (x, y) = point(r, index * 45f + 180)
                Label(LabelValue.Fixed("${index * 3}"), x, y, 8f, soft, text)
            }).toTypedArray()),
            Layer(Turn.DAY, listOf(Disc(0f, 79f * room, 2.6f, accent))),
        )
    }

    // ---- values of the look ----

    /** The font for words and values. Some fonts are made for digits only. */
    private val text = if (design.font == FaceFont.SEGMENTS) FaceFont.MONO else if (design.font == FaceFont.LINES || design.font == FaceFont.TALL) FaceFont.OUTFIT else design.font

    /** The font of the values, which the user can pick. */
    private val valueText = design.valuesFont?.takeIf { it.writes } ?: text

    /** A chosen font may be wider than the one the places are made for. */
    private fun fair(size: Float, font: FaceFont) = if (design.valuesFont == null) size else size / max(font.wide, 1f)

    /** The font of the look for more than digits. */
    private val letters = if (design.font == FaceFont.SEGMENTS) FaceFont.MONO else if (design.font == FaceFont.TALL) FaceFont.OUTFIT else design.font

    private fun infos(): List<Layer> = when (design.infoStyle) {
        InfoStyle.NONE -> emptyList()
        InfoStyle.ARC -> infos.flatMap { (place, info) -> arc(place, info) }
        InfoStyle.RIMS -> infos.flatMap { (place, info) -> rimLine(place, info) }
        else -> infos.flatMap { (place, info) ->
            val r = fields.size / PIXELS / 2
            val (x, y) = point(fields.edge / PIXELS - r, place.hour * 30f)
            if (design.infoStyle == InfoStyle.TEXT) written(info, x, y, 12f) else rounded(info, x, y, r)
        }
    }

    /** Along the rim. At the bottom the text runs straight, so that nobody has to read it upside down. */
    private fun arc(place: Field, info: Info): List<Layer> {
        val value = value(info) ?: return emptyList()
        val r = if (bezel == Bezel.NONE && design.rim == Rim.NONE && seconds != Seconds.RING && seconds != Seconds.SEGMENTS) 82f else rimR - 10f
        val shape = if (place == Field.BOTTOM) Label(value, 0f, r + 2f, 9f, opaque(ink), valueText) else Curved(value, r, place.hour * 30f, 9f, opaque(ink), valueText)
        return listOf(Layer(Turn.NONE, listOf(shape), shown = known(info)))
    }

    /** A line along a quarter of the rim that grows away from its value. Above it the value follows the rim, below it stands upright. */
    private fun rimLine(place: Field, info: Info): List<Layer> {
        val value = value(info) ?: return emptyList()
        val outer = if (bezel == Bezel.NONE && design.rim == Rim.NONE && seconds != Seconds.RING && seconds != Seconds.SEGMENTS) 87f else rimR - 7f
        val index = PLACES.indexOf(place)
        // Clockwise from the upper right.
        val (at, start) = listOf(21f to 37f, 160f to 95f, 200f to 215f, 339f to 273f)[index]
        val upper = index == 0 || index == 3
        val (x, y) = point(outer - 3f, at)
        val word = if (upper) Curved(value, outer - 2.6f, at, fair(8.4f, valueText), opaque(ink), valueText) else Label(value, x, y, fair(8.4f, valueText), opaque(ink), valueText)
        val turn = scale(info)
        val line = if (turn == null) emptyList() else listOf(
            RimArc(outer, 4.6f, tint(ink, 0x26), Turn.FULL, start, 48f), RimArc(outer, 4.6f, if (index % 2 == 0) accent else blend(palette.accent, ink, 0.55f), turn, start, 48f, backwards = index == 1 || index == 3),
        )
        return listOf(still(*line.toTypedArray()), Layer(Turn.NONE, listOf(word), shown = known(info)))
    }

    /** What grows from nothing to a goal. */
    private fun scale(info: Info): Turn? = when (info) {
        Info.BATTERY -> Turn.BATTERY
        Info.STEPS -> Turn.STEPS
        Info.SECONDS -> smooth
        Info.TIME -> Turn.DAY
        else -> null
    }

    private fun written(info: Info, x: Float, y: Float, size: Float, color: String = opaque(ink), font: FaceFont = valueText, side: Side = Side.CENTER): List<Layer> {
        val value = value(info) ?: return emptyList()
        return listOf(Layer(Turn.NONE, listOf(Label(value, x, y, fair(size, font), color, font, side)), shown = known(info)))
    }

    private var atRest = false

    private fun rounded(info: Info, x: Float, y: Float, r: Float): List<Layer> = if (design.infoStyle == InfoStyle.GAUGES) openRing(info, x, y, r)
        else if (design.infoStyle == InfoStyle.TILES) tile(info, x, y, r)
        else
        // A hand would stand still for a minute, so the resting watch writes the value.
        if (design.infoStyle == InfoStyle.CIRCLES || atRest) circle(info, x, y, r) else gauge(info, x, y, r, strong = design.infoStyle == InfoStyle.DIALS_STRONG)

    /** A ring with a gap at the bottom, where the sign stands. */
    private fun openRing(info: Info, x: Float, y: Float, r: Float): List<Layer> {
        val value = value(info) ?: return emptyList()
        val full = opaque(ink)
        val track = tint(ink, 0x2c)
        val turn = scale(info)
        val line = listOf(RimArc(r - 2f, 3.6f, track, Turn.FULL, 220f, 280f, x = x, y = y)) + listOfNotNull(turn?.let { RimArc(r - 2f, 3.6f, accent, it, 220f, 280f, x = x, y = y) })
        fun sign(name: String) = listOf(Sign(name, x, y + r * 0.72f, r * 0.5f, accent))
        fun number(size: Float, what: LabelValue = value) = Label(what, x, y, fair(r * size, valueText), full, valueText)
        return when (info) {
            Info.NONE -> emptyList()
            Info.DATE -> listOf(still(*line.toTypedArray(), number(0.8f, LabelValue.Day), Label(LabelValue.Weekday, x, y + r * 0.74f, fair(r * 0.42f, valueText), accent, valueText)))
            Info.MONTH -> listOf(still(*line.toTypedArray(), number(0.44f), *sign("wm_sign_calendar").toTypedArray()))
            Info.BATTERY -> listOf(still(*line.toTypedArray(), number(0.52f), *sign("wm_sign_battery").toTypedArray()))
            Info.STEPS -> listOf(still(*line.toTypedArray(), number(0.5f), *sign("wm_sign_steps").toTypedArray()))
            Info.SECONDS -> listOf(still(*line.toTypedArray(), number(0.74f)))
            Info.TIME -> listOf(still(*line.toTypedArray(), number(0.52f / valueText.wide)))
            Info.TEMPERATURE, Info.WEATHER -> listOf(still(*line.toTypedArray()), Layer(Turn.NONE, listOf(number(0.62f, LabelValue.Temperature)), shown = Shown.WeatherKnown)) +
                Sky.entries.map { Layer(Turn.NONE, listOf(Sign("wm_sky_${it.name.lowercase(Locale.ROOT)}", x, y + r * 0.72f, r * 0.62f, accent)), shown = Shown.Weather(it)) }
        }
    }

    /** A square with round corners instead of a circle, and without a line around it. */
    private fun tile(info: Info, x: Float, y: Float, r: Float): List<Layer> = circle(info, x, y, r).map { layer ->
        layer.copy(shapes = layer.shapes.filter { it !is RimArc }.map { if (it is Disc && it.x == x && it.y == y && it.r == r) Box(x, y, r * 1.92f, r * 1.92f, r * 0.55f, it.color) else it })
    }

    /** A small dial with a hand. What has no scale stays a number. */
    private fun gauge(info: Info, x: Float, y: Float, r: Float, strong: Boolean): List<Layer> {
        val turn = when (info) {
            Info.BATTERY -> Turn.BATTERY
            Info.STEPS -> Turn.STEPS
            Info.SECONDS -> smooth
            Info.TIME -> Turn.DAY
            else -> return circle(info, x, y, r, strong)
        }
        val ground = if (strong) palette.ink else blend(palette.dial, ink, 0.1f).removeRange(1, 3)
        val color = if (strong) opaque(palette.dial) else opaque(ink)
        val soft = blend(ground, "#" + color.takeLast(6), 0.6f)
        // Tens for the percent, and fives for the seconds.
        val count = if (turn == Turn.BATTERY || turn == Turn.STEPS) 10 else 12
        val sign = when (info) {
            Info.BATTERY -> listOf(Sign("wm_sign_battery", x, y + r * 0.45f, r * 0.42f, soft))
            Info.STEPS -> listOf(Sign("wm_sign_steps", x, y + r * 0.45f, r * 0.42f, soft))
            Info.TIME -> listOf(Label(LabelValue.Fixed("24"), x, y + r * 0.45f, r * 0.36f, soft, valueText))
            else -> listOf(Label(LabelValue.Fixed("60"), x, y - r * 0.5f, r * 0.34f, soft, valueText))
        }
        return listOf(
            still(Disc(x, y, r, opaque(ground)), Ring(x, y, r, 0.9f, soft)),
            Layer(Turn.NONE, ticks(count, r - 3f, 3.4f, 0.09f, color, trim = false), x = x, y = y),
            still(*sign.toTypedArray()),
            Layer(turn, listOf(Bar(1.7f, -3.4f, r - 4.4f, 0.8f, if (strong) color else accent)), x = x, y = y),
            still(Disc(x, y, 1.9f, if (strong) color else accent)),
        )
    }

    /** A round window with the value, a sign above it and, where there is a goal, a line around it. */
    private fun circle(info: Info, x: Float, y: Float, r: Float, strong: Boolean = false): List<Layer> {
        val ground = if (strong) palette.ink else palette.dial
        val back = still(Disc(x, y, r, if (strong) opaque(palette.ink) else blend(palette.dial, ink, 0.1f)))
        val full = if (strong) opaque(palette.dial) else opaque(ink)
        val soft = blend(ground, "#" + full.takeLast(6), 0.65f)
        val accent = if (strong) full else this.accent
        fun ring(turn: Turn) = listOf(RimArc(r - 1.6f, 2.4f, tint("#" + full.takeLast(6), 0x26), Turn.FULL, x = x, y = y), RimArc(r - 1.6f, 2.4f, accent, turn, x = x, y = y))
        fun signed(sign: String, value: LabelValue, size: Float) = listOf(Sign(sign, x, y - r * 0.4f, r * 0.62f, soft), Label(value, x, y + r * 0.26f, fair(size, valueText), full, valueText))
        return when (info) {
            Info.NONE -> emptyList()
            Info.DATE -> listOf(back, still(Label(LabelValue.Weekday, x, y - r * 0.42f, fair(r * 0.44f, valueText), soft, valueText), Label(LabelValue.Day, x, y + r * 0.2f, fair(r * 0.82f, valueText), full, valueText)))
            Info.MONTH -> listOf(back, still(*signed("wm_sign_calendar", LabelValue.DayAndMonth, r * 0.5f).toTypedArray()))
            Info.BATTERY -> listOf(back, still(*(ring(Turn.BATTERY) + signed("wm_sign_battery", LabelValue.Battery, r * 0.52f)).toTypedArray()))
            Info.STEPS -> listOf(back, still(*(ring(Turn.STEPS) + signed("wm_sign_steps", LabelValue.Steps, r * 0.5f)).toTypedArray()))
            Info.TEMPERATURE, Info.WEATHER -> listOf(back) + Sky.entries.map { Layer(Turn.NONE, sky(it, x, y - r * 0.36f), shown = Shown.Weather(it)) } +
                Layer(Turn.NONE, listOf(Label(LabelValue.Temperature, x, y + r * 0.42f, fair(r * 0.56f, valueText), full, valueText)), shown = Shown.WeatherKnown)
            Info.SECONDS -> listOf(back, still(Label(LabelValue.Seconds, x, y, fair(r * 0.9f, valueText), accent, valueText)))
            Info.TIME -> listOf(back, still(Label(LabelValue.Clock, x, y, r * 0.62f / valueText.wide, full, valueText)))
        }
    }

    private fun value(info: Info): LabelValue? = when (info) {
        Info.NONE -> null
        Info.DATE -> LabelValue.WeekdayAndDay
        Info.MONTH -> LabelValue.DayAndMonth
        Info.BATTERY -> LabelValue.Battery
        Info.STEPS -> LabelValue.Steps
        Info.TEMPERATURE -> LabelValue.Temperature
        Info.WEATHER -> LabelValue.WeatherName
        Info.SECONDS -> LabelValue.Seconds
        Info.TIME -> LabelValue.Clock
    }

    private fun known(info: Info) = if (info == Info.TEMPERATURE || info == Info.WEATHER) Shown.WeatherKnown else null

    // ---- displays that share out the dial themselves ----

    private fun ownDial(): List<Layer> = when (display) {
        Display.SIDE -> side()
        Display.QUARTET -> listOf(still(*quartet().toTypedArray())) + PLACES.zip(design.infos).flatMap { (place, info) -> if (design.infoStyle == InfoStyle.NONE) emptyList() else if (rims) rimLine(place, info) else arc(place, info) }
        Display.LINES -> lines()
        Display.PANEL -> panel()
        Display.DISCS -> discs()
        Display.REGULATOR -> regulator()
        Display.INSTRUMENT -> instrument()
        Display.BITS -> bits()
        Display.STEP -> step()
        Display.BANNER -> banner()
        Display.CARDS -> cards()
        Display.ARCH -> arch()
        else -> hub()
    }

    /** The time on one side, and three values on the other. */
    private fun side(): List<Layer> {
        val at = design.timeAt
        val time = still(*if (at == TimePlace.TOP || at == TimePlace.BOTTOM) line(0f, (if (at == TimePlace.TOP) -28f else 28f) * room, 46f * minOf(timeScale, 1.08f) * room).toTypedArray()
            else pile(if (at == TimePlace.LEFT) -34f else 34f, 0f, 47f / design.font.wide * timeScale * room, opaque(ink)).toTypedArray())
        if (design.infoStyle == InfoStyle.NONE) return listOf(time)
        val places = listOf(26f to -53f, 51f to 0f, 26f to 53f).map { (x, y) ->
            when (at) {
                TimePlace.RIGHT -> -x to y
                TimePlace.TOP -> y to x
                TimePlace.BOTTOM -> y to -x
                else -> x to y
            }
        }.map { (x, y) -> x * room to y * room }
        val values = places.zip(design.infos).flatMap { (place, info) ->
            val (x, y) = place
            if (rims) return@flatMap emptyList()
            if (design.infoStyle != InfoStyle.TEXT && design.infoStyle != InfoStyle.ARC) return@flatMap rounded(info, x, y, 22.5f * room)
            if (at == TimePlace.TOP || at == TimePlace.BOTTOM) return@flatMap written(info, x * 0.9f, y, 13f)
            val inner = if (abs(x) > 40) x else if (x > 0) x + 6 else x - 6
            written(info, inner, y * 0.7f, 13f)
        }
        return listOf(time) + values + (if (rims) PLACES.zip(design.infos).flatMap { (place, info) -> rimLine(place, info) } else if (design.infoStyle == InfoStyle.ARC) arc(timeField!!, design.infos[3]) else emptyList())
    }

    private val timeScale = when (design.timeSize) {
        Scale.SMALL -> 0.8f
        Scale.NORMAL -> 1f
        Scale.LARGE -> 1.18f
    }

    // ---- digits of dots ----

    /** Digits of dots stand exactly on the dots of the surface. */
    private val matched = design.font == FaceFont.DOTS && design.surface == Surface.MATRIX

    /** The distance of two dots of the surface. Set by the time, which comes in whole pixels. */
    private val matrixScale: Float get() {
        val step = if (matched) time().firstNotNullOfOrNull { (it as? Label)?.takeIf { label -> label.value in TIME || label.value is LabelValue.Digit }?.size?.times(DOT) } else null
        // Too fine for the picture, only every second or third dot of it meets one of a digit.
        val pitch = if (step == null) COARSE else step * ceil(FINEST / step - 0.001f)
        return pitch / FINEST
    }

    private fun time(): List<Shape> = if (display.ownsDial) (if (display == Display.QUARTET) quartet() else if (display == Display.SIDE) side().first().shapes else if (display == Display.STEP) step().first().shapes else if (display == Display.BANNER) banner().first().shapes else if (display == Display.CARDS) cards().first().shapes else emptyList()) else digits()

    /** The size next to [size] whose dots are whole pixels apart. */
    private fun fitting(size: Float) = if (design.font == FaceFont.DOTS) max(2f, (size * DOT * PIXELS).roundToInt().toFloat()) / PIXELS / DOT else size

    /** Moves a middle onto the nearest dot of the surface. */
    private fun snapped(value: Float, size: Float) = if (matched) (value / (size * DOT)).roundToInt() * size * DOT else value

    /** Hours above minutes. */
    private fun pile(x: Float, y: Float, wanted: Float, hours: String): List<Shape> {
        val size = fitting(wanted)
        // One row of dots stays free between the two.
        val half = if (design.font == FaceFont.DOTS) 4 * DOT * size else size * STACK
        val middle = snapped(x, size)
        val center = snapped(y, size)
        return two(0, middle, center - half, size, hours) + two(2, middle, center + half, size, minutes())
    }

    /** The time in one line. */
    private fun line(x: Float, y: Float, wanted: Float): List<Shape> {
        val size = fitting(wanted / design.font.wide)
        val label = Label(LabelValue.Time, snapped(x, size), snapped(y, size), size, opaque(ink), design.font)
        return if (design.digitLook == DigitLook.COLORFUL) single(label) else shadowed(label)
    }

    /** Four digits so large that they touch. */
    private fun quartet(): List<Shape> {
        val dotted = design.font == FaceFont.DOTS
        val size = fitting((if (arched) 90f else 98f) / (if (design.font == FaceFont.TALL) 1.1f else design.font.wide) * room * minOf(timeScale, 1f))
        val x = if (dotted) size * DOT * 3 else size * 0.245f
        val y = if (dotted) size * DOT * 4 else size * if (design.font == FaceFont.TALL) 0.41f else 0.36f
        val hours = opaque(ink)
        val colors = if (design.digitLook == DigitLook.COLORFUL) MANY.take(4) else listOf(hours, blend(ink, palette.dial, 0.18f), blend(palette.accent, palette.dial, 0.18f), accent)
        return listOf(-x to -y, x to -y, -x to y, x to y).flatMapIndexed { index, (dx, dy) -> shadowed(Label(LabelValue.Digit(index), dx, dy, size, colors[index], design.font)) }
    }

    /** The time and four values as lines of text, like on an old screen. */
    private fun lines(): List<Layer> {
        val german = Locale.getDefault().language == "de"
        val soft = blend(palette.dial, ink, 0.55f)
        fun name(info: Info) = when (info) {
            Info.NONE -> ""
            Info.DATE -> if (german) "TAG" else "DAY"
            Info.MONTH -> if (german) "DATUM" else "DATE"
            Info.BATTERY -> if (german) "AKKU" else "POWER"
            Info.STEPS -> if (german) "SCHRITTE" else "STEPS"
            Info.TEMPERATURE -> "TEMP"
            Info.WEATHER -> if (german) "WETTER" else "WEATHER"
            Info.SECONDS -> if (german) "SEKUNDE" else "SECOND"
            Info.TIME -> if (german) "UHR" else "CLOCK"
        }
        val shown = design.infos.filter { it != Info.NONE }
        val step = 18f
        val top = -step * shown.size / 2
        fun row(index: Int) = top + index * step
        val shift = -10f
        val time = still(
            Label(LabelValue.Fixed(if (german) "ZEIT" else "TIME"), shift - 4f, row(0), 7.5f, soft, text, Side.END),
            Label(LabelValue.Time, shift + 4f, row(0), 17f / design.font.wide, opaque(ink), design.font, Side.START),
        )
        return listOf(time) + shown.flatMapIndexed { index, info ->
            written(info, shift + 4f, row(index + 1), 11.5f, accent, side = Side.START) + still(Label(LabelValue.Fixed(name(info)), shift - 4f, row(index + 1), 7.5f, soft, text, Side.END))
        } + still(Box(shift + 8f, row(shown.size + 1) - 2f, 8f, 2.4f, 0.6f, accent))
    }

    /** Small seconds beside the time on a panel. */
    private val besideSize = minOf(20f / design.font.wide, 22f / (design.font.run * 0.47f))

    /** Digits on a lit panel, with a value in each corner of it. */
    private fun panel(): List<Layer> {
        val glass = opaque(ink)
        val dark = opaque(palette.dial)
        val digits = seconds == Seconds.DIGITS
        val size = minOf((if (digits) 40f else 47f) / design.font.wide, (if (digits) 105f else 138f) / design.font.run)
        val x = if (digits) -11f else 0f
        val unlit = if (design.font == FaceFont.SEGMENTS) listOf(Label(UNLIT, x, 0f, size, blend(ink, palette.dial, 0.09f), design.font)) else emptyList()
        val corners = listOf(Triple(-63f, -26f, Side.START), Triple(63f, -26f, Side.END), Triple(-63f, 26f, Side.START), Triple(63f, 26f, Side.END))
        // Without marks around it the panel gets a frame, like the glass of such watches.
        val framed = if (design.markers == Markers.NONE) listOf(Box(0f, 0f, 163f, 91f, 14f, accent), Box(0f, 0f, 160f, 88f, 12.5f, dark)) else emptyList()
        val frame = still(
            *framed.toTypedArray(), Box(0f, 0f, 146f, 74f, 8f, glass), *unlit.toTypedArray(), Label(LabelValue.Time, x, 0f, size, dark, design.font),
            *(if (digits) arrayOf<Shape>(Label(LabelValue.Seconds, 55f, 6f, besideSize, dark, design.font)) else emptyArray()),
        )
        if (design.infoStyle == InfoStyle.NONE) return listOf(frame)
        return listOf(frame) + corners.zip(design.infos).flatMap { (corner, info) -> written(info, corner.first, corner.second, 8.5f, dark, side = corner.third) }
    }

    /** A small time in the middle, with room for a ring around it. */
    private fun hub(): List<Layer> {
        val values = design.infoStyle != InfoStyle.NONE
        val soft = blend(palette.dial, ink, 0.7f)
        return listOf(still(Disc(0f, 0f, 38f, blend(palette.dial, ink, 0.09f)), Label(LabelValue.Time, 0f, 0f, 25f * timeScale / design.font.wide, opaque(ink), design.font))) +
            if (values) written(design.infos[0], 0f, -20f, 9.5f, soft) + written(design.infos[1], 0f, 20f, 9.5f, soft) else emptyList()
    }

    /** Two discs turn below a window at the top, the hours outside and the minutes inside. */
    private fun discs(): List<Layer> {
        val color = opaque(ink)
        val soft = blend(palette.dial, ink, 0.7f)
        val window = blend(palette.accent, palette.dial, 0.18f)
        val center = if (design.infoStyle == InfoStyle.NONE) emptyList() else written(design.infos[0], 0f, -8f, 11f, accent) + written(design.infos[1], 0f, 9f, 13f)
        return listOf(
            still(Ring(0f, 0f, 48f, 23f, blend(palette.dial, ink, 0.12f))),
            Layer(Turn.HOUR_STEP, List(12) { Curved(LabelValue.Fixed("${if (it == 0) 12 else it}"), 68f, it * 30f, 18f / max(design.font.wide, 1f), color, design.font) }, back = true),
            Layer(Turn.MINUTE, List(12) { Curved(LabelValue.Fixed("${it * 5}".padStart(2, '0')), 43.5f, it * 30f, 12.5f / max(design.font.wide, 1f), soft, design.font) }, back = true),
            still(
                Box(0f, -68f, 42f, 66f, 6f, window), Label(LabelValue.Hours, 0f, -76f, 27f / design.font.wide, on(window), design.font),
                Label(LabelValue.Minutes, 0f, -50f, 23f / design.font.wide, on(window), design.font),
            ),
        ) + center
    }

    /** The hours on a small dial of their own. The hand of the minutes comes with the other hands. */
    private fun regulator(): List<Layer> = listOf(
        still(Disc(0f, REGULATOR_Y, 25f, opaque(palette.dial)), Ring(0f, REGULATOR_Y, 25f, 1f, opaque(ink)), *List(4) { index ->
            val (x, y) = point(15.5f, index * 90f)
            Label(LabelValue.Fixed("${if (index == 0) 12 else index * 3}"), x, REGULATOR_Y + y, 9f, opaque(ink), text)
        }.toTypedArray()),
        Layer(Turn.NONE, ticks(12, 22.6f, 3.4f, 0.07f, opaque(ink), trim = false), y = REGULATOR_Y),
    )

    /** The time on a wide panel, above it a small clock with hands and a second panel with two values. */
    private fun instrument(): List<Layer> {
        val glass = opaque(ink)
        val dark = opaque(palette.dial)
        val digits = seconds == Seconds.DIGITS
        val size = minOf((if (digits) 39f else 44f) / design.font.wide, (if (digits) 104f else 138f) / design.font.run)
        val x = if (digits) -13f else 0f
        val unlit = if (design.font == FaceFont.SEGMENTS) listOf(Label(UNLIT, x, 27f, size, blend(ink, palette.dial, 0.09f), design.font)) else emptyList()
        val values = written(design.infos[0], 31f, -42f, 12f, dark) + written(design.infos[1], 31f, -24f, 12f, dark)
        fun clock(turn: Turn, width: Float, long: Float) = Layer(turn, listOf(Bar(width, -3f, long, 0.8f, dark)), x = CLOCK_X, y = CLOCK_Y)
        return listOf(
            still(
                Box(0f, 27f, 149f, 47f, 9f, accent), Box(0f, 27f, 146.4f, 44.4f, 7.8f, glass), *unlit.toTypedArray(), Label(LabelValue.Time, x, 27f, size, dark, design.font),
                *(if (digits) arrayOf<Shape>(Label(LabelValue.Seconds, 55f, 32f, besideSize, dark, design.font)) else emptyArray()),
                Disc(CLOCK_X, CLOCK_Y, 28.6f, accent), Disc(CLOCK_X, CLOCK_Y, 27.2f, glass), Box(31f, -33f, 57f, 43f, 9f, accent), Box(31f, -33f, 54.4f, 40.4f, 7.8f, glass),
            ),
            Layer(Turn.NONE, ticks(60, 24.4f, 1.6f, 0.2f, blend(ink, palette.dial, 0.6f), trim = false) + ticks(12, 23.4f, 3.8f, 0.12f, dark, trim = false), x = CLOCK_X, y = CLOCK_Y),
            clock(Turn.HOUR, 3f, 12f), clock(Turn.MINUTE, 2f, 19f), still(Disc(CLOCK_X, CLOCK_Y, 2.4f, dark)),
        ) + values
    }

    /** The values of a display around its time, in the style of the look. */
    private fun values(vararg places: Triple<Float, Float, Float>): List<Layer> = when {
        design.infoStyle == InfoStyle.NONE -> emptyList()
        rimmed -> PLACES.zip(design.infos).flatMap { (place, info) -> if (rims) rimLine(place, info) else arc(place, info) }
        else -> places.zip(design.infos).flatMap { (place, info) ->
            val (x, y, r) = place
            if (design.infoStyle == InfoStyle.TEXT) written(info, x * room, y * room, r * 0.62f) else rounded(info, x * room, y * room, r * room)
        }
    }

    /** Every column is a digit, and its lights stand for 8, 4, 2 and 1 from top to bottom. */
    private fun bits(): List<Layer> {
        val places = if (seconds == Seconds.DIGITS && !atRest) 6 else 4
        val across = (if (places == 6) 19f else 25f) * room
        val down = 19f * room
        val r = (if (places == 6) 6.6f else 7.6f) * room
        // Hours never need the light for 8 in front, and minutes only three.
        val most = listOf(2, 8, 4, 8, 4, 8)
        val lights = (0 until places).flatMap { place -> listOf(8, 4, 2, 1).mapIndexed { row, value -> Triple(place, row, value) } }.filter { (place, _, value) -> value <= most[place] }
        fun x(place: Int) = (place - (places - 1) / 2f) * across + (place / 2 - (places / 2 - 1) / 2f) * 7f * room
        fun y(row: Int) = (row - 1.5f) * down
        return listOf(still(*lights.map { (place, row, _) -> Disc(x(place), y(row), r, blend(palette.dial, ink, 0.13f)) }.toTypedArray())) +
            lights.map { (place, row, value) -> Layer(Turn.NONE, listOf(Disc(x(place), y(row), r, blend(ink, palette.accent, 0.25f + row * 0.25f))), shown = Shown.Bit(place, value)) } +
            if (design.infoStyle == InfoStyle.NONE || rimmed) values() else written(design.infos[0], 0f, -62f * room, 12f) + written(design.infos[1], -24f * room, 60f * room, 12f) + written(design.infos[2], 24f * room, 60f * room, 12f)
    }

    /** The minutes stand one step to the right below the hours. Two corners stay free for values. */
    private fun step(): List<Layer> {
        val size = fitting(minOf(57f / design.font.wide, 160f / design.font.run) * minOf(timeScale, 1.08f) * room)
        val x = snapped(27f * room, size)
        val y = snapped(24f * room, size)
        return listOf(still(*two(0, -x, -y, size, opaque(ink)).toTypedArray(), *two(2, x, y, size, accent).toTypedArray())) + values(Triple(42f, -42f, 20f), Triple(-42f, 42f, 20f))
    }

    /** Four digits that reach from edge to edge. */
    private fun banner(): List<Layer> {
        val free = design.infoStyle == InfoStyle.NONE || rimmed
        val size = fitting(minOf(80f, 176f / design.font.run) * minOf(timeScale, 1f) * room)
        val x = snapped(size * design.font.run * 0.245f, size)
        val y = if (free) 0f else snapped(-22f * room, size)
        return listOf(still(*two(0, -x, y, size, opaque(ink)).toTypedArray(), *two(2, x, y, size, accent).toTypedArray())) + values(Triple(-46f, 36f, 19f), Triple(0f, 48f, 19f), Triple(46f, 36f, 19f))
    }

    /** The time in the middle, with two values above it and two below. */
    private fun cards(): List<Layer> {
        val wanted = minOf(46f * design.font.wide, 134f * design.font.wide / design.font.run) * minOf(timeScale, 1.08f) * room
        return listOf(still(*line(0f, 0f, wanted).toTypedArray())) + values(Triple(-22.5f, -47f, 20.5f), Triple(22.5f, -47f, 20.5f), Triple(-22.5f, 47f, 20.5f), Triple(22.5f, 47f, 20.5f))
    }

    /** The time follows the upper half of the rim. */
    private fun arch(): List<Layer> {
        val size = minOf(38f / design.font.wide, 108f / design.font.run) * minOf(timeScale, 1.05f) * room
        return listOf(still(Curved(LabelValue.Clock, 56f * room, 0f, size, opaque(ink), design.font))) + values(Triple(-27f, 4f, 21f), Triple(27f, 4f, 21f), Triple(0f, 49f, 21f))
    }

    /** Two digits of the time: the hours from [first] 0, the minutes from 2. */
    private fun two(first: Int, x: Float, y: Float, size: Float, color: String): List<Shape> {
        if (design.digitLook != DigitLook.COLORFUL) return shadowed(Label(if (first == 0) LabelValue.Hours else LabelValue.Minutes, x, y, size, color, design.font))
        val half = if (design.font == FaceFont.DOTS) size * DOT * 3 else size * 0.3f * design.font.wide
        return listOf(-half, half).mapIndexed { index, dx -> Label(LabelValue.Digit(first + index), x + dx, y, size, MANY[first + index], design.font) }
    }

    private val shadowColor get() = blend(palette.dial, palette.accent, 0.42f)

    private fun shadowed(label: Label): List<Shape> =
        when (design.digitLook) {
            DigitLook.PLAIN, DigitLook.COLORFUL -> listOf(label)
            DigitLook.SHADOW -> listOf(label.copy(x = label.x + label.size * 0.055f, y = label.y + label.size * 0.045f, color = shadowColor), label)
            DigitLook.GLOW -> listOf(label.copy(halo = Halo(if (darkDial) accent else blend(palette.dial, palette.accent, 0.5f), label.size * 0.08f, soft = true)))
            DigitLook.CONTOUR -> listOf(label.copy(color = opaque(palette.dial), halo = Halo(label.color, label.size * 0.026f, soft = false)))
            // Thin lines in the colour of the dial lie across the digits.
            DigitLook.SLATS -> {
                val wide = label.size * label.font.run * when (label.value) {
                    LabelValue.Time -> 1.04f
                    is LabelValue.Digit -> 0.26f
                    else -> 0.5f
                }
                listOf(label) + List(9) { index -> (index - 4) * label.size * 0.093f }.map { Line(label.x - wide / 2, label.y + it, label.x + wide / 2, label.y + it, label.size * 0.026f, opaque(palette.dial)) }
            }
        }

    /** On a coloured half of the dial the minutes take the one of both colours that stands out. */
    private fun minutes(): String =
        if (design.surface == Surface.TERRAIN && bold) opaque(if (Colors.contrast(palette.accent, palette.ink) > Colors.contrast(palette.accent, palette.dial)) palette.ink else palette.dial) else accent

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
            Markers.LUME -> ticks(60, 89f, 4f, 0.08f, soft) + ticks(12, 78f, 12f, 0.13f, full).filterIndexed { index, _ -> index in setOf(3, 6, 9) } +
                List(12) { it }.filter { it % 3 != 0 }.map { hour ->
                    // Numerals push them out to the edge.
                    val (x, y) = point((if (hasNumeral(hour)) 86f else 78f) * room, hour * 30f)
                    Disc(x, y, (if (hasNumeral(hour)) 3f else 5.25f) * room, full)
                } + (if (isField(0) || hasNumeral(0)) emptyList() else listOf(Sign("wm_triangle", 0f, -77f * room, 16f * room, full)))
            // Bright strokes with a dark line in them look raised.
            Markers.APPLIED -> ticks(60, 89f, 4f, 0.07f, soft) + ticks(12, 78f, 16f, 0.115f, full) + ticks(12, 78f, 12f, 0.03f, blend(palette.dial, color, 0.45f)) + double(78f * room, 8f * room, full)
            Markers.SECTOR -> listOf(Ring(0f, 0f, 56f * room, 0.9f, full), Ring(0f, 0f, 84f * room, 0.9f, full)) + ticks(60, 87f, 6f, 0.08f, soft) + ticks(12, 71f, 30f, 0.026f, full)
            Markers.QUARTERS -> ticks(4, 79f, 24f, 0.022f, full) + dots(12, 86f * room, 4f, full).filterIndexed { index, _ -> index % 3 != 0 }
            Markers.DENSE -> ticks(120, 87f, 7f, 0.16f, soft) + ticks(12, 84f, 13f, 0.03f, full)
            Markers.NONE -> emptyList()
        }
    }

    /** A second stroke beside the one at twelve. */
    private fun double(r: Float, half: Float, color: String): List<Shape> =
        if (isField(0)) emptyList() else listOf(-3.4f, 3.4f).map { Line(it, -r - half, it, -max(r - half, if (hasNumeral(0)) numeralEdge else 0f), 1.8f, color) }

    /** Strokes of [length] around the radius [r], each filling [part] of its step. */
    private fun ticks(count: Int, radius: Float, long: Float, part: Float, color: String, trim: Boolean = true, cut: Boolean = true): List<Shape> = List(count) { index ->
        val r = if (trim) radius * room else radius
        val length = if (trim) long * room else long
        val angle = index * 360f / count
        val hour = if (trim && cut && index * 12 % count == 0) index * 12 / count else -1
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
            return Label(LabelValue.Fixed(text), x, y, size * numeralScale * room, color, if (text.first().isDigit()) design.font else letters)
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
            Numerals.EVEN -> if (hour % 2 == 0) listOf(at("$twelve", 66f, 19f)) else {
                val (x1, y1) = point(57f * room, hour * 30f)
                val (x2, y2) = point(77f * room, hour * 30f)
                listOf(Line(x1, y1, x2, y2, 1.7f, color))
            }
            // Their feet point to the centre.
            Numerals.RADIAL -> listOf(Curved(LabelValue.Fixed("$twelve"), (60f - (numeralScale - 1) * 10) * room, hour * 30f, 18f * numeralScale * room, color, design.font))
            Numerals.CALIFORNIA -> when (hour) {
                0 -> listOf(Sign("wm_triangle", 0f, -66f * room, 14f * numeralScale * room, color))
                3, 6, 9 -> {
                    val (x1, y1) = point(58f * room, hour * 30f)
                    val (x2, y2) = point(74f * room, hour * 30f)
                    listOf(Line(x1, y1, x2, y2, 5f * numeralScale * room, color))
                }
                10, 11, 1, 2 -> listOf(at(ROMAN[hour], 66f, 16f))
                else -> listOf(at("$twelve", 66f, 18f))
            }
            Numerals.ROMAN_EDGE -> listOf(Curved(LabelValue.Fixed(ROMAN[hour]), (78f - (numeralScale - 1) * 8) * room, hour * 30f, 12f * numeralScale * room, color, letters))
            Numerals.NONE -> emptyList()
        }
    }

    private val numeralScale get() = when (design.numeralSize) {
        Scale.SMALL -> 0.8f
        Scale.NORMAL -> 1f
        Scale.LARGE -> 1.2f
    }

    private fun isField(hour: Int) = taken.any { it.hour == hour }

    private fun hasNumeral(hour: Int): Boolean = analog && !ringed && hour >= 0 && !isField(hour) && !(hour == 6 && seconds == Seconds.SMALL_DIAL) && when (design.numerals) {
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
        Numerals.ROMAN_EDGE -> 90f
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
            DateStyle.TEXT -> listOf(Label(LabelValue.WeekdayAndDay, 0f, y, 11.5f, opaque(ink), letters))
            DateStyle.LARGE -> listOf(Label(LabelValue.Day, 0f, y, 28f, opaque(ink), font))
            else -> window(0f, y)
        }
    }

    /** Inside of a wide ring everything is a little smaller. */
    private val inner = if (bezel == Bezel.NONE) 1f else 0.82f

    private fun digits(): List<Shape> {
        val sides = Field.LEFT in taken || Field.RIGHT in taken
        val ends = Field.TOP in taken || Field.BOTTOM in taken
        val color = opaque(ink)
        return when (display) {
            Display.ANALOG -> if (seconds == Seconds.DIGITS) listOf(Label(LabelValue.Seconds, 0f, if (crowded) 38f else 46f, 15f, accent, design.font)) else emptyList()
            Display.DIGITAL -> {
                val small = seconds == Seconds.DIGITS
                val at = design.timeAt
                val room = if (at != TimePlace.MIDDLE) 42f else if (sides) minOf(20f, sideRoom * 0.75f) else if (ringed) 24f else if (design.surface == Surface.DAYLIGHT) 34f else if (small) 42f else 50f
                val free = at != TimePlace.MIDDLE || (!sides && !ringed)
                // Aside the dial is narrower, and digits beside the time need their room.
                val full0 = room * if (at != TimePlace.MIDDLE) minOf(timeScale, 1.08f) * inner else (if (free && !small) timeScale else minOf(timeScale, 1f)) * if (sides) 1f else inner
                val y = if (moonLow) -48f else if (at == TimePlace.TOP) -40f * inner else if (at == TimePlace.BOTTOM) 40f * inner else if (small && sides) -4f else 0f
                // Beside the time there is only room for the seconds as long as no field sits there.
                val beside = small && !sides && at == TimePlace.MIDDLE
                // Wide digits stay on the dial and clear of the seconds.
                val wanted = minOf(full0, (if (beside) 104f else 158f) * inner * design.font.wide / design.font.run)
                val time = line(if (beside) -9f else 0f, y, if (moonLow) minOf(wanted, 32f * design.font.wide) else wanted)
                val size = wanted / design.font.wide
                time + listOfNotNull(
                    if (!small || moonLow) null
                    else if (beside) Label(LabelValue.Seconds, 60f, size * 0.17f, size * 0.42f, accent, design.font)
                    else if (at != TimePlace.MIDDLE) Label(LabelValue.Seconds, 0f, y * 0.25f, 15f, accent, design.font)
                    else Label(LabelValue.Seconds, 0f, 12f, 11f, accent, design.font),
                )
            }
            Display.STACKED -> {
                val at = design.timeAt
                val size = if (at != TimePlace.MIDDLE) (if (at == TimePlace.TOP || at == TimePlace.BOTTOM) 45f else 41f) * timeScale / max(design.font.wide, 0.9f) * inner else if (ringed) 31f * minOf(timeScale, 1f)
                    else minOf(if (ends) 34f else if (sides) 50f else 70f, if (sides) sideRoom * 1.45f else 70f * inner) * if (ends || sides) minOf(timeScale, 1f) else timeScale
                val x = (if (at == TimePlace.LEFT) -42f else if (at == TimePlace.RIGHT) 42f else 0f) * inner
                val y = (if (at == TimePlace.TOP) -31f else if (at == TimePlace.BOTTOM) 31f else 0f) * inner
                pile(x, y, size, if (design.surface == Surface.TERRAIN && bold) accent else color) + if (seconds == Seconds.DIGITS && !sides)
                    listOf(Label(LabelValue.Seconds, x + (size * 0.62f + 14f) * if (at == TimePlace.RIGHT) -1 else 1, y + size * (STACK + 0.12f), size * 0.27f, color, design.font)) else emptyList()
            }
            // Digits of a liquid crystal display lie on its glass.
            Display.BOTH -> if (design.font != FaceFont.SEGMENTS) smallTime(accent) else smallTimeY?.let { y ->
                listOf(Box(0f, y, 55f * timeScale, 22f * timeScale, 4.5f, opaque(ink)), Label(UNLIT, 0f, y, 17f * timeScale, blend(ink, palette.dial, 0.09f), design.font)) + smallTime(opaque(palette.dial))
            }.orEmpty()
            else -> emptyList()
        }
    }

    /** The digits of a dial that has hands as well. */
    private fun smallTime(color: String): List<Shape> {
        val y = smallTimeY ?: return emptyList()
        val size = fitting(17f * timeScale)
        return listOf(Label(LabelValue.Time, 0f, snapped(y, size), size, color, design.font))
    }

    /** The time in one line, with each digit in its colour. */
    private fun single(time: Label): List<Shape> {
        val dotted = time.font == FaceFont.DOTS
        val width = if (dotted) time.size * DOT * 6 else time.size * 0.58f * time.font.wide
        return (if (dotted) listOf(-10 / 6f, -4 / 6f, 4 / 6f, 10 / 6f) else listOf(-1.75f, -0.75f, 0.75f, 1.75f)).mapIndexed { index, step -> time.copy(value = LabelValue.Digit(index), x = time.x + step * width, color = MANY[index]) } +
            time.copy(value = COLON)
    }

    // ---- hands ----

    private fun hands(): List<Layer> = buildList {
        if (analog) addAll(pair(design.hands, handColor, outline = null).map(::gliding))
        if (display == Display.REGULATOR) {
            add(gliding(pair(design.hands, handColor, outline = null)[1]))
            add(regulatorHour(handColor))
        }
        when (seconds) {
            Seconds.HAND -> if (analog) {
                add(Layer(smooth, listOf(Bar(1.6f, -22f, 82f, 0.8f, accent))))
                add(still(Disc(0f, 0f, 4.6f, accent)))
            }
            Seconds.LOOP -> if (analog) {
                add(Layer(smooth, listOf(Bar(1.4f, -20f, 56f, 0.7f, accent), Ring(0f, -62f, 6f, 2f, accent), Bar(1.4f, 68f, 84f, 0.7f, accent))))
                add(still(Disc(0f, 0f, 4.6f, accent)))
            }
            Seconds.RING -> add(still(RimArc(secondsR, 3f, accent, smooth)))
            Seconds.SEGMENTS -> add(still(RimArc(secondsR - 1f, 4f, tint(ink, 0x26), Turn.FULL), RimArc(secondsR - 1f, 4f, accent, smooth), *List(12) { index ->
                val (x1, y1) = point(secondsR - 5.5f, index * 30f)
                val (x2, y2) = point(secondsR + if (bezel == Bezel.NONE) 4.5f else 1.6f, index * 30f)
                Line(x1, y1, x2, y2, 4.5f, opaque(palette.dial))
            }.toTypedArray()))
            Seconds.DOT -> add(Layer(smooth, listOf(Disc(0f, if (bezel != Bezel.NONE) 2.5f - secondsR else if (design.rim == Rim.NONE) -89f else -90f, 4f, if (design.rim == Rim.NONE) accent else opaque(ink)))))
            Seconds.SMALL_DIAL -> add(Layer(smooth, listOf(Bar(1.8f, -4f, 14f, 0.9f, accent)), y = SMALL_Y))
            // A hand that draws a fan of light behind it.
            Seconds.BEAM -> add(Layer(smooth, List(6) { Slice(if (bezel == Bezel.NONE) 100f else 78f, 300f + it * 10f, 360f, tint(palette.accent, 0x14)) } + Bar(1.2f, 0f, if (bezel == Bezel.NONE) 94f else 76f, 0.6f, accent)))
            Seconds.DIGITS, Seconds.NONE -> Unit
        }
        if (display == Display.REGULATOR) add(still(Disc(0f, 0f, 3.6f, handColor), Disc(0f, REGULATOR_Y, 2.6f, handColor)))
        if (analog && seconds != Seconds.HAND && seconds != Seconds.LOOP) add(still(Disc(0f, 0f, 3.6f, handColor)))
    }

    private fun regulatorHour(color: String) = Layer(if (design.glide) Turn.HOUR_SMOOTH else Turn.HOUR, listOf(Bar(2.8f, -4f, 13f, 1.4f, color)), y = REGULATOR_Y)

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
            is Disc -> shape.copy(y = -long(-shape.y), r = shape.r * handWidth)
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
            Hands.LEAF -> picture(PictureHand.LEAF_HOUR, PictureHand.LEAF_MINUTE)
            Hands.SYRINGE -> picture(PictureHand.SYRINGE_HOUR, PictureHand.SYRINGE_MINUTE)
            Hands.BROAD -> bars(Bar(4.6f, -8f, 42f, 1.4f, color, outline), Bar(8.4f, 10f, 76f, 2f, if (outline == null) accent else color, outline)).let { (hour, minute) ->
                listOf(hour, minute.copy(shapes = minute.shapes + Bar(2.4f, -10f, 11f, 1f, color)))
            }
            // A bright core in a contour, on a thin neck.
            Hands.CAPSULE -> bars(Bar(10f, 13f, 48f, 5f, color, outline), Bar(9f, 13f, 78f, 4.5f, color, outline)).let { (hour, minute) ->
                fun filled(layer: Layer, width: Float, to: Float) = layer.copy(shapes = listOf(Bar(2.4f, 0f, 14f, 1f, color)) + layer.shapes + listOfNotNull(Bar(width, 14.8f, to, width / 2, accent).takeIf { outline == null }))
                listOf(filled(hour, 6.6f, 46.2f), filled(minute, 5.6f, 76.2f))
            }
            // Hour and minute as two moons on their rounds.
            Hands.ORBIT -> if (outline != null) thin(color) else listOf(
                Layer(Turn.HOUR, listOf(Ring(0f, 0f, 38f * handLength, 1f / handWidth, tint(ink, 0x40)), Disc(0f, -38f, 9f, color))),
                Layer(Turn.MINUTE, listOf(Ring(0f, 0f, 66f * handLength, 1f / handWidth, tint(ink, 0x40)), Disc(0f, -66f, 6f, accent))),
            )
            Hands.INLAID -> bars(Bar(8.4f, 6f, 46f, 4.2f, color, outline), Bar(6.8f, 6f, 76f, 3.4f, color, outline)).let { (hour, minute) ->
                fun filled(layer: Layer, width: Float, to: Float) = layer.copy(shapes = layer.shapes + listOfNotNull(Bar(2f, -8f, 7f, 1f, color), Bar(width, 9f, to, width / 2, accent).takeIf { outline == null }))
                listOf(filled(hour, 4.2f, 43f), filled(minute, 3f, 73.4f))
            }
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

    /** Black with little on it: well below the 15 percent of lit pixels that Google Play allows. */
    private fun alwaysOn(): List<Layer> = buildList {
        val grey = "#ff8b918f"
        val white = "#ffe4e7e6"
        if (display == Display.REGULATOR) {
            if (design.alwaysOn == AlwaysOn.OUTLINE || design.alwaysOn == AlwaysOn.MARKERS) add(Layer(Turn.NONE, marks(design.markers, "#8b918f")))
            add(still(Ring(0f, REGULATOR_Y, 25f, 0.8f, grey)))
            val color = if (design.alwaysOn == AlwaysOn.COLOR) opaque(nightAccent) else white
            add(thin(color)[1])
            add(regulatorHour(color))
        } else if (!analog) {
            addAll(restingDigits())
        } else if (design.alwaysOn == AlwaysOn.DIGITAL) {
            val sides = Field.LEFT in taken || Field.RIGHT in taken
            add(still(Label(LabelValue.Time, 0f, 0f, (if (sides) minOf(20f, sideRoom * 0.75f) else 46f) / design.font.wide, white, design.font)))
        } else {
            val color = if (design.alwaysOn == AlwaysOn.COLOR) opaque(nightAccent) else white
            when (design.alwaysOn) {
                AlwaysOn.NUMERALS -> add(Layer(Turn.NONE, numerals(design.numerals, "#ffa9afad")))
                AlwaysOn.COLOR -> add(Layer(Turn.NONE, dots(12, 86f, 5f, color)))
                AlwaysOn.HANDS, AlwaysOn.DIGITAL -> Unit
                // The marks of the look itself, in grey.
                AlwaysOn.MARKERS, AlwaysOn.OUTLINE -> if (!ringed && !(dayRing && !dayRingInside)) add(Layer(Turn.NONE, marks(design.markers, "#8b918f")))
            }
            if (display == Display.BOTH) add(Layer(Turn.NONE, smallTime(grey)))
            addAll(if (design.alwaysOn == AlwaysOn.OUTLINE || design.alwaysOn == AlwaysOn.COLOR) pair(design.hands, color, outline = 1.6f) else thin(color))
        }
    }.filter { it.shapes.isNotEmpty() }

    /** Makes the digits smaller around their middle until they light up few enough pixels. Dark pixels count like bright ones. */
    private fun few(layers: List<Layer>): List<Layer> {
        fun digits(value: LabelValue) = when (value) {
            LabelValue.Time -> 4
            LabelValue.Hours, LabelValue.Minutes -> 2
            is LabelValue.Digit -> 1
            else -> 0
        }
        fun letters(size: Float, font: FaceFont) = (size * size * font.ink).toDouble()
        val (time, rest) = layers.flatMap { it.shapes }.partition { it is Label && digits(it.value) > 0 }.let { (some, others) -> some.filterIsInstance<Label>() to others }
        val lit = time.sumOf { letters(it.size, it.font) * digits(it.value) / 4 }
        // Lines and values take their share before the time does.
        val other = rest.sumOf { shape ->
            when (shape) {
                is RimArc -> shape.sweep * PI / 180 * shape.r * shape.width
                is Disc -> PI * shape.r * shape.r
                is Sign -> 0.35 * shape.size * shape.size
                is Label -> letters(shape.size, shape.font)
                is Curved -> letters(shape.size, shape.font)
                else -> 0.0
            }
        }
        val screen = PI * Scene.RADIUS * Scene.RADIUS
        val most = minOf(LIT * screen, WHOLE * screen - other).coerceAtLeast(0.03 * screen)
        if (lit <= most) return layers
        val part = sqrt(most / lit).toFloat()
        val x = time.map { it.x }.average().toFloat()
        val y = time.map { it.y }.average().toFloat()
        return layers.map { layer ->
            layer.copy(shapes = layer.shapes.map { if (it is Label && (digits(it.value) > 0 || it.value == COLON)) it.copy(x = x + (it.x - x) * part, y = y + (it.y - y) * part, size = it.size * part) else it })
        }
    }

    /** The digits in their place and font, only darker and without anything that fills the dial. */
    private fun restingDigits(): List<Layer> {
        atRest = true
        // Of the discs only what stands in the window stays.
        val digits = if (display.ownsDial) ownDial().filter { !it.back } else listOf(Layer(Turn.NONE, digits()))
        val whole = design.alwaysOn == AlwaysOn.OUTLINE
        val layers = if (whole) listOf(Layer(Turn.NONE, rim().filter { it !is RimArc || it.end != Turn.FULL })) + around() + Layer(Turn.NONE, date()) + extra() + digits + infos() else digits
        val time = setOf(LabelValue.Hours, LabelValue.Minutes, LabelValue.Time)
        val shadow = if (design.digitLook == DigitLook.SHADOW) shadowColor else null
        return few(layers.map { layer ->
            layer.copy(shapes = layer.shapes.filter { shape ->
                when (shape) {
                    is Disc -> display == Display.BITS && (layer.shown as? Shown.Bit ?: Shown.Bit(0, 1)).place < 4
                    is Label -> shape.color != shadow && shape.value != LabelValue.Seconds && shape.value != UNLIT && (whole || shape.value in time || shape.value is LabelValue.Digit || shape.value == COLON)
                    // The hidden seconds would stand still, as the watch only wakes once a minute.
                    is Curved -> (whole || (display == Display.ARCH && shape.value == LabelValue.Clock)) && shape.value != LabelValue.Seconds
                    is RimArc -> whole && shape.end !in setOf(Turn.FULL, Turn.SECOND, Turn.SECOND_SMOOTH)
                    is Sign -> whole
                    else -> false
                }
            }.map { shape ->
                when (shape) {
                    // The lights that are out stay as small points, or nobody could count.
                    is Disc -> if (layer.shown == null) shape.copy(color = "#ff4a504d", r = 1.6f) else shape.copy(color = resting(shape.color), r = shape.r * 0.8f)
                    is Label -> shape.copy(color = resting(shape.halo?.takeIf { !it.soft }?.color ?: shape.color), halo = null)
                    is Curved -> shape.copy(color = resting(shape.color))
                    is RimArc -> shape.copy(color = resting(shape.color), width = shape.width * 0.6f)
                    is Sign -> shape.copy(color = "#ff8b918f")
                    else -> shape
                }
            })
        })
    }

    /** A colour of the look on black. What is dark on a light dial becomes light. */
    private fun resting(color: String): String {
        val plain = "#" + color.takeLast(6)
        val light = when {
            design.alwaysOn == AlwaysOn.COLOR -> nightAccent
            design.alwaysOn == AlwaysOn.HANDS || design.alwaysOn == AlwaysOn.DIGITAL -> "#e4e7e6"
            // The softened accent of the large digits goes with the accent.
            design.mode == Mode.LIGHT && (plain == palette.accent || color == blend(palette.accent, palette.dial, 0.18f)) -> nightAccent
            Colors.contrast(plain, "#000000") >= 4f -> plain
            else -> "#e4e7e6"
        }
        return blend("#000000", light, 0.78f)
    }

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

        /** Displays of their own that leave the rim free for values. */
        private val RIMMED = setOf(Display.SIDE, Display.BITS, Display.STEP, Display.BANNER, Display.CARDS, Display.ARCH)
        private const val REGULATOR_Y = -40f

        /** The small clock beside the panels. */
        private const val CLOCK_X = -35f
        private const val CLOCK_Y = -33f

        /** All segments of a display, behind the lit ones. */
        private val UNLIT = LabelValue.Fixed("88:88")
        private val COLON = LabelValue.Fixed(":")

        /** The letters that the font of dots has, see tools/drawn_fonts.py. */
        private val DOTTED = Regex("[A-Za-z0-9ÄÖÜäöüß %°/.,:'+-]*")

        /** The order of [Design.infos]. */
        private val PLACES = listOf(Field.TOP, Field.RIGHT, Field.BOTTOM, Field.LEFT)

        /** Radius of the sky on the dial, and its sun. */
        private const val SKY = 64f
        private const val SUN = "#fff2c968"

        /** Calm colours of the same brightness, which go with a light and a dark dial. */
        private val MANY = listOf("#ffc9788f", "#ff5f90c0", "#ffcf9f5c", "#ff8579bb", "#ff6fa58a", "#ffc8755a", "#ff5fa3a3", "#ff98a1ab")

        /** As x, y and radius in parts of the moon. */
        private val CRATERS = listOf(Triple(-0.34f, -0.38f, 0.19f), Triple(0.27f, -0.48f, 0.11f), Triple(0.42f, 0.04f, 0.23f), Triple(-0.1f, 0.32f, 0.15f), Triple(-0.52f, 0.12f, 0.09f), Triple(0.14f, 0.62f, 0.16f), Triple(0.62f, 0.5f, 0.08f))

        /** The part of the screen that the resting time may light up. Google Play allows 15 percent for everything together. */
        private const val LIT = 0.115
        private const val WHOLE = 0.14

        /** The distance of two dots of a digit at the size 1, see tools/drawn_fonts.py. */
        private const val DOT = 0.116f

        /** The distance of the dots of the surface: at least, where the picture just fills the dial, and beside other fonts. */
        private const val FINEST = 2 * Scene.RADIUS / 60
        private const val COARSE = 2 * Scene.RADIUS / 26
        private val TIME = setOf(LabelValue.Time, LabelValue.Hours, LabelValue.Minutes)

        /** Half the distance between stacked hours and minutes, for a size of 1. */
        private const val STACK = 0.44f
        private val ROMAN = listOf("XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI")
    }
}
