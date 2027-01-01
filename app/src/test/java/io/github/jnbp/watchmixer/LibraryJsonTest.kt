package io.github.jnbp.watchmixer

import io.github.jnbp.watchmixer.data.Library
import io.github.jnbp.watchmixer.data.LibraryJson
import io.github.jnbp.watchmixer.data.SavedLook
import io.github.jnbp.watchmixer.data.TimePlan
import io.github.jnbp.watchmixer.face.Around
import io.github.jnbp.watchmixer.face.Change
import io.github.jnbp.watchmixer.face.ColorSets
import io.github.jnbp.watchmixer.face.DatePattern
import io.github.jnbp.watchmixer.face.DigitLook
import io.github.jnbp.watchmixer.face.Extra
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.Field
import io.github.jnbp.watchmixer.face.FieldSource
import io.github.jnbp.watchmixer.face.FieldValues
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.face.Hands
import io.github.jnbp.watchmixer.face.Info
import io.github.jnbp.watchmixer.face.InfoStyle
import io.github.jnbp.watchmixer.face.Palette
import io.github.jnbp.watchmixer.face.PhoneColors
import io.github.jnbp.watchmixer.face.Rim
import io.github.jnbp.watchmixer.face.Scale
import io.github.jnbp.watchmixer.face.Templates
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryJsonTest {
    @Test
    fun everythingComesBackAsSaved() {
        val library = Library(
            looks = Templates.all.mapIndexed { index, template ->
                SavedLook(
                    id = index + 1L,
                    template = template.id.takeIf { index % 2 == 0 },
                    name = "Look \"$index\"".takeIf { index % 3 == 0 },
                    design = template.design.copy(glide = index % 2 == 0, black = index % 5 == 0, depth = index % 3 == 0, phoneColors = PhoneColors.entries[index % 3],
                        rim = Rim.entries[index % 5], extra = Extra.entries[index % 4], numeralSize = Scale.entries[index % 3], handLength = Scale.entries[(index + 1) % 3],
                        handWidth = Scale.entries[(index + 2) % 3], around = Around.entries[index % 5], infoStyle = InfoStyle.entries[index % 4], infos = List(4) { Info.entries[(index + it) % 8] },
                        digitLook = DigitLook.entries[index % 3], inscription = "Hey".takeIf { index % 2 == 0 }.orEmpty(), inscriptionFont = FaceFont.SALON.takeIf { index % 3 == 1 }, inscriptionSize = Scale.entries[index % 3],
                        valuesFont = FaceFont.MONO.takeIf { index % 4 == 1 }, ownFields = if (index % 4 == 0) null else if (index % 4 == 1) emptyMap() else mapOf(Field.LEFT to FieldSource.MOON), showFields = index % 2 == 0, photo = index % 4, photos = index % 4 + 1, colors = if (index % 4 == 0) ColorSets.own(Palette("#102030", "#ffffff", "#aa5500", "#00aa55".takeIf { index % 8 == 0 }), index % 3 == 0) else template.design.colors,
                    ),
                )
            },
            fields = Fields(mapOf(Field.TOP to FieldSource.TIME, Field.LEFT to FieldSource.STEPS), size = 70, gap = 3, values = FieldValues("Hey \"you\"".take(7), countdown = 20_800, zone = "Asia/Tokyo", date = DatePattern.NUMBERS, goal = 5)),
            plan = TimePlan(on = true, work = 1, weekend = 2, otherwise = 3, from = 9, to = 17, weather = 2, lowBattery = 3),
            colors = listOf(ColorSets.own(Palette("#112233", "#ffffff", "#aa5500", "#00aa55"), dark = true).copy(id = "own_1")),
            change = Change.BLINDS, changeAlways = true,
        )
        assertEquals(library, LibraryJson.read(LibraryJson.write(library)))
        assertEquals(Library(), LibraryJson.read(LibraryJson.write(Library())))
    }

    @Test
    fun unknownValuesFallBackToTheStandard() {
        val look = SavedLook(1, null, null, Templates.all.first().design.copy(hands = Hands.KITE))
        val text = LibraryJson.writeLook(look).replace("\"KITE\"", "\"FROM_THE_FUTURE\"")
        assertEquals(Hands.STRAIGHT, LibraryJson.readLook(text).design.hands)
    }
}
