package io.github.jnbp.watchmixer

import io.github.jnbp.watchmixer.face.AlwaysOn
import io.github.jnbp.watchmixer.face.Around
import io.github.jnbp.watchmixer.face.Bezel
import io.github.jnbp.watchmixer.face.Box
import io.github.jnbp.watchmixer.face.Change
import io.github.jnbp.watchmixer.face.Cover
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.DigitLook
import io.github.jnbp.watchmixer.face.Disc
import io.github.jnbp.watchmixer.face.Display
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.FaceSpec
import io.github.jnbp.watchmixer.face.Field
import io.github.jnbp.watchmixer.face.FieldSource
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.face.Info
import io.github.jnbp.watchmixer.face.InfoStyle
import io.github.jnbp.watchmixer.face.Label
import io.github.jnbp.watchmixer.face.LabelValue
import io.github.jnbp.watchmixer.face.Look
import io.github.jnbp.watchmixer.face.Markers
import io.github.jnbp.watchmixer.face.Mode
import io.github.jnbp.watchmixer.face.Numerals
import io.github.jnbp.watchmixer.face.Palette
import io.github.jnbp.watchmixer.face.Rim
import io.github.jnbp.watchmixer.face.RimArc
import io.github.jnbp.watchmixer.face.Scale
import io.github.jnbp.watchmixer.face.Scene
import io.github.jnbp.watchmixer.face.SceneBuilder
import io.github.jnbp.watchmixer.face.Schedule
import io.github.jnbp.watchmixer.face.Seconds
import io.github.jnbp.watchmixer.face.Sheet
import io.github.jnbp.watchmixer.face.Shown
import io.github.jnbp.watchmixer.face.Sign
import io.github.jnbp.watchmixer.face.Surface
import io.github.jnbp.watchmixer.face.Target
import io.github.jnbp.watchmixer.face.Templates
import io.github.jnbp.watchmixer.face.TimePlace
import io.github.jnbp.watchmixer.face.Turn
import io.github.jnbp.watchmixer.face.WatchFaceXml
import io.github.jnbp.watchmixer.ui.Mood
import io.github.jnbp.watchmixer.ui.PICTURES
import io.github.jnbp.watchmixer.ui.SourceGroup
import io.github.jnbp.watchmixer.ui.different
import io.github.jnbp.watchmixer.ui.matters
import io.github.jnbp.watchmixer.ui.parts
import io.github.jnbp.watchmixer.ui.shuffle
import io.github.jnbp.watchmixer.ui.templateName
import java.awt.Font
import java.awt.image.BufferedImage
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.PI
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Document

class WatchFaceXmlTest {
    private fun document(spec: FaceSpec): Document =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(WatchFaceXml(spec, "app.id").write().byteInputStream())

    private fun looks(designs: List<Design>) = designs.mapIndexed { index, design -> Look("look_${index + 1}", design) }

    @Test
    fun everyChoiceOfTheMixerGivesAWellFormedDocument() {
        val designs = parts.flatMap { part -> part.choices.map { it.apply(Design()) } }
        for (some in designs.chunked(FaceSpec.MAX_LOOKS)) document(FaceSpec(looks(some)))
    }

    /** The document grows with every look, so none of them may go wrong with the fields of the watch either. */
    @Test
    fun everyDisplayGoesWithEveryRingAndFields() {
        val designs = Display.entries.flatMap { display -> Around.entries.flatMap { around -> InfoStyle.entries.map { Design(display = display, around = around, infoStyle = it, surface = Surface.PHOTOS, photos = 3) } } }
        for (some in designs.chunked(FaceSpec.MAX_LOOKS)) document(FaceSpec(looks(some), Fields(mapOf(Field.LEFT to FieldSource.STEPS))))
    }

    /** A real watch draws the blanks of an indented text and pushes it out of its box. */
    @Test
    fun textsHaveNoBlanksAroundThem() {
        val designs = Templates.all.map { it.design }.take(FaceSpec.MAX_LOOKS)
        val fonts = document(FaceSpec(looks(designs), Fields(mapOf(Field.LEFT to FieldSource.STEPS)))).getElementsByTagName("Font")
        assertTrue(fonts.length > 0)
        for (index in 0 until fonts.length) {
            val children = fonts.item(index).childNodes
            for (child in 0 until children.length) children.item(child).let { if (it.nodeName == "#text") assertEquals(it.nodeValue.trim(), it.nodeValue) }
        }
    }

    @Test
    fun theWatchOffersAutomaticAndEveryLook() {
        val spec = FaceSpec(looks(Templates.all.take(3).map { it.design }), schedule = Schedule(work = 0, weekend = 1, otherwise = 2))
        val configuration = document(spec).getElementsByTagName("UserConfigurations").item(0).childNodes
        val options = (0 until configuration.length).map { configuration.item(it) }.first { it.nodeName == "ListConfiguration" }.childNodes
        assertEquals(4, (0 until options.length).count { options.item(it).nodeName == "ListOption" })
    }

    @Test
    fun aSlotKeepsItsIdUntilItsSourceChanges() {
        fun id(fields: Fields) = document(FaceSpec(looks(listOf(Design())), fields)).getElementsByTagName("ComplicationSlot").item(0).attributes.getNamedItem("slotId").nodeValue
        val steps = Fields(mapOf(Field.LEFT to FieldSource.STEPS))
        assertEquals(id(steps), id(steps.copy(size = 70, gap = 20)))
        assertTrue(id(steps) != id(Fields(mapOf(Field.LEFT to FieldSource.DATE))))
    }

    @Test
    fun theMixerOffersOnlyWhatChangesTheDial() {
        val draw = { design: Design -> SceneBuilder(design, design.colors.light).build() }
        fun offered(design: Design) = parts.filter { it.matters(design, draw) }.map { it.id }.toSet()
        val digital = offered(Design(display = Display.DIGITAL))
        for (part in listOf("hands", "numerals")) assertTrue(part, part in offered(Design()) && part !in digital)
        assertTrue("digitLook" in digital && "digitLook" !in offered(Design()))
        // Every template can be changed back to what it is.
        for (template in Templates.all) for (part in parts.filter { it.choices.isNotEmpty() }) assertEquals("${template.id}, ${part.id}", 1, part.different(template.design, draw).count { it.isIn(template.design) })
        val seconds = parts.first { it.id == "seconds" }
        assertTrue(seconds.different(Design(display = Display.DIGITAL, seconds = Seconds.RING), draw).size < seconds.choices.size)
    }

    /** The hidden seconds would stand still, and large surfaces cost battery. */
    @Test
    fun theRestingWatchKeepsItsFontAndShowsNothingLarge() {
        for (template in Templates.all) {
            val shapes = SceneBuilder(template.design, template.design.colors.dark).build().alwaysOn.flatMap { it.shapes }
            assertTrue(template.id, shapes.isNotEmpty() && shapes.none { it is Cover || it is Box || (it is Label && it.value == LabelValue.Seconds) })
            shapes.filterIsInstance<Label>().firstOrNull { it.value == LabelValue.Time || it.value == LabelValue.Hours }?.let { assertEquals(template.id, template.design.font, it.font) }
        }
    }

    /** Google Play allows 15 percent of lit pixels. Rounded, the numbers of the fonts have to be true as well. */
    @Test
    fun theRestingTimeLightsUpFewPixels() {
        val screen = PI * Scene.RADIUS * Scene.RADIUS
        for (font in FaceFont.entries) {
            // Java does not open the fonts drawn for this app.
            if (font !in setOf(FaceFont.OWN, FaceFont.DOTS, FaceFont.SEGMENTS, FaceFont.TALL)) {
                val glyphs = Font.createFont(Font.TRUETYPE_FONT, File("../shared/res/font/${font.resource}.ttf")).deriveFont(400f)
                val ink = "0123456789".associateWith { digit ->
                    val image = BufferedImage(800, 900, BufferedImage.TYPE_BYTE_GRAY)
                    image.createGraphics().apply { this.font = glyphs }.drawString(digit.toString(), 150, 600)
                    image.raster.getSamples(0, 0, 800, 900, 0, null as IntArray?).count { it > 7 } / 160_000.0
                }
                val most = (0..23).maxOf { hour -> "%02d".format(hour).sumOf { ink.getValue(it) } } + (0..59).maxOf { minute -> "%02d".format(minute).sumOf { ink.getValue(it) } }
                assertEquals(font.name, most, font.ink.toDouble(), 0.08)
            }
            for (display in Display.entries) for (rest in AlwaysOn.entries) {
                val design = Design(display = display, font = font, alwaysOn = rest)
                val labels = SceneBuilder(design, design.colors.dark).build().alwaysOn.flatMap { it.shapes }.filterIsInstance<Label>()
                val lit = labels.sumOf { label ->
                    val digits = when (label.value) {
                        LabelValue.Time -> 4
                        LabelValue.Hours, LabelValue.Minutes -> 2
                        is LabelValue.Digit -> 1
                        else -> 0
                    }
                    label.size * label.size * label.font.ink * digits / 4.0
                }
                assertTrue("$font $display $rest ${lit / screen}", lit / screen < 0.12)
            }
        }
    }

    /** With all values and lines the resting watch stays below the 15 percent of Google Play. */
    @Test
    fun valuesTakeTheirShareOfTheLight() {
        for (font in FaceFont.entries) for (display in Display.entries - setOf(Display.ANALOG, Display.BOTH, Display.REGULATOR)) for (style in InfoStyle.entries) for (rim in Rim.entries) {
            val design = Design(display = display, font = font, infoStyle = style, rim = rim, infos = listOf(Info.BATTERY, Info.STEPS, Info.BATTERY, Info.STEPS))
            val lit = SceneBuilder(design, design.colors.dark).build().alwaysOn.flatMap { it.shapes }.sumOf { shape ->
                when (shape) {
                    is Label -> shape.size * shape.size * shape.font.ink * (if (shape.value in listOf(LabelValue.Hours, LabelValue.Minutes)) 0.5 else if (shape.value is LabelValue.Digit) 0.25 else 1.0)
                    is RimArc -> shape.sweep * PI / 180 * shape.r * shape.width
                    is Disc -> PI * shape.r * shape.r
                    is Sign -> 0.35 * shape.size * shape.size
                    else -> 0.0
                }
            }
            assertTrue("$font $display $style $rim ${lit / PI / Scene.RADIUS / Scene.RADIUS}", lit / PI / Scene.RADIUS / Scene.RADIUS < 0.15)
        }
    }

    @Test
    fun hiddenSecondsLeaveNothingBehind() {
        for (style in InfoStyle.entries) for (display in Display.entries) {
            val design = Design(display = display, seconds = Seconds.DIGITS, infoStyle = style, infos = List(4) { Info.SECONDS })
            val resting = SceneBuilder(design, design.colors.dark).build().alwaysOn
            assertTrue("$style $display", resting.none { layer -> layer.turn == Turn.SECOND || layer.shapes.any { it is RimArc && it.end == Turn.SECOND } || (layer.shown as? Shown.Bit)?.let { it.place > 3 } == true })
        }
    }

    @Test
    fun everyTemplateHasAName() {
        for (template in Templates.all) assertTrue(template.id, templateName(template.id) != R.string.own_look)
    }

    @Test
    fun everyLookBelongsToOneSubject() {
        val sorted = Mood.entries.filter { it != Mood.ALL }.flatMap { mood -> mood.templates.map { it.id } }
        assertEquals(Templates.all.map { it.id }.sorted(), sorted.sorted())
        assertEquals(sorted, Mood.ALL.templates.map { it.id })
    }

    /** The dots of the digits lie exactly on dots of the surface, wherever the time stands and however large it is. */
    @Test
    fun digitsOfDotsStandInTheGrid() {
        for (display in listOf(Display.DIGITAL, Display.STACKED, Display.SIDE, Display.QUARTET, Display.BOTH, Display.STEP, Display.BANNER, Display.CARDS)) for (place in TimePlace.entries) for (size in Scale.entries) for (look in DigitLook.entries) {
            val design = Design(display = display, font = FaceFont.DOTS, surface = Surface.MATRIX, timePlace = place, timeSize = size, digitLook = look, infoStyle = InfoStyle.NONE)
            val shapes = SceneBuilder(design, design.colors.dark).build().let { it.dial + it.hands }.flatMap { it.shapes }
            val grid = 2 * Scene.RADIUS / 60 * shapes.filterIsInstance<Cover>().single().scale
            val digits = shapes.filterIsInstance<Label>().filter { it.value in listOf(LabelValue.Time, LabelValue.Hours, LabelValue.Minutes) || it.value is LabelValue.Digit }
            assertTrue("$design", digits.isNotEmpty() && grid >= 2 * Scene.RADIUS / 60 - 0.001f)
            val step = digits.first().size * 0.116f
            assertEquals("whole pixels", 0f, (step * 225 / Scene.RADIUS).let { it - it.roundToInt() }, 0.01f)
            assertEquals("a dot for every dot", 0f, (grid / step).let { it - it.roundToInt() }, 0.01f)
            // The shadow lies beside the digits on purpose.
            for (label in digits.filter { look != DigitLook.SHADOW || digits.indexOf(it) % 2 == 1 }) for (at in listOf(label.x, label.y)) assertEquals("$design", 0f, (at / step).let { it - it.roundToInt() }, 0.01f)
        }
    }

    @Test
    fun theTimeCanStandOnEverySide() {
        fun middle(design: Design) = SceneBuilder(design, design.colors.dark).build().dial.flatMap { it.shapes }.filterIsInstance<Label>().filter { it.value in listOf(LabelValue.Time, LabelValue.Hours, LabelValue.Minutes) }
            .let { labels -> labels.map { it.x }.average() to labels.map { it.y }.average() }
        for (display in listOf(Display.STACKED, Display.SIDE)) {
            val design = Design(display = display)
            assertTrue(middle(design.copy(timePlace = TimePlace.LEFT)).first < -20)
            assertTrue(middle(design.copy(timePlace = TimePlace.RIGHT)).first > 20)
            assertTrue(middle(design.copy(timePlace = TimePlace.TOP)).second < -20)
            assertTrue(middle(design.copy(timePlace = TimePlace.BOTTOM)).second > 20)
        }
        // The fields stay as long as none of them is in the way.
        val fields = Fields(mapOf(Field.RIGHT to FieldSource.STEPS))
        val stacked = Design(display = Display.STACKED)
        assertEquals(1, SceneBuilder(stacked.copy(timePlace = TimePlace.LEFT), stacked.colors.dark, fields).build().fields.sources.size)
        assertEquals(0, SceneBuilder(stacked.copy(timePlace = TimePlace.RIGHT), stacked.colors.dark, fields).build().fields.sources.size)
    }

    /** Texts do not turn by themselves in the format, and the words of the user may hold any sign. */
    @Test
    fun discsTurnAndWordsAreEscaped() {
        fun xml(design: Design) = WatchFaceXml(FaceSpec(listOf(Look("look", design))), "app").write()
        val discs = xml(Design(display = Display.DISCS))
        assertTrue(Regex("<Group name=\"turning\"[^>]*>\\s*<Transform target=\"angle\" value=\"360 - ").findAll(discs).count() >= 2)
        val words = xml(Design(inscription = "Tom & <Kim>"))
        assertTrue(words.contains("Tom &amp; &lt;Kim"))
        // Where the hours stand above, there is no place for words.
        assertFalse(xml(Design(display = Display.REGULATOR, inscription = "Hello")).contains("Hello"))
    }

    /** One look that cannot be written would keep all of them from the watch, and a picture without a name stays invisible on the phone. */
    @Test
    fun everyValueAndPictureIsKnown() {
        val b = Design(infos = listOf(Info.TIME, Info.WEATHER, Info.TIME, Info.SECONDS))
        val designs = Display.entries.flatMap { display -> InfoStyle.entries.flatMap { style -> listOf(b, b.copy(infos = List(4) { Info.TIME })).map { it.copy(display = display, infoStyle = style) } } } +
            Surface.entries.map { b.copy(surface = it) } + Markers.entries.map { b.copy(markers = it, numerals = Numerals.NONE) } + Numerals.entries.map { b.copy(numerals = it) } + Bezel.entries.map { b.copy(bezel = it) } + Templates.all.map { it.design }
        for (design in designs) {
            assertTrue(WatchFaceXml(FaceSpec(listOf(Look("look", design))), "app").write().isNotEmpty())
            val scene = SceneBuilder(design, design.colors.light).build()
            for (shape in (scene.dial + scene.hands + scene.alwaysOn).flatMap { it.shapes }) {
                val name = (shape as? Cover)?.resource ?: (shape as? Sign)?.resource ?: continue
                assertTrue(name, name in PICTURES || Cover.isPhoto(name))
            }
        }
        assertEquals("a b", Design.inscription("a \n\u0001b"))
        assertEquals(15, Design.inscription("x".repeat(15) + "\uD83D\uDE00").length)
    }

    /** A choice made on the watch counts until a certain look is sent. */
    @Test
    fun theSentLookIsShown() {
        fun xml(round: Int) = WatchFaceXml(FaceSpec(looks(Templates.all.take(3).map { it.design }), now = 1, round = round), "app").write()
        assertTrue(xml(0).contains("<ListConfiguration id=\"look\" "))
        assertFalse(xml(2).contains("id=\"look\""))
        assertEquals(3, Regex("<ListConfiguration id=\"look_2\"").findAll(xml(2)).count())
    }

    /** The format knows only fields for the whole watch face, at most eight. What is in them depends on the look. */
    @Test
    fun everyLookHasItsOwnFields() {
        val usual = Fields(mapOf(Field.LEFT to FieldSource.STEPS, Field.RIGHT to FieldSource.DATE))
        fun xml(vararg designs: Design, now: Int? = null) = WatchFaceXml(FaceSpec(looks(designs.toList()), usual, now = now), "app").write()
        fun slots(xml: String) = Regex("<ComplicationSlot ").findAll(xml).count()
        val own = Design().withField(usual, Field.LEFT, FieldSource.MOON)
        assertEquals(mapOf(Field.LEFT to FieldSource.MOON, Field.RIGHT to FieldSource.DATE), own.fieldsOn(usual))
        assertEquals(2, slots(xml(Design(), Design())))
        assertFalse(xml(Design(), Design()).contains("name=\"mine\""))
        // The date on the right is the same in both.
        assertEquals(3, slots(xml(Design(), own)))
        assertTrue(xml(Design(), own).contains("name=\"mine\""))
        val many = FieldSource.entries.take(10).map { Design(ownFields = mapOf(Field.TOP to it)) }
        assertEquals(Fields.MOST, slots(xml(*many.toTypedArray())))
        // The look that is on the dial never loses a field.
        assertTrue(xml(*many.toTypedArray(), now = 9).contains("slotId=\"${100 * (Field.TOP.ordinal + 1) + FieldSource.entries[9].ordinal}\""))
    }

    @Test
    fun everyChangeEndsWithTheNewLookInItsPlace() {
        for (change in Change.entries) for (sheet in Sheet.entries) for (move in change.new(sheet) + change.holes().flatMap { it.move }) {
            assertTrue("$change $move", move.start >= 0f && move.end <= 1.001f && move.start < move.end)
            assertEquals("$change $move", if (move.target in listOf(Target.X, Target.Y, Target.ANGLE)) 0f else 1f, move.at(1f), 0.001f)
        }
    }

    @Test
    fun thePlanKnowsWhatGaveWay() {
        val looks = looks(Templates.all.take(3).map { it.design })
        fun xml(change: Change, always: Boolean = false, plan: Schedule? = Schedule(work = 0, weekend = 1, otherwise = 2)) = WatchFaceXml(FaceSpec(looks, schedule = plan, change = change, changeAlways = always), "app").write()
        val changing = xml(Change.IRIS)
        // Work begins at eight on five days, and ends at six.
        assertTrue("[HOUR_0_23] == 8 && ([DAY_OF_WEEK] == 2 || [DAY_OF_WEEK] == 3 || [DAY_OF_WEEK] == 4 || [DAY_OF_WEEK] == 5 || [DAY_OF_WEEK] == 6)" in changing)
        assertTrue("[HOUR_0_23] == 18 && " in changing)
        assertTrue("[HOUR_0_23] == 0 && ([DAY_OF_WEEK] == 7)" in changing)
        assertFalse("leaving" in xml(Change.NONE))
        assertFalse("leaving" in xml(Change.IRIS, plan = null))
        assertTrue("uncovered" in xml(Change.IRIS, always = true, plan = null))
        for (change in Change.entries) document(FaceSpec(looks, schedule = Schedule(0, 1, 2, 0, 24), change = change))

        // Day and night are a change as well, but not on a black dial, where they look the same.
        fun night(palette: Palette?) = Design(mode = Mode.DAY_NIGHT, depth = true).let { WatchFaceXml(FaceSpec(listOf(if (palette == null) Look("look", it) else Look("look", it, palette, palette)), change = Change.DIVE), "app").write() }
        assertTrue("[HOUR_0_23] == 20 && [MINUTE] == 0" in night(null) && "[HOUR_0_23] == 7 && [MINUTE] == 0" in night(null))
        assertTrue("dial_shifted" in night(null).substringAfter("lately"))
        assertFalse("leaving" in night(Design().colors.dark))
    }

    @Test
    fun theFieldsStepBackAtRest() {
        fun slot(resting: Boolean) = WatchFaceXml(FaceSpec(listOf(Look("look", Design())), Fields(mapOf(Field.LEFT to FieldSource.STEPS), resting = resting)), "app").write().substringAfter("<ComplicationSlot").substringBefore("<Complication ")
        assertTrue(slot(false).contains("target=\"alpha\" value=\"0\""))
        assertFalse(slot(true).contains("target=\"alpha\" value=\"0\""))
    }

    @Test
    fun everySourceIsOfferedOnce() {
        val offered = SourceGroup.entries.flatMap { it.sources.toList() }
        assertEquals(offered.size, offered.toSet().size)
        assertEquals(FieldSource.entries.toSet() + null, offered.toSet())
    }

    @Test
    fun shufflingLeavesLockedPartsAlone() {
        val start = Templates.all.first { it.id == "forum" }.design
        repeat(200) {
            val mix = shuffle(start, setOf("hands", "colors"))
            assertEquals(start.hands, mix.hands)
            assertEquals(start.colors, mix.colors)
        }
    }

    @Test
    fun everyTemplateIsMadeOfChoicesInTheMixer() {
        for (template in Templates.all) for (part in parts.filter { it.choices.isNotEmpty() }) assertEquals("${template.id}, ${part.id}", 1, part.choices.count { it.isIn(template.design) })
    }
}
