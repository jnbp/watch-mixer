package io.github.jnbp.watchmixer.ui

import androidx.annotation.StringRes
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.face.AlwaysOn
import io.github.jnbp.watchmixer.face.ColorSets
import io.github.jnbp.watchmixer.face.DateStyle
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.Display
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.FieldSource
import io.github.jnbp.watchmixer.face.Field
import io.github.jnbp.watchmixer.face.Hands
import io.github.jnbp.watchmixer.face.Markers
import io.github.jnbp.watchmixer.face.Mode
import io.github.jnbp.watchmixer.face.Numerals
import io.github.jnbp.watchmixer.face.PhoneColors
import io.github.jnbp.watchmixer.face.Seconds
import io.github.jnbp.watchmixer.face.Surface

/** The tabs of the mixer. */
enum class Tab(@param:StringRes val title: Int) {
    ALL(R.string.tab_all), DIAL(R.string.tab_dial), HANDS(R.string.tab_hands), DATE(R.string.tab_date), COLORS(R.string.tab_colors), ALWAYS_ON(R.string.tab_always_on)
}

class Choice(@param:StringRes val label: Int, val isIn: (Design) -> Boolean, val apply: (Design) -> Design)

/** One reel of the mixer: a part of the watch face with all its variants. */
class Part(val id: String, val tab: Tab, @param:StringRes val title: Int, val choices: List<Choice>)

private fun <T> part(id: String, tab: Tab, @StringRes title: Int, get: (Design) -> T, set: Design.(T) -> Design, vararg choices: Pair<T, Int>) =
    Part(id, tab, title, choices.map { (value, label) -> Choice(label, { get(it) == value }, { it.set(value) }) })

val parts: List<Part> = listOf(
    part(
        "display", Tab.DIAL, R.string.part_display, Design::display, { copy(display = it) },
        Display.ANALOG to R.string.display_analog, Display.DIGITAL to R.string.display_digital,
        Display.STACKED to R.string.display_stacked, Display.BOTH to R.string.display_both,
    ),
    part(
        "numerals", Tab.DIAL, R.string.part_numerals, Design::numerals, { copy(numerals = it) },
        Numerals.ARABIC to R.string.numerals_arabic, Numerals.ARABIC_QUARTERS to R.string.numerals_arabic_quarters,
        Numerals.ROMAN to R.string.numerals_roman, Numerals.ROMAN_QUARTERS to R.string.numerals_roman_quarters,
        Numerals.MINUTES to R.string.numerals_minutes, Numerals.HOURS_24 to R.string.numerals_hours_24, Numerals.NONE to R.string.none,
    ),
    part(
        "font", Tab.DIAL, R.string.part_font, Design::font, { copy(font = it) },
        FaceFont.JOST to R.string.font_jost, FaceFont.OUTFIT to R.string.font_outfit, FaceFont.BODONI to R.string.font_bodoni,
        FaceFont.OSWALD to R.string.font_oswald, FaceFont.MONO to R.string.font_mono, FaceFont.FREDOKA to R.string.font_fredoka,
    ),
    part(
        "markers", Tab.DIAL, R.string.part_markers, Design::markers, { copy(markers = it) },
        Markers.FINE to R.string.markers_fine, Markers.TRACK to R.string.markers_track, Markers.LONG to R.string.markers_long,
        Markers.BLOCK to R.string.markers_block, Markers.DOTS to R.string.markers_dots, Markers.QUARTERS to R.string.markers_quarters,
        Markers.NONE to R.string.none,
    ),
    part(
        "surface", Tab.DIAL, R.string.part_surface, Design::surface, { copy(surface = it) },
        Surface.PLAIN to R.string.surface_plain, Surface.SPLIT to R.string.surface_split, Surface.RAYS to R.string.surface_rays,
        Surface.INNER to R.string.surface_inner, Surface.HOLES to R.string.surface_holes, Surface.GROOVES to R.string.surface_grooves,
        Surface.SWEEP to R.string.surface_sweep,
    ),
    part(
        "hands", Tab.HANDS, R.string.part_hands, Design::hands, { copy(hands = it) },
        Hands.STRAIGHT to R.string.hands_straight, Hands.BATON to R.string.hands_baton, Hands.FLOATING to R.string.hands_floating,
        Hands.NEEDLE to R.string.hands_needle, Hands.OUTLINE to R.string.hands_outline, Hands.KITE to R.string.hands_kite,
        Hands.CIRCLE to R.string.hands_circle,
    ),
    part(
        "seconds", Tab.HANDS, R.string.part_seconds, Design::seconds, { copy(seconds = it) },
        Seconds.HAND to R.string.seconds_hand, Seconds.RING to R.string.seconds_ring, Seconds.DOT to R.string.seconds_dot,
        Seconds.SMALL_DIAL to R.string.seconds_small_dial, Seconds.LOOP to R.string.seconds_loop, Seconds.NONE to R.string.none,
    ),
    part(
        "date", Tab.DATE, R.string.part_date, Design::date, { copy(date = it) },
        DateStyle.NONE to R.string.none, DateStyle.WINDOW_RIGHT to R.string.date_window_right, DateStyle.WINDOW_BOTTOM to R.string.date_window_bottom,
        DateStyle.TEXT to R.string.date_text, DateStyle.LARGE to R.string.date_large,
    ),
    part(
        "mode", Tab.COLORS, R.string.part_mode, Design::mode, { copy(mode = it) },
        Mode.LIGHT to R.string.mode_light, Mode.DARK to R.string.mode_dark, Mode.DAY_NIGHT to R.string.mode_day_night,
    ),
    part(
        "phoneColors", Tab.COLORS, R.string.part_phone_colors, Design::phoneColors, { copy(phoneColors = it) },
        PhoneColors.OFF to R.string.off, PhoneColors.ACCENTS to R.string.phone_colors_accents, PhoneColors.ALL to R.string.phone_colors_all,
    ),
    part(
        "colors", Tab.COLORS, R.string.part_colors, { it.colors.id },
        // The colours of the phone would hide this choice, so they step back to nothing.
        { id -> copy(colors = ColorSets.byId(id) ?: colors, phoneColors = if (phoneColors == PhoneColors.ALL) PhoneColors.OFF else phoneColors) },
        "ink" to R.string.colors_ink, "mist" to R.string.colors_mist, "midnight" to R.string.colors_midnight, "forest" to R.string.colors_forest,
        "copper" to R.string.colors_copper, "lagoon" to R.string.colors_lagoon, "plum" to R.string.colors_plum, "stone" to R.string.colors_stone,
        "paper" to R.string.colors_paper, "signal" to R.string.colors_signal, "walnut" to R.string.colors_walnut, "black" to R.string.colors_black,
        "harbour" to R.string.colors_harbour,
    ),
    part(
        "alwaysOn", Tab.ALWAYS_ON, R.string.part_always_on, Design::alwaysOn, { copy(alwaysOn = it) },
        AlwaysOn.OUTLINE to R.string.always_on_outline, AlwaysOn.HANDS to R.string.always_on_hands, AlwaysOn.MARKERS to R.string.always_on_markers,
        AlwaysOn.NUMERALS to R.string.always_on_numerals, AlwaysOn.DIGITAL to R.string.display_digital, AlwaysOn.COLOR to R.string.always_on_color,
    ),
)

/** A new mix in which the parts named in [locked] stay. */
fun shuffle(design: Design, locked: Set<String>): Design =
    parts.filter { it.id !in locked && it.id !in setOf("alwaysOn", "phoneColors") && !(it.id == "colors" && design.phoneColors == PhoneColors.ALL) }.fold(design) { mix, part ->
        // Digital time is the exception among watch faces, and a date is not always wanted.
        val choices = if (part.id == "display") part.choices.take(1) + part.choices.take(1) + part.choices else part.choices
        choices.random().apply(mix)
    }

@get:StringRes
val FieldSource.label: Int
    get() = when (this) {
        FieldSource.TIME -> R.string.source_time
        FieldSource.DATE -> R.string.source_date
        FieldSource.STEPS -> R.string.source_steps
        FieldSource.HEART_RATE -> R.string.source_heart_rate
        FieldSource.WATCH_BATTERY -> R.string.source_watch_battery
        FieldSource.PHONE_BATTERY -> R.string.source_phone_battery
        FieldSource.BOTH_BATTERIES -> R.string.source_both_batteries
        FieldSource.NEXT_EVENT -> R.string.source_next_event
        FieldSource.SUNRISE_SUNSET -> R.string.source_sunrise_sunset
        FieldSource.NOTIFICATIONS -> R.string.source_notifications
        FieldSource.WORLD_CLOCK -> R.string.source_world_clock
    }

@get:StringRes
val Field.label: Int
    get() = when (this) {
        Field.TOP -> R.string.field_top
        Field.LEFT -> R.string.field_left
        Field.RIGHT -> R.string.field_right
        Field.BOTTOM -> R.string.field_bottom
    }

/** The name of a ready-made look. */
@StringRes
fun templateName(id: String?): Int = when (id) {
    "plain_text" -> R.string.look_plain_text
    "shadow" -> R.string.look_shadow
    "night_line" -> R.string.look_night_line
    "forum" -> R.string.look_forum
    "twilight" -> R.string.look_twilight
    "ink" -> R.string.look_ink
    "workbench" -> R.string.look_workbench
    "stack" -> R.string.look_stack
    "gauge" -> R.string.look_gauge
    "hover" -> R.string.look_hover
    "small_time" -> R.string.look_small_time
    "morning_light" -> R.string.look_morning_light
    "daily" -> R.string.look_daily
    "panorama" -> R.string.look_panorama
    "digits" -> R.string.look_digits
    "grid" -> R.string.look_grid
    "norm" -> R.string.look_norm
    "workshop" -> R.string.look_workshop
    "dome" -> R.string.look_dome
    "playground" -> R.string.look_playground
    "espresso" -> R.string.look_espresso
    "regatta" -> R.string.look_regatta
    "aviator" -> R.string.look_aviator
    "sunrise" -> R.string.look_sunrise
    "vinyl" -> R.string.look_vinyl
    "terminal" -> R.string.look_terminal
    "poster" -> R.string.look_poster
    "time_slice" -> R.string.look_time_slice
    "duet" -> R.string.look_duet
    "candy" -> R.string.look_candy
    else -> R.string.own_look
}
