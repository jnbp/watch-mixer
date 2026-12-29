package io.github.jnbp.watchmixer

import io.github.jnbp.watchmixer.data.Library
import io.github.jnbp.watchmixer.data.LibraryJson
import io.github.jnbp.watchmixer.data.SavedLook
import io.github.jnbp.watchmixer.data.TimePlan
import io.github.jnbp.watchmixer.face.Field
import io.github.jnbp.watchmixer.face.FieldSource
import io.github.jnbp.watchmixer.face.Fields
import io.github.jnbp.watchmixer.face.Hands
import io.github.jnbp.watchmixer.face.PhoneColors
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
                    design = template.design.copy(glide = index % 2 == 0, depth = index % 3 == 0, phoneColors = PhoneColors.entries[index % 3]),
                )
            },
            fields = Fields(mapOf(Field.TOP to FieldSource.TIME, Field.LEFT to FieldSource.STEPS), size = 70, gap = 3),
            plan = TimePlan(on = true, work = 1, weekend = 2, otherwise = 3, from = 9, to = 17),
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
