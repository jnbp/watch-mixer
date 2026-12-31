package io.github.jnbp.watchmixer

import io.github.jnbp.watchmixer.face.AlwaysOn
import io.github.jnbp.watchmixer.face.Around
import io.github.jnbp.watchmixer.face.Box
import io.github.jnbp.watchmixer.face.Cover
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Display
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.FaceSpec
import io.github.jnbp.watchmixer.face.Field
import io.github.jnbp.watchmixer.face.FieldSource
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.face.InfoStyle
import io.github.jnbp.watchmixer.face.Label
import io.github.jnbp.watchmixer.face.LabelValue
import io.github.jnbp.watchmixer.face.Look
import io.github.jnbp.watchmixer.face.Scene
import io.github.jnbp.watchmixer.face.SceneBuilder
import io.github.jnbp.watchmixer.face.Schedule
import io.github.jnbp.watchmixer.face.Seconds
import io.github.jnbp.watchmixer.face.Surface
import io.github.jnbp.watchmixer.face.Templates
import io.github.jnbp.watchmixer.face.WatchFaceXml
import io.github.jnbp.watchmixer.ui.SourceGroup
import io.github.jnbp.watchmixer.ui.different
import io.github.jnbp.watchmixer.ui.matters
import io.github.jnbp.watchmixer.ui.parts
import io.github.jnbp.watchmixer.ui.shuffle
import java.awt.Font
import java.awt.image.BufferedImage
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.PI
import org.junit.Assert.assertEquals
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
        for (template in Templates.all) for (part in parts) assertEquals("${template.id}, ${part.id}", 1, part.different(template.design, draw).count { it.isIn(template.design) })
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
            if (font !in setOf(FaceFont.OWN, FaceFont.DOTS, FaceFont.SEGMENTS)) {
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
        for (template in Templates.all) for (part in parts) assertEquals("${template.id}, ${part.id}", 1, part.choices.count { it.isIn(template.design) })
    }
}
