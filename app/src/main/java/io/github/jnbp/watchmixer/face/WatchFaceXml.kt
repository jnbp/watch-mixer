package io.github.jnbp.watchmixer.face

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Writes a [FaceSpec] as a Watch Face Format document (version 4).
 *
 * All looks sit in one watch face as options of one setting, so they can be switched on the watch
 * without the phone. Option 0, "Automatic", picks a look by weekday, hour, weather and battery. The watch evaluates
 * that itself, no app has to run for it.
 */
class WatchFaceXml(private val spec: FaceSpec, private val appId: String) {
    private val out = StringBuilder()
    private var depth = 0
    private val size = spec.fields.size

    /** The watch keeps the choice of the wearer under this name. */
    private val setting = if (spec.round == 0) LOOK else "${LOOK}_${spec.round}"

    private fun scaled(value: Int) = (value * size / DRAWN_FOR.toFloat()).roundToInt()

    /** The drawings of one look: for daytime and, if it changes at night, for the night. */
    private class Drawn(val design: Design, val day: Scene, val night: Scene?) {
        fun at(dark: Boolean) = if (dark && night != null) night else day
    }

    private val drawn = spec.looks.map { look ->
        fun scene(palette: Palette) = SceneBuilder(look.design, palette, spec.fields, look.dark.accent).build()
        when (look.design.mode) {
            Mode.LIGHT -> Drawn(look.design, scene(look.light), null)
            Mode.DARK -> Drawn(look.design, scene(look.dark), null)
            // On a black dial day and night are the same.
            Mode.DAY_NIGHT -> Drawn(look.design, scene(look.light), if (look.light == look.dark) null else scene(look.dark))
        }
    }

    /** Every field of any look has a slot of its own, and shows something only while one of its looks is on the dial. */
    private val slots = Fields.together(drawn.map { it.day.fields.sources }, spec.now).take(Fields.MOST)

    /** Draws the [content] of a field only for the looks it belongs to. */
    private fun onlyWhere(field: Field, source: FieldSource, content: () -> Unit) {
        val looks = drawn.indices.filter { drawn[it].day.fields.sources[field] == source }
        if (looks.size == drawn.size) return content()
        group("mine", size) {
            choose { way, look -> group("${way}_$look", size) { if (look in looks) content() } }
        }
    }

    fun write(): String {
        out.clear()
        out.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
        tag("WatchFace", "width" to SIZE, "height" to SIZE, "clipShape" to "CIRCLE") {
            tag("Metadata", "key" to "CLOCK_TYPE", "value" to if (spec.looks.first().design.display == Display.ANALOG) "ANALOG" else "DIGITAL")
            tag("Metadata", "key" to "PREVIEW_TIME", "value" to "10:08:32")
            tag("UserConfigurations") {
                tag("ListConfiguration", "id" to setting, "displayName" to "look", "defaultValue" to 0) {
                    tag("ListOption", "id" to 0, "displayName" to "look_auto")
                    spec.looks.forEachIndexed { index, look -> tag("ListOption", "id" to index + 1, "displayName" to look.label) }
                }
            }
            tag("Scene", "backgroundColor" to "#ff000000") {
                perLook("dial") { design, scene, opening -> if (!overFields(scene)) drawnDial(design, scene, opening) }
                // The uppermost takes a tap, so the fields of the first look come last.
                slots.reversed().forEach { (field, source) -> field(field, source) }
                perLook("hands", ::hands)
            }
        }
        return out.toString()
    }

    /** How the sheets of a look come onto the dial: right after a change at the full hour, or while the watch wakes up. */
    private enum class Opening { NOW, AWAKE }

    /** The same layer for every look, of which the watch shows the chosen one. */
    private fun perLook(layer: String, content: (Design, Scene, Opening?) -> Unit) {
        fun lookGroup(option: String, index: Int) {
            val look = drawn[index]
            fun scene(part: String, scene: Scene, opening: Opening?) = group("${layer}_${option}_${index}_$part") { content(look.design, scene, opening) }
            fun still(opening: Opening?) {
                if (look.night == null) return scene("all", look.day, opening)
                tag("Condition") {
                    tag("Expressions") { expression("night", "[HOUR_0_23] >= $NIGHT_FROM || [HOUR_0_23] < $NIGHT_TO") }
                    tag("Compare", "expression" to "night") { scene("night", look.night, opening) }
                    tag("Default") { scene("day", look.day, opening) }
                }
            }
            val usual = Opening.AWAKE.takeIf { spec.changeAlways && spec.change != Change.NONE }
            val switches = switches(option, index)
            if (switches.isEmpty()) return still(usual)
            tag("Condition") {
                tag("Expressions") {
                    switches.forEachIndexed { at, switch -> expression("now_$at", "${hour(switch)} && [MINUTE] == 0 && [SECOND] < ${ceil(spec.change.seconds).toInt()}") }
                    if (usual == null) expression("lately", "[MINUTE] < $LATELY && (" + switches.joinToString(" || ") { "(${hour(it)})" } + ")")
                }
                switches.forEachIndexed { at, switch ->
                    tag("Compare", "expression" to "now_$at") {
                        group("change_$at") {
                            if (layer == "dial") leaving(drawn[switch.before].design, drawn[switch.before].at(switch.beforeAtNight))
                            scene("new", look.at(switch.night), Opening.NOW)
                        }
                    }
                }
                // Most changes happen while the watch rests, so the first looks at it get to see the new one unfold.
                if (usual == null) tag("Compare", "expression" to "lately") { still(Opening.AWAKE) }
                tag("Default") { still(usual) }
            }
        }
        choose(::lookGroup)
    }

    private fun hour(switch: Switch) =
        "[HOUR_0_23] == ${switch.hour}" + if (switch.days.size == 7) "" else " && (" + switch.days.joinToString(" || ") { "[DAY_OF_WEEK] == $it" } + ")"

    /** When the look at [index] comes onto the dial by way of [option], by itself and at a time that is known. */
    private fun switches(option: String, index: Int): List<Switch> = when {
        spec.change == Change.NONE -> emptyList()
        option in PLANNED -> planned.filter { it.first == option }.map { it.second }
        else -> changes { _, _ -> option to index }.map { it.second }
    }

    private val planned by lazy {
        val plan = spec.schedule ?: return@lazy emptyList()
        changes { day, hour ->
            if (day == 1 || day == 7) "weekend" to plan.weekend else if (hour >= plan.workFrom && hour < plan.workTo) "work" to plan.work else "otherwise" to plan.otherwise
        }
    }

    /** Goes through a whole week hour by hour and finds where the picture on the dial becomes another one. */
    private fun changes(look: (Int, Int) -> Pair<String, Int>): List<Pair<String, Switch>> {
        fun dark(look: Int, hour: Int) = drawn[look].night != null && (hour >= NIGHT_FROM || hour < NIGHT_TO)
        return (1..7).flatMap { day ->
            (0..23).mapNotNull { hour ->
                val (way, now) = look(day, hour)
                val earlier = (hour + 23) % 24
                val before = look(if (hour > 0) day else (day + 5) % 7 + 1, earlier).second
                if (before == now && dark(before, earlier) == dark(now, hour)) null
                else way to Switch(hour, listOf(day), before, dark(before, earlier), now, dark(now, hour))
            }
        }.groupBy { (way, switch) -> way to switch.copy(days = emptyList()) }.map { (key, some) -> key.first to key.second.copy(days = some.flatMap { it.second.days }) }
    }

    /** The look that gives way. All of it lies below the new one. */
    private fun leaving(design: Design, scene: Scene) = group("leaving") {
        ambientAlpha(0)
        if (spec.change.backdrop) backdrop(null)
        sheets(design, scene).forEach { (sheet, draw) ->
            group("old_${sheet.name.lowercase()}") {
                moves(spec.change.old(sheet), Opening.NOW)
                draw()
            }
        }
    }

    private fun backdrop(opening: Opening?) = tag("PartDraw", "x" to 0, "y" to 0, "width" to SIZE, "height" to SIZE) {
        if (opening == Opening.AWAKE) moves(listOf(Move(Target.ALPHA, 0f, 1f, 0f, 0.3f, Ease.LINEAR)), opening)
        tag("Rectangle", "x" to 0, "y" to 0, "width" to SIZE, "height" to SIZE) { tag("Fill", "color" to Change.BACKDROP) }
    }

    /** What lies on the sheets of a look, with what draws it. */
    private fun sheets(design: Design, scene: Scene): List<Pair<Sheet, () -> Unit>> = listOf(
        Sheet.GROUND to {
            // Every surface covers the whole dial, or the look below would show through.
            tag("PartDraw", "x" to 0, "y" to 0, "width" to SIZE, "height" to SIZE) {
                tag("Ellipse", "x" to 0, "y" to 0, "width" to SIZE, "height" to SIZE) { tag("Fill", "color" to scene.background) }
            }
            floating(design, "ground_shifted", -4) { layers(scene.dial.take(ground(design, scene))) }
        },
        Sheet.MARKS to { floating(design, "dial_shifted", 1) { layers(scene.dial.drop(ground(design, scene))) } },
        Sheet.HANDS to { layers(scene.hands) },
    )

    /** With depth the sheets shift against each other, on top of the movement of the change. */
    private fun floating(design: Design, name: String, shift: Int, content: () -> Unit) = if (!design.depth) content() else group(name) {
        gyro(shift)
        content()
    }

    /** Digits and marks float above the surface, unless they stand exactly on its dots. */
    private fun ground(design: Design, scene: Scene) = if (design.font == FaceFont.DOTS && design.surface == Surface.MATRIX) scene.dial.size else scene.ground

    /** Moves the element around it, either by the clock or along with the watch that wakes up. */
    private fun moves(moves: List<Move>, opening: Opening) = moves.forEach { move ->
        val unit = when (move.target) {
            Target.X, Target.Y -> SIZE.toFloat()
            Target.ALPHA -> 255f
            else -> 1f
        }
        when (opening) {
            Opening.NOW -> tag("Transform", "target" to move.target.key, "value" to move.term(spec.change.seconds, unit))
            Opening.AWAKE -> tag(
                "Variant", "mode" to "AMBIENT", "target" to move.target.key, "value" to number(move.from * unit),
                "startOffset" to move.start, "duration" to move.end - move.start, "interpolation" to move.ease.name,
            )
        }
    }

    /** Draws the [content] only where the holes of the change have opened. */
    private fun uncovered(opening: Opening?, content: () -> Unit) {
        val holes = if (opening == null) emptyList() else spec.change.holes()
        if (opening == null || holes.isEmpty()) return content()
        group("uncovered") {
            for (hole in holes) {
                val (top, height) = if (hole is Hole.Strip) (hole.y * SIZE).roundToInt() to ceil(hole.height * SIZE).toInt() else 0 to SIZE
                tag("PartDraw", "x" to 0, "y" to top, "width" to SIZE, "height" to height, "pivotX" to 0.5f, "pivotY" to 0.5f, "renderMode" to "MASK") {
                    moves(hole.move, opening)
                    when (hole) {
                        is Hole.Round -> tag("Ellipse", "x" to 0, "y" to 0, "width" to SIZE, "height" to SIZE) { tag("Fill", "color" to "#ffffffff") }
                        is Hole.Strip -> tag("Rectangle", "x" to 0, "y" to 0, "width" to SIZE, "height" to height) { tag("Fill", "color" to "#ffffffff") }
                        is Hole.Hoop -> tag("Ellipse", "x" to CENTER - hole.r * SIZE, "y" to CENTER - hole.r * SIZE, "width" to 2 * hole.r * SIZE, "height" to 2 * hole.r * SIZE) {
                            tag("Stroke", "color" to "#ffffffff", "thickness" to hole.width * SIZE)
                        }
                        is Hole.Wedge -> tag("Arc", "centerX" to CENTER, "centerY" to CENTER, "width" to CENTER, "height" to CENTER, "startAngle" to (hole.from + 360) % 360, "endAngle" to (hole.from + 360) % 360 + hole.to - hole.from) {
                            tag("Stroke", "color" to "#ffffffff", "thickness" to CENTER)
                        }
                    }
                }
            }
            group("below", content = content)
        }
    }

    /** Calls [lookGroup] once for each way a look can come onto the dial, with a name for that way and the look. */
    private fun choose(lookGroup: (String, Int) -> Unit) {
        tag("ListConfiguration", "id" to setting) {
            tag("ListOption", "id" to 0) {
                val (weather, lowBattery) = spec.occasions
                val now = spec.now
                if (now != null) {
                    lookGroup("now", now)
                } else if (weather == null && lowBattery == null) {
                    byTime(lookGroup)
                } else {
                    tag("Condition") {
                        tag("Expressions") {
                            if (lowBattery != null) expression("low", "[BATTERY_PERCENT] < $LOW_BATTERY")
                            if (weather != null) expression("wet", "[WEATHER.IS_AVAILABLE] && (" + WET.joinToString(" || ") { "[WEATHER.CONDITION] == $it" } + ")")
                        }
                        // The first match wins.
                        if (lowBattery != null) tag("Compare", "expression" to "low") { lookGroup("low", lowBattery) }
                        if (weather != null) tag("Compare", "expression" to "wet") { lookGroup("wet", weather) }
                        tag("Default") { byTime(lookGroup) }
                    }
                }
            }
            spec.looks.indices.forEach { index -> tag("ListOption", "id" to index + 1) { lookGroup("fixed", index) } }
        }
    }

    private fun byTime(look: (String, Int) -> Unit) {
        val schedule = spec.schedule ?: return look("first", 0)
        tag("Condition") {
            tag("Expressions") {
                expression("weekend", "[DAY_OF_WEEK] == 1 || [DAY_OF_WEEK] == 7")
                expression("work", "[HOUR_0_23] >= ${schedule.workFrom} && [HOUR_0_23] < ${schedule.workTo}")
            }
            // The first match wins, so "work" is only reached from Monday to Friday.
            tag("Compare", "expression" to "weekend") { look("weekend", schedule.weekend) }
            tag("Compare", "expression" to "work") { look("work", schedule.work) }
            tag("Default") { look("otherwise", schedule.otherwise) }
        }
    }

    private fun drawnDial(design: Design, scene: Scene, opening: Opening?) = group("dial") {
        ambientAlpha(0, opening)
        if (opening != null) {
            if (spec.change.backdrop && opening == Opening.AWAKE) backdrop(opening)
            uncovered(opening) { sheets(design, scene).filter { it.first != Sheet.HANDS }.forEach { (sheet, draw) -> arriving(sheet, opening, draw) } }
        } else if (design.depth) {
            // Stays put, so the shifted dial never bares an edge.
            tag("PartDraw", "x" to 0, "y" to 0, "width" to SIZE, "height" to SIZE) {
                tag("Rectangle", "x" to 0, "y" to 0, "width" to SIZE, "height" to SIZE) { tag("Fill", "color" to scene.background) }
            }
            val ground = ground(design, scene)
            group("ground_shifted") {
                gyro(-4)
                layers(scene.dial.take(ground))
            }
            if (ground < scene.dial.size) group("dial_shifted") {
                gyro(1)
                layers(scene.dial.drop(ground))
            }
        } else {
            layers(scene.dial)
        }
    }

    /** Fields of other looks are not to be seen here, but they would take the taps from the signs of the apps. */
    private fun overFields(scene: Scene) = slots.isNotEmpty() && scene.dial.any { layer -> layer.shapes.any { it is Sign && it.app != null } }

    /** A sheet of the new look on its way to its place. */
    private fun arriving(sheet: Sheet, opening: Opening?, draw: () -> Unit) {
        val moves = if (opening == null) emptyList() else spec.change.new(sheet)
        if (opening == null || moves.isEmpty()) return draw()
        group("new_${sheet.name.lowercase()}") {
            moves(moves, opening)
            draw()
        }
    }

    private fun hands(design: Design, scene: Scene, opening: Opening?) {
        if (overFields(scene)) drawnDial(design, scene, opening)
        group("always_on", SIZE, "alpha" to 0) {
            ambientAlpha(255)
            layers(scene.alwaysOn)
        }
        group("hands") {
            ambientAlpha(0, opening)
            if (design.depth) gyro(5)
            uncovered(opening) { arriving(Sheet.HANDS, opening) { layers(scene.hands) } }
        }
    }

    // ---- shapes ----

    private fun layers(layers: List<Layer>) {
        var index = 0
        while (index < layers.size) {
            val first = layers[index]
            if (first.shown == null) {
                shapes(first)
                index++
                continue
            }
            // Only one of the skies is there at a time, so all of them are cases of one condition.
            val cases = if (sky(first.shown) == null) listOf(first) else layers.drop(index).takeWhile { it.shown != null && sky(it.shown) == sky(first.shown) }
            tag("Condition") {
                tag("Expressions") { cases.forEachIndexed { case, layer -> expression("shown_$case", condition(layer.shown!!)) } }
                cases.forEachIndexed { case, layer -> tag("Compare", "expression" to "shown_$case") { group("shown") { shapes(layer) } } }
            }
            index += cases.size
        }
    }

    /** The moment whose weather [shown] asks for, in hours from now. */
    private fun sky(shown: Shown): Int? = when (shown) {
        is Shown.Weather -> 0
        is Shown.Forecast -> shown.hours
        else -> null
    }

    private fun condition(shown: Shown): String = when (shown) {
        is Shown.Weekday -> "[DAY_OF_WEEK] == ${shown.day}"
        is Shown.Moon -> "[MOON_PHASE_TYPE] == ${shown.phase}"
        is Shown.Weather -> weather("WEATHER", shown.sky)
        Shown.WeatherKnown -> "[WEATHER.IS_AVAILABLE]"
        is Shown.Forecast -> weather("WEATHER.HOURS.${shown.hours}", shown.sky)
        is Shown.ForecastKnown -> "[WEATHER.HOURS.${shown.hours}.IS_AVAILABLE]"
        is Shown.Photo -> "[HOUR_0_23] % ${shown.count} == ${shown.index}"
        is Shown.Bit -> {
            val number = when (shown.place / 2) {
                0 -> "([IS_24_HOUR_MODE] ? [HOUR_0_23] : [HOUR_1_12])"
                1 -> "[MINUTE]"
                else -> "[SECOND]"
            }
            "floor((${if (shown.place % 2 == 0) "floor($number / 10)" else "($number % 10)"}) / ${shown.value}) % 2 == 1"
        }
    }

    private fun weather(source: String, sky: Sky) = "[$source.IS_AVAILABLE] && (" + sky.codes.joinToString(" || ") { "[$source.CONDITION] == $it" } + ")" +
        when (sky.day) {
            null -> ""
            true -> " && [$source.IS_DAY]"
            false -> " && ![$source.IS_DAY]"
        }

    /** Texts and signs do not turn by themselves, so the group around them does. */
    private fun shapes(layer: Layer) {
        if (layer.turn == Turn.NONE || layer.shapes.none { it is Curved || it is Label || it is Sign }) return drawn(layer)
        tag("Group", "name" to "turning", "x" to (layer.x * PX).roundToInt(), "y" to (layer.y * PX).roundToInt(), "width" to SIZE, "height" to SIZE, "pivotX" to 0.5f, "pivotY" to 0.5f) {
            turn(layer.turn, layer.back)
            drawn(Layer(Turn.NONE, layer.shapes))
        }
    }

    private fun drawn(layer: Layer) {
        val plain = mutableListOf<Shape>()
        fun flush() {
            if (plain.isEmpty()) return
            tag("PartDraw", "x" to (layer.x * PX).roundToInt(), "y" to (layer.y * PX).roundToInt(), "width" to SIZE, "height" to SIZE, "pivotX" to 0.5f, "pivotY" to 0.5f) {
                turn(layer.turn, layer.back)
                plain.forEach(::draw)
            }
            plain.clear()
        }
        for (shape in layer.shapes) {
            when (shape) {
                is Label -> { flush(); label(shape, layer.x, layer.y) }
                is Picture -> { flush(); picture(shape, layer.turn) }
                is Cover -> { flush(); cover(shape, layer.turn) }
                is Curved -> { flush(); curved(shape) }
                is Sign -> { flush(); sign(shape) }
                else -> plain += shape
            }
        }
        flush()
    }

    private fun turn(turn: Turn, back: Boolean = false) {
        if (turn != Turn.NONE) tag("Transform", "target" to "angle", "value" to if (back) "360 - (${angle(turn)})" else angle(turn))
    }

    private fun angle(turn: Turn) = when (turn) {
        Turn.NONE -> "0"
        Turn.HOUR_STEP -> "[HOUR_0_11] * 30"
        Turn.DATE -> "([DAY] - 1) * 360 / 31"
        Turn.HOUR -> "[HOUR_0_11] * 30 + [MINUTE] * 0.5"
        Turn.MINUTE -> "[MINUTE] * 6"
        Turn.HOUR_SMOOTH -> "[HOUR_0_11] * 30 + [MINUTE] * 0.5 + [SECOND] / 120"
        Turn.MINUTE_SMOOTH -> "[MINUTE] * 6 + [SECOND] * 0.1"
        Turn.SECOND -> "[SECOND] * 6"
        Turn.SECOND_SMOOTH -> "[SECOND_MILLISECOND] * 6"
        Turn.DAY -> "[HOUR_0_23] * 15 + [MINUTE] * 0.25"
        Turn.BATTERY -> "[BATTERY_PERCENT] * 3.6"
        Turn.STEPS -> "clamp([STEP_PERCENT], 0, 100) * 3.6"
        Turn.FULL -> "360"
    }

    private fun draw(shape: Shape) {
        fun fill() = tag("Fill", "color" to shape.color)
        fun stroke(width: Float) = tag("Stroke", "color" to shape.color, "thickness" to width * PX)
        when (shape) {
            is Disc -> box("Ellipse", shape.x - shape.r, shape.y - shape.r, 2 * shape.r, 2 * shape.r) { fill() }
            is Oval -> box("Ellipse", shape.x - shape.width / 2, shape.y - shape.height / 2, shape.width, shape.height) { fill() }
            is Ring -> box("Ellipse", shape.x - shape.r, shape.y - shape.r, 2 * shape.r, 2 * shape.r) { stroke(shape.width) }
            is Line -> tag("Line", "startX" to at(shape.x1), "startY" to at(shape.y1), "endX" to at(shape.x2), "endY" to at(shape.y2)) { stroke(shape.width) }
            is Bar -> box(
                "RoundRectangle", -shape.width / 2, -shape.to, shape.width, shape.to - shape.from,
                "cornerRadiusX" to shape.round * PX, "cornerRadiusY" to shape.round * PX,
            ) { if (shape.outline == null) fill() else stroke(shape.outline) }
            is Box -> box(
                "RoundRectangle", shape.x - shape.width / 2, shape.y - shape.height / 2, shape.width, shape.height,
                "cornerRadiusX" to shape.round * PX, "cornerRadiusY" to shape.round * PX,
            ) { fill() }
            // The format has no filled slices. A stroke as wide as the radius gives the same.
            is Slice -> arc(shape.x, shape.y, shape.r / 2, shape.start, shape.end, "endAngle", shape.endTurn.takeIf { it != Turn.NONE }?.let(::angle)) { stroke(shape.r) }
            is RimArc -> {
                val far = shape.start + shape.sweep
                val full = shape.end == Turn.FULL
                val grown = "(${angle(shape.end)}) * ${number(shape.sweep / 360)}"
                arc(
                    shape.x, shape.y, shape.r, if (shape.backwards) far else shape.start, if (shape.backwards || full) far else shape.start,
                    if (shape.backwards) "startAngle" else "endAngle", if (full) null else if (shape.backwards) "${number(far)} - $grown" else "${number(shape.start)} + $grown",
                ) { tag("Stroke", "color" to shape.color, "thickness" to shape.width * PX, "cap" to if (shape.round) "ROUND" else "BUTT") }
            }
            is Label, is Picture, is Cover, is Curved, is Sign -> error("Not part of a drawing")
        }
    }

    /** [moving] is the angle that follows [value]. */
    private fun arc(x: Float, y: Float, r: Float, start: Float, end: Float, moving: String, value: String?, paint: () -> Unit) =
        tag("Arc", "centerX" to at(x), "centerY" to at(y), "width" to 2 * r * PX, "height" to 2 * r * PX, "startAngle" to start, "endAngle" to end) {
            paint()
            if (value != null) tag("Transform", "target" to moving, "value" to value)
        }

    private fun box(type: String, x: Float, y: Float, width: Float, height: Float, vararg more: Pair<String, Any>, paint: () -> Unit) =
        tag(type, "x" to at(x), "y" to at(y), "width" to width * PX, "height" to height * PX, *more, content = paint)

    private fun label(label: Label, across: Float, offset: Float) {
        val letters = when (val value = label.value) {
            is LabelValue.Fixed -> value.text.length
            LabelValue.Hours, LabelValue.Minutes, LabelValue.Seconds, LabelValue.Day, is LabelValue.HourAhead -> 2
            LabelValue.Time, LabelValue.Clock -> 5
            LabelValue.WeekdayAndDay, LabelValue.DayAndMonth -> 8
            LabelValue.Temperature, is LabelValue.TemperatureAhead, LabelValue.Battery, LabelValue.Weekday -> 4
            LabelValue.Steps -> 6
            LabelValue.WeatherName -> 9
            is LabelValue.Digit -> 1
        }
        // Even, so that the middle falls on a whole pixel.
        val width = (label.size * (letters * 0.8f + 0.8f) * PX / 2).roundToInt() * 2
        val height = (label.size * 1.6f * PX / 2).roundToInt() * 2
        val place = arrayOf<Pair<String, Any>>(
            "x" to when (label.side) {
                Side.START -> at(label.x + across)
                Side.CENTER -> at(label.x + across) - width / 2f
                Side.END -> at(label.x + across) - width
            }.roundToInt(), "y" to (at(label.y + offset) - height / 2f).roundToInt(), "width" to width, "height" to height,
        )
        val font = arrayOf<Pair<String, Any>>("family" to label.font.resource, "size" to label.size * PX, "color" to label.color)
        fun clock(format: String) = tag("DigitalClock", *place) {
            tag("TimeText", "x" to 0, "y" to 0, "width" to width, "height" to height, "format" to format, "hourFormat" to "SYNC_TO_DEVICE", "align" to label.side.name) { tag("Font", *font) }
        }
        fun text(content: String) = tag("PartText", *place) { tag("Text", "align" to label.side.name, *(if (label.value == LabelValue.WeatherName) arrayOf<Pair<String, Any>>("ellipsis" to "TRUE", "maxLines" to 1) else emptyArray())) { written("Font", halo(label.halo, content), *font) } }
        // A digital clock knows no light and no contour, but any other text does.
        if (label.halo != null) return text(words(label.value))
        when (label.value) {
            LabelValue.Hours -> clock("hh")
            LabelValue.Minutes -> clock("mm")
            LabelValue.Seconds -> clock("ss")
            LabelValue.Time -> clock("hh:mm")
            else -> text(words(label.value))
        }
    }

    /** What stands in a text element for [value]. */
    private fun words(value: LabelValue): String {
        fun template(format: String, vararg expressions: String) =
            "<Template><![CDATA[$format]]>" + expressions.joinToString("") { "<Parameter expression=\"${escape(it)}\"/>" } + "</Template>"
        return when (value) {
            is LabelValue.Fixed -> escape(value.text)
            LabelValue.Day -> template("%s", "[DAY]")
            LabelValue.Weekday -> template("%s", "[DAY_OF_WEEK_S]")
            LabelValue.WeekdayAndDay -> template("%s %s", "[DAY_OF_WEEK_S]", "[DAY]")
            LabelValue.DayAndMonth -> if (Locale.getDefault().country == "US") template("%s %s", "[MONTH_S]", "[DAY]") else template("%s %s", "[DAY]", "[MONTH_S]")
            LabelValue.Battery -> template("%s%%", "[BATTERY_PERCENT]")
            LabelValue.Steps -> template("%s", "[STEP_COUNT]")
            LabelValue.Temperature -> template("%s°", "[WEATHER.TEMPERATURE]")
            LabelValue.WeatherName -> template("%s", "[WEATHER.CONDITION_NAME]")
            is LabelValue.TemperatureAhead -> template("%s°", "[WEATHER.HOURS.${value.hours}.TEMPERATURE]")
            is LabelValue.HourAhead -> template("%s", "[IS_24_HOUR_MODE] ? ([HOUR_0_23] + ${value.hours}) % 24 : ([HOUR_0_23] + ${value.hours + 11}) % 12 + 1")
            LabelValue.Seconds -> template("%s", "[SECOND_Z]")
            LabelValue.Clock -> template("%s:%s", "[IS_24_HOUR_MODE] ? [HOUR_0_23_Z] : [HOUR_1_12_Z]", "[MINUTE_Z]")
            is LabelValue.Digit -> {
                fun cut(source: String) = "subText([$source], ${value.place % 2}, ${value.place % 2 + 1})"
                template("%s", if (value.place < 2) "[IS_24_HOUR_MODE] ? ${cut("HOUR_0_23_Z")} : ${cut("HOUR_1_12_Z")}" else cut("MINUTE_Z"))
            }
            LabelValue.Hours -> template("%s", "[IS_24_HOUR_MODE] ? [HOUR_0_23_Z] : [HOUR_1_12_Z]")
            LabelValue.Minutes -> template("%s", "[MINUTE_Z]")
            LabelValue.Time -> words(LabelValue.Clock)
        }
    }

    private fun halo(halo: Halo?, text: String): String = when {
        halo == null -> text
        halo.soft -> "<OutGlow radius=\"${escape(halo.width * PX)}\" color=\"${halo.color}\">$text</OutGlow>"
        else -> "<Outline width=\"${escape(halo.width * PX)}\" color=\"${halo.color}\">$text</Outline>"
    }

    private fun curved(text: Curved) = tag("PartText", "x" to 0, "y" to 0, "width" to SIZE, "height" to SIZE) {
        val across = 2 * text.r * PX
        tag(
            "TextCircular", "centerX" to CENTER, "centerY" to CENTER, "width" to across, "height" to across,
            "startAngle" to (text.at + 360 - CURVED / 2) % 360, "endAngle" to (text.at + CURVED / 2) % 360, "direction" to "CLOCKWISE", "align" to "CENTER",
        ) { written("Font", words(text.value), "family" to text.font.resource, "size" to text.size * PX, "color" to text.color) }
    }

    /** The sign itself is small, so the group around it takes the tap. */
    private fun sign(sign: Sign) {
        val reach = (sign.reach * PX).roundToInt()
        val size = (sign.size * PX).roundToInt()
        tag("Group", "name" to "sign", "x" to (at(sign.x) - reach / 2f).roundToInt(), "y" to (at(sign.y) - reach / 2f).roundToInt(), "width" to reach, "height" to reach) {
            sign.app?.let { tag("Launch", "target" to it.name) }
            tag("PartImage", "x" to (reach - size) / 2, "y" to (reach - size) / 2, "width" to size, "height" to size, "tintColor" to sign.color) { tag("Image", "resource" to sign.resource) }
        }
    }

    private fun picture(picture: Picture, turn: Turn) {
        // Parts only take whole pixels, so the pivot is worked out from the rounded box.
        val x = at(PictureHand.LEFT * picture.width).roundToInt()
        val y = at(PictureHand.TOP * picture.length).roundToInt()
        val width = (PictureHand.WIDTH * picture.width * PX).roundToInt()
        val height = (PictureHand.HEIGHT * picture.length * PX).roundToInt()
        tag(
            "PartImage", "x" to x, "y" to y, "width" to width, "height" to height,
            "pivotX" to (CENTER - x) / width, "pivotY" to (CENTER - y) / height, "tintColor" to picture.color,
        ) {
            turn(turn)
            tag("Image", "resource" to picture.hand.resource)
        }
    }

    private fun cover(cover: Cover, turn: Turn) {
        val tint = if (Cover.isPhoto(cover.resource)) emptyArray() else arrayOf<Pair<String, Any>>("tintColor" to cover.color)
        val size = (SIZE * cover.scale).roundToInt()
        val corner = (SIZE - size) / 2
        tag("PartImage", "x" to corner, "y" to corner, "width" to size, "height" to size, "pivotX" to 0.5f, "pivotY" to 0.5f, *tint) {
            turn(turn)
            tag("Image", "resource" to cover.resource)
        }
    }

    private fun number(value: Float) = String.format(Locale.ROOT, "%.4f", value)

    private fun at(value: Float) = CENTER + value * PX

    // ---- complications ----

    private fun field(field: Field, source: FieldSource) {
        val near = (CENTER - spec.fields.edge).roundToInt()
        val far = (CENTER + spec.fields.edge - size).roundToInt()
        val middle = (CENTER - size / 2).roundToInt()
        when (field) {
            Field.LEFT -> slot(field, source, near, middle)
            Field.RIGHT -> slot(field, source, far, middle)
            Field.BOTTOM -> slot(field, source, middle, far)
            Field.TOP -> slot(field, source, middle, near)
        }
    }

    /** A regular Wear OS complication: the wearer can put any installed data source into it. */
    private fun slot(
        field: Field, source: FieldSource, x: Int, y: Int,
    ) {
        tag(
            "ComplicationSlot", "slotId" to SLOT_IDS * (field.ordinal + 1) + source.ordinal, "x" to x, "y" to y, "width" to size, "height" to size, "displayName" to "slot_${field.name.lowercase()}",
            "supportedTypes" to "RANGED_VALUE SMALL_IMAGE SHORT_TEXT MONOCHROMATIC_IMAGE EMPTY", "isCustomizable" to "TRUE",
        ) {
            val own = if (source.service == null || source.serviceType == null) emptyArray() else arrayOf<Pair<String, Any>>(
                "primaryProvider" to "$appId/io.github.jnbp.watchmixer.wear.${source.service}", "primaryProviderType" to source.serviceType,
            )
            tag("DefaultProviderPolicy", "defaultSystemProvider" to source.system, "defaultSystemProviderType" to source.systemType, *own)
            tag("BoundingOval", "x" to 0, "y" to 0, "width" to size, "height" to size)
            ambientAlpha(if (spec.fields.resting) RESTING else 0)
            fun complication(type: String, content: () -> Unit) = tag("Complication", "type" to type) { onlyWhere(field, source, content) }
            complication("RANGED_VALUE") {
                bubble()
                val ring = size - 8
                tag("PartDraw", "x" to 4, "y" to 4, "width" to ring, "height" to ring) {
                    val arc = arrayOf<Pair<String, Any>>(
                        "centerX" to ring / 2f, "centerY" to ring / 2f, "width" to ring - 6, "height" to ring - 6, "startAngle" to 0,
                    )
                    tag("Arc", *arc, "endAngle" to 360) { tag("Stroke", "color" to "#40ffffff", "thickness" to 4) }
                    tag("Arc", *arc, "endAngle" to 0) {
                        tag("Stroke", "color" to "#ffffffff", "thickness" to 4, "cap" to "ROUND")
                        tag(
                            "Transform", "target" to "endAngle",
                            "value" to "clamp(([COMPLICATION.RANGED_VALUE_VALUE] - [COMPLICATION.RANGED_VALUE_MIN]) / " +
                                "([COMPLICATION.RANGED_VALUE_MAX] - [COMPLICATION.RANGED_VALUE_MIN]), 0, 1) * 360",
                        )
                    }
                }
                iconAndText()
            }
            complication("SHORT_TEXT") {
                bubble()
                iconAndText()
            }
            complication("SMALL_IMAGE") { image("[COMPLICATION.SMALL_IMAGE]", 0, 0, size) }
            complication("MONOCHROMATIC_IMAGE") {
                bubble()
                image("[COMPLICATION.MONOCHROMATIC_IMAGE]", size / 4, size / 4, size / 2, tint = true)
            }
        }
    }

    private fun bubble() = tag("PartDraw", "x" to 0, "y" to 0, "width" to size, "height" to size) {
        // On the resting watch every pixel that is not black counts.
        ambientAlpha(0)
        tag("Ellipse", "x" to 0, "y" to 0, "width" to size, "height" to size) { tag("Fill", "color" to "#ff15191c") }
    }

    /** An icon above the text where the source sends one, otherwise only the text. */
    private fun iconAndText() = tag("Condition") {
        tag("Expressions") { expression("icon", "[COMPLICATION.MONOCHROMATIC_IMAGE] != null") }
        tag("Compare", "expression" to "icon") {
            image("[COMPLICATION.MONOCHROMATIC_IMAGE]", size / 2 - scaled(10), scaled(17), scaled(20), tint = true)
            complicationText(scaled(38), 25f)
        }
        tag("Default") { complicationText(scaled(28), 27f) }
    }

    private fun complicationText(y: Int, textSize: Float) =
        tag("PartText", "x" to scaled(13), "y" to y, "width" to size - 2 * scaled(13), "height" to scaled(32)) {
            tag("Text", "align" to "CENTER", "ellipsis" to "TRUE", "maxLines" to 1) {
                written(
                    "Font", "<Template><![CDATA[%s]]><Parameter expression=\"[COMPLICATION.TEXT]\"/></Template>",
                    "family" to "SYNC_TO_DEVICE", "size" to textSize * size / DRAWN_FOR, "weight" to "SEMI_BOLD", "color" to "#ffffffff",
                )
            }
        }

    private fun image(resource: String, x: Int, y: Int, size: Int, tint: Boolean = false) {
        val tinted = if (tint) arrayOf<Pair<String, Any>>("tintColor" to "#ffffffff") else emptyArray()
        tag("PartImage", "x" to x, "y" to y, "width" to size, "height" to size, *tinted) { tag("Image", "resource" to resource) }
    }

    private fun gyro(shift: Int) =
        tag("Gyro", "x" to "$shift / 45 * clamp([ACCELEROMETER_ANGLE_X], -45, 45)", "y" to "$shift / 45 * clamp([ACCELEROMETER_ANGLE_Y], -45, 45)")

    /** What unfolds while the watch wakes up has to be there from the start. */
    private fun ambientAlpha(value: Int, opening: Opening? = null) =
        tag("Variant", "mode" to "AMBIENT", "target" to "alpha", "value" to value, *(if (opening == Opening.AWAKE) arrayOf<Pair<String, Any>>("duration" to 0.05f) else emptyArray()))

    private fun group(name: String, across: Int = SIZE, vararg attributes: Pair<String, Any>, content: () -> Unit) =
        tag("Group", "name" to name, "x" to 0, "y" to 0, "width" to across, "height" to across, *attributes, content = content)

    // ---- XML ----

    private fun expression(name: String, value: String) = line("<Expression name=\"$name\"><![CDATA[$value]]></Expression>")

    private fun tag(name: String, vararg attributes: Pair<String, Any>, content: (() -> Unit)? = null) {
        val start = start(name, attributes)
        if (content == null) return line("$start/>")
        line("$start>")
        depth++
        content()
        depth--
        line("</$name>")
    }

    /** An element with [text] and nothing else on one line. A watch also draws the blanks around a text, which pushes it aside. */
    private fun written(name: String, text: String, vararg attributes: Pair<String, Any>) = line("${start(name, attributes)}>$text</$name>")

    private fun start(name: String, attributes: Array<out Pair<String, Any>>) =
        attributes.joinToString("", prefix = "<$name") { (key, value) -> " $key=\"${escape(value)}\"" }

    private fun line(text: String) {
        repeat(depth) { out.append("  ") }
        out.append(text).append('\n')
    }

    private fun escape(value: Any): String = when (value) {
        is Float -> String.format(Locale.ROOT, "%.3f", value)
        else -> value.toString().replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;")
    }

    private companion object {
        /** The ways of the time plan. */
        val PLANNED = setOf("weekend", "work", "otherwise")

        /** So many minutes after a change a look at the watch still shows it. */
        const val LATELY = 10

        /** How bright the fields stay at rest. */
        const val RESTING = 150
        const val SIZE = 450
        const val CENTER = 225f
        const val PX = SceneBuilder.PIXELS

        /** The complications are laid out for this size and scaled from it. */
        const val DRAWN_FOR = 88

        /**
         * The watch remembers the choice of the wearer by slot id. The id contains the source, so a
         * new source picked in the app takes effect, and any other change keeps the choice.
         */
        const val SLOT_IDS = 100
        const val LOOK = "look"
        const val NIGHT_FROM = 20
        const val NIGHT_TO = 7
        const val LOW_BATTERY = 20

        /** Degrees a text along the rim can take up. */
        const val CURVED = 100f
        val WET = (Sky.RAIN.codes + Sky.SNOW.codes + Sky.THUNDER.codes).toList()
    }
}
