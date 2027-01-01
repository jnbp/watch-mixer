package io.github.jnbp.watchmixer.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.face.AlwaysOn
import io.github.jnbp.watchmixer.face.Around
import io.github.jnbp.watchmixer.face.Bezel
import io.github.jnbp.watchmixer.face.ColorSets
import io.github.jnbp.watchmixer.face.DateStyle
import io.github.jnbp.watchmixer.face.Design
import io.github.jnbp.watchmixer.face.DigitLook
import io.github.jnbp.watchmixer.face.Display
import io.github.jnbp.watchmixer.face.Extra
import io.github.jnbp.watchmixer.face.FaceFont
import io.github.jnbp.watchmixer.face.Field
import io.github.jnbp.watchmixer.face.FieldSource
import io.github.jnbp.watchmixer.face.FieldValues
import io.github.jnbp.watchmixer.face.Hands
import io.github.jnbp.watchmixer.face.Info
import io.github.jnbp.watchmixer.face.InfoStyle
import io.github.jnbp.watchmixer.face.Markers
import io.github.jnbp.watchmixer.face.Mode
import io.github.jnbp.watchmixer.face.Numerals
import io.github.jnbp.watchmixer.face.PhoneColors
import io.github.jnbp.watchmixer.face.Rim
import io.github.jnbp.watchmixer.face.Scene
import io.github.jnbp.watchmixer.face.Seconds
import io.github.jnbp.watchmixer.face.Surface
import io.github.jnbp.watchmixer.face.Template
import io.github.jnbp.watchmixer.face.Templates
import io.github.jnbp.watchmixer.face.TimePlace
import java.time.LocalDate
import java.time.ZonedDateTime

class Choice(@param:StringRes val label: Int, val isIn: (Design) -> Boolean, val apply: (Design) -> Design) {
    /** Without hands the resting watch has other things to show. */
    @StringRes
    fun labelFor(design: Design): Int = if (design.display in setOf(Display.ANALOG, Display.BOTH, Display.REGULATOR)) label else when (label) {
        R.string.always_on_outline -> R.string.always_on_whole
        R.string.always_on_hands -> R.string.always_on_time
        R.string.always_on_markers, R.string.always_on_numerals -> R.string.always_on_time_colors
        else -> label
    }
}

/** One reel of the mixer: a part of the watch face with all its variants. */
class Part(val id: String, @param:DrawableRes val icon: Int, @param:StringRes val title: Int, val choices: List<Choice>)

private fun <T> part(id: String, @DrawableRes icon: Int, @StringRes title: Int, get: (Design) -> T, set: Design.(T) -> Design, vararg choices: Pair<T, Int>) =
    Part(id, icon, title, choices.map { (value, label) -> Choice(label, { get(it) == value }, { it.set(value) }) })

/** Without values there would be holes in these displays. */
private val NEEDY = setOf(Display.SIDE, Display.STEP, Display.BANNER, Display.CARDS, Display.ARCH)

val parts: List<Part> = listOf(
    part(
        "display", R.drawable.ic_display, R.string.part_display, Design::display,
        // Beside the time there would be nothing without values. They go again with the display.
        {
            copy(
                display = it,
                infoStyle = if (it in NEEDY && infoStyle == InfoStyle.NONE) InfoStyle.CIRCLES
                else if (display in NEEDY && it !in NEEDY && infoStyle == InfoStyle.CIRCLES && infos == Design.INFOS) InfoStyle.NONE else infoStyle,
            )
        },
        Display.ANALOG to R.string.display_analog, Display.DIGITAL to R.string.display_digital,
        Display.STACKED to R.string.display_stacked, Display.BOTH to R.string.display_both,
        Display.SIDE to R.string.display_side, Display.QUARTET to R.string.display_quartet, Display.LINES to R.string.display_lines,
        Display.PANEL to R.string.display_panel, Display.HUB to R.string.display_hub,
        Display.DISCS to R.string.display_discs,
        Display.REGULATOR to R.string.display_regulator,
        Display.INSTRUMENT to R.string.display_instrument,
        Display.BITS to R.string.display_bits,
        Display.STEP to R.string.display_step,
        Display.BANNER to R.string.display_banner,
        Display.CARDS to R.string.display_cards,
        Display.ARCH to R.string.display_arch,
    ),
    part(
        "hands", R.drawable.ic_hands, R.string.part_hands, Design::hands, { copy(hands = it) },
        Hands.STRAIGHT to R.string.hands_straight, Hands.BATON to R.string.hands_baton, Hands.FLOATING to R.string.hands_floating,
        Hands.NEEDLE to R.string.hands_needle, Hands.OUTLINE to R.string.hands_outline, Hands.KITE to R.string.hands_kite,
        Hands.CIRCLE to R.string.hands_circle, Hands.SWORD to R.string.hands_sword, Hands.ARROW to R.string.hands_arrow,
        Hands.LEAF to R.string.hands_leaf,
        Hands.SYRINGE to R.string.hands_syringe,
        Hands.INLAID to R.string.hands_inlaid,
        Hands.BROAD to R.string.hands_broad,
        Hands.CAPSULE to R.string.hands_capsule,
        Hands.ORBIT to R.string.hands_orbit,
    ),
    part(
        "numerals", R.drawable.ic_numerals, R.string.part_numerals, Design::numerals, { copy(numerals = it) },
        Numerals.ARABIC to R.string.numerals_arabic, Numerals.ARABIC_QUARTERS to R.string.numerals_arabic_quarters,
        Numerals.ROMAN to R.string.numerals_roman, Numerals.ROMAN_QUARTERS to R.string.numerals_roman_quarters,
        Numerals.MINUTES to R.string.numerals_minutes, Numerals.HOURS_24 to R.string.numerals_hours_24,
        Numerals.EVEN to R.string.numerals_even,
        Numerals.RADIAL to R.string.numerals_radial,
        Numerals.CALIFORNIA to R.string.numerals_california,
        Numerals.ROMAN_EDGE to R.string.numerals_roman_edge,
        Numerals.NONE to R.string.none,
    ),
    part(
        "font", R.drawable.ic_font, R.string.part_font, Design::font, { copy(font = it) },
        FaceFont.JOST to R.string.font_jost, FaceFont.OUTFIT to R.string.font_outfit, FaceFont.BODONI to R.string.font_bodoni,
        FaceFont.OSWALD to R.string.font_oswald, FaceFont.MONO to R.string.font_mono, FaceFont.FREDOKA to R.string.font_fredoka,
        FaceFont.SALON to R.string.font_salon, FaceFont.GROTESK to R.string.font_grotesk, FaceFont.HEADLINE to R.string.font_headline,
        FaceFont.FUTURE to R.string.font_future, FaceFont.DISCO to R.string.font_disco, FaceFont.HANDWRITING to R.string.font_handwriting,
        FaceFont.FINE to R.string.font_fine, FaceFont.BOLD to R.string.font_bold, FaceFont.ANGULAR to R.string.font_angular,
        FaceFont.COCKPIT to R.string.font_cockpit, FaceFont.PIXEL to R.string.font_pixel, FaceFont.ROUND to R.string.font_round,
        FaceFont.BOOK to R.string.font_book, FaceFont.LINES to R.string.font_lines, FaceFont.TALL to R.string.font_tall,
        FaceFont.DOTS to R.string.font_dots, FaceFont.SEGMENTS to R.string.font_segments,
    ),
    part(
        "digitLook", R.drawable.ic_digits, R.string.part_digit_look, Design::digitLook, { copy(digitLook = it) },
        DigitLook.PLAIN to R.string.digits_plain, DigitLook.SHADOW to R.string.digits_shadow, DigitLook.COLORFUL to R.string.digits_colorful,
        DigitLook.GLOW to R.string.digits_glow, DigitLook.CONTOUR to R.string.digits_contour, DigitLook.SLATS to R.string.digits_slats,
    ),
    part(
        "markers", R.drawable.ic_markers, R.string.part_markers, Design::markers, { copy(markers = it) },
        Markers.FINE to R.string.markers_fine, Markers.TRACK to R.string.markers_track, Markers.LONG to R.string.markers_long,
        Markers.BLOCK to R.string.markers_block, Markers.DOTS to R.string.markers_dots, Markers.QUARTERS to R.string.markers_quarters,
        Markers.HOURS to R.string.markers_hours, Markers.DOUBLE to R.string.markers_double, Markers.PEARLS to R.string.markers_pearls,
        Markers.DASHES to R.string.markers_dashes,
        Markers.LUME to R.string.markers_lume,
        Markers.APPLIED to R.string.markers_applied,
        Markers.SECTOR to R.string.markers_sector,
        Markers.DENSE to R.string.markers_dense,
        Markers.NONE to R.string.none,
    ),
    part(
        "surface", R.drawable.ic_surface, R.string.part_surface, Design::surface, { copy(surface = it) },
        Surface.PLAIN to R.string.surface_plain, Surface.SPLIT to R.string.surface_split, Surface.RAYS to R.string.surface_rays,
        Surface.INNER to R.string.surface_inner, Surface.HOLES to R.string.surface_holes, Surface.GROOVES to R.string.surface_grooves,
        Surface.SWEEP to R.string.surface_sweep, Surface.GRADIENT to R.string.surface_gradient, Surface.EDGE to R.string.surface_edge,
        Surface.BRUSHED to R.string.surface_brushed, Surface.WOOD to R.string.surface_wood, Surface.HILLS to R.string.surface_hills,
        Surface.MOUNTAINS to R.string.surface_mountains, Surface.SEA to R.string.surface_sea, Surface.CITY to R.string.surface_city,
        Surface.TERRAIN to R.string.surface_terrain, Surface.BLOSSOM to R.string.surface_blossom, Surface.DAYLIGHT to R.string.surface_daylight,
        Surface.FULL_MOON to R.string.surface_full_moon, Surface.MATRIX to R.string.surface_matrix,
        Surface.FAN to R.string.surface_fan,
        Surface.SWIRL to R.string.surface_swirl,
        Surface.BUBBLES to R.string.surface_bubbles,
        Surface.SPRAY to R.string.surface_spray,
        Surface.WAVES to R.string.surface_waves,
        Surface.STRIPES to R.string.surface_stripes,
        Surface.HAMMERED to R.string.surface_hammered,
        Surface.STARS to R.string.surface_stars,
        Surface.FLOWERS to R.string.surface_flowers,
        Surface.SMOKE to R.string.surface_smoke,
        Surface.DUO to R.string.surface_duo,
        Surface.GEARS to R.string.surface_gears,
        Surface.GLOW to R.string.surface_glow,
        Surface.SHIMMER to R.string.surface_shimmer,
    ),
    part(
        "colors", R.drawable.ic_colors, R.string.part_colors, { it.colors.id },
        // The colours of the phone would hide this choice, so they step back to nothing.
        { id -> copy(colors = ColorSets.byId(id) ?: colors, phoneColors = if (phoneColors == PhoneColors.ALL) PhoneColors.OFF else phoneColors) },
        "ink" to R.string.colors_ink, "mist" to R.string.colors_mist, "midnight" to R.string.colors_midnight, "forest" to R.string.colors_forest,
        "copper" to R.string.colors_copper, "lagoon" to R.string.colors_lagoon, "plum" to R.string.colors_plum, "stone" to R.string.colors_stone,
        "paper" to R.string.colors_paper, "signal" to R.string.colors_signal, "walnut" to R.string.colors_walnut, "black" to R.string.colors_black,
        "harbour" to R.string.colors_harbour, "glacier" to R.string.colors_glacier, "clay" to R.string.colors_clay, "amber" to R.string.colors_amber,
        "glass" to R.string.colors_glass, "mono" to R.string.colors_mono, "liquid" to R.string.colors_liquid, "gold" to R.string.colors_gold,
        "steel" to R.string.colors_steel, "ember" to R.string.colors_ember, "deep" to R.string.colors_deep, "olive" to R.string.colors_olive, "salmon" to R.string.colors_salmon,
        "petrol" to R.string.colors_petrol, "bottle" to R.string.colors_bottle, "cherry" to R.string.colors_cherry, "violet" to R.string.colors_violet, "champagne" to R.string.colors_champagne, "rose" to R.string.colors_rose, "bronze" to R.string.colors_bronze, "sky" to R.string.colors_sky, "avocado" to R.string.colors_avocado, "sunset" to R.string.colors_sunset,
        "moss" to R.string.colors_moss, "iris" to R.string.colors_iris, "aqua" to R.string.colors_aqua, "coral" to R.string.colors_coral, "tangerine" to R.string.colors_tangerine, "mint" to R.string.colors_mint,
    ),
    part(
        "phoneColors", R.drawable.ic_phone, R.string.part_phone_colors, Design::phoneColors, { copy(phoneColors = it) },
        PhoneColors.OFF to R.string.off, PhoneColors.ACCENTS to R.string.phone_colors_accents, PhoneColors.ALL to R.string.phone_colors_all,
    ),
    part(
        "seconds", R.drawable.ic_seconds, R.string.part_seconds, Design::seconds, { copy(seconds = it) },
        Seconds.HAND to R.string.seconds_hand, Seconds.RING to R.string.seconds_ring, Seconds.SEGMENTS to R.string.seconds_segments, Seconds.DOT to R.string.seconds_dot,
        Seconds.SMALL_DIAL to R.string.seconds_small_dial, Seconds.LOOP to R.string.seconds_loop, Seconds.BEAM to R.string.seconds_beam, Seconds.DIGITS to R.string.seconds_digits, Seconds.NONE to R.string.none,
    ),
    part(
        "rim", R.drawable.ic_rim, R.string.part_rim, Design::rim, { copy(rim = it) },
        Rim.NONE to R.string.none, Rim.BATTERY to R.string.rim_battery, Rim.STEPS to R.string.rim_steps, Rim.BOTH to R.string.rim_both,
        Rim.DAY to R.string.rim_day,
    ),
    part(
        "bezel", R.drawable.ic_bezel, R.string.part_bezel, Design::bezel, { copy(bezel = it) },
        Bezel.NONE to R.string.none, Bezel.DIVER to R.string.markers_lume, Bezel.MINUTES to R.string.numerals_minutes, Bezel.DAY_NIGHT to R.string.bezel_day_night,
        Bezel.MONTH to R.string.bezel_month, Bezel.WHEEL to R.string.bezel_wheel,
    ),
    // Holds a text field instead of variants.
    Part("inscription", R.drawable.ic_inscription, R.string.part_inscription, emptyList()),
    part(
        "around", R.drawable.ic_around, R.string.part_around, Design::around, { copy(around = it) },
        Around.NONE to R.string.none, Around.HOURS_24 to R.string.around_hours_24, Around.WEATHER to R.string.around_weather,
        Around.APPS to R.string.around_apps, Around.APPS_COLORFUL to R.string.around_apps_colorful,
    ),
    part(
        "infos", R.drawable.ic_infos, R.string.part_infos, Design::infoStyle, { copy(infoStyle = it) },
        InfoStyle.NONE to R.string.none, InfoStyle.CIRCLES to R.string.infos_circles, InfoStyle.TEXT to R.string.infos_text, InfoStyle.ARC to R.string.infos_arc,
        InfoStyle.DIALS to R.string.infos_dials, InfoStyle.DIALS_STRONG to R.string.infos_dials_strong,
        InfoStyle.GAUGES to R.string.infos_gauges, InfoStyle.TILES to R.string.infos_tiles, InfoStyle.RIMS to R.string.infos_rims,
    ),
    // Holds the places and what can go there.
    Part("fields", R.drawable.ic_watch, R.string.fields, emptyList()),
    part(
        "extra", R.drawable.ic_extra, R.string.part_extra, Design::extra, { copy(extra = it) },
        Extra.NONE to R.string.none, Extra.WEATHER to R.string.extra_weather, Extra.MOON to R.string.extra_moon, Extra.WEEKDAYS to R.string.extra_weekdays, Extra.FORECAST to R.string.extra_forecast,
    ),
    part(
        "date", R.drawable.ic_date, R.string.part_date, Design::date, { copy(date = it) },
        DateStyle.NONE to R.string.none, DateStyle.WINDOW_RIGHT to R.string.date_window_right, DateStyle.WINDOW_BOTTOM to R.string.date_window_bottom,
        DateStyle.TEXT to R.string.date_text, DateStyle.LARGE to R.string.date_large,
    ),
    part(
        "mode", R.drawable.ic_mode, R.string.part_mode, Design::mode, { copy(mode = it) },
        Mode.LIGHT to R.string.mode_light, Mode.DARK to R.string.mode_dark, Mode.DAY_NIGHT to R.string.mode_day_night,
    ),
    part(
        "alwaysOn", R.drawable.ic_rest, R.string.part_always_on, Design::alwaysOn, { copy(alwaysOn = it) },
        AlwaysOn.OUTLINE to R.string.always_on_outline, AlwaysOn.HANDS to R.string.always_on_hands, AlwaysOn.MARKERS to R.string.always_on_markers,
        AlwaysOn.NUMERALS to R.string.always_on_numerals, AlwaysOn.DIGITAL to R.string.display_digital, AlwaysOn.COLOR to R.string.always_on_color,
    ),
)

/** The places the time can take on this display, with their names. */
val Design.timePlaces: List<Pair<TimePlace, Int>> get() = listOf(
    TimePlace.MIDDLE to R.string.place_middle, TimePlace.LEFT to R.string.field_left, TimePlace.RIGHT to R.string.field_right,
    TimePlace.TOP to R.string.field_top, TimePlace.BOTTOM to R.string.field_bottom,
).filter { (place, _) ->
    if (display == Display.BOTH) place == TimePlace.TOP || place == TimePlace.BOTTOM else copy(timePlace = place).timeAt == place
}.takeIf { it.size > 1 }.orEmpty()

/** Whether any choice of this part would change what [draw] makes of [design]. A dial without hands has no use for their shapes. */
fun Part.matters(design: Design, draw: (Design) -> Scene): Boolean {
    if (id == "fields") return design.copy(showFields = true).fieldsShown
    // Only the drawing knows whether there is a place for words.
    if (id == "inscription") return draw(design.copy(inscription = "A")) != draw(design.copy(inscription = "B"))
    // These lead to everything else, or hold more than their choices.
    if (id in setOf("display", "surface", "colors", "infos")) return true
    val now = draw(design)
    return choices.any { draw(it.apply(design)) != now }
}

/** The choices that differ from each other on this dial. Of several that look the same, the chosen one stays, or the plainest. */
fun Part.different(design: Design, draw: (Design) -> Scene): List<Choice> {
    // By day these can look the same and still be different.
    if (id in setOf("display", "mode", "phoneColors", "colors", "font", "surface")) return choices
    // Without values every style would look the same, and there would be no way back to them.
    val filled = if (id == "infos") design.copy(infos = List(design.infos.size) { Info.BATTERY }) else design
    val kept = choices.groupBy { draw(it.apply(filled)) }.values.map { same ->
        same.firstOrNull { it.isIn(design) } ?: same.firstOrNull { it.label == R.string.none } ?: same.firstOrNull { it.label == R.string.infos_arc && design.display == Display.QUARTET } ?: same.first()
    }
    return choices.filter { it in kept }
}

/** A new mix in which the parts named in [locked] stay. */
fun shuffle(design: Design, locked: Set<String>): Design =
    parts.filter { it.id !in locked && it.id !in setOf("alwaysOn", "phoneColors", "inscription", "fields") && !(it.id == "colors" && design.phoneColors == PhoneColors.ALL) }.fold(design) { mix, part ->
        // Digital time is the exception among watch faces, and the additions are not always wanted.
        val choices = if (part.id in setOf("display", "digitLook", "rim", "bezel", "around", "infos", "extra")) List(part.choices.size) { part.choices.first() } + part.choices else part.choices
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
        FieldSource.OWN_TEXT -> R.string.source_own_text
        FieldSource.COUNTDOWN -> R.string.source_countdown
        FieldSource.OWN_DATE -> R.string.source_own_date
        FieldSource.SECOND_ZONE -> R.string.source_second_zone
        FieldSource.COUNTER -> R.string.source_counter
        FieldSource.MOON -> R.string.extra_moon
        FieldSource.PHOTO -> R.string.surface_photo
        FieldSource.TEMPERATURE -> R.string.source_temperature
    }

/** The sources by subject, as the page of the watch offers them. Null stands for an empty field. */
enum class SourceGroup(@param:StringRes val title: Int, vararg val sources: FieldSource?) {
    BATTERY(R.string.fields_battery, FieldSource.WATCH_BATTERY, FieldSource.PHONE_BATTERY, FieldSource.BOTH_BATTERIES, FieldSource.TEMPERATURE),
    TIME(
        R.string.fields_time, FieldSource.DATE, FieldSource.OWN_DATE, FieldSource.NEXT_EVENT, FieldSource.COUNTDOWN,
        FieldSource.TIME, FieldSource.WORLD_CLOCK, FieldSource.SECOND_ZONE,
    ),
    MOVE(R.string.fields_move, FieldSource.STEPS, FieldSource.HEART_RATE, FieldSource.COUNTER),
    MORE(R.string.fields_more, FieldSource.SUNRISE_SUNSET, FieldSource.MOON, FieldSource.NOTIFICATIONS, FieldSource.OWN_TEXT, FieldSource.PHOTO, null),
}

/** The name under a small picture, next to others of the same subject. */
@get:StringRes
val FieldSource.shortLabel: Int
    get() = when (this) {
        FieldSource.WATCH_BATTERY -> R.string.short_watch_battery
        FieldSource.PHONE_BATTERY -> R.string.short_phone_battery
        FieldSource.BOTH_BATTERIES -> R.string.short_both_batteries
        FieldSource.TEMPERATURE -> R.string.short_temperature
        FieldSource.OWN_DATE -> R.string.short_own_date
        FieldSource.SUNRISE_SUNSET -> R.string.short_sun
        FieldSource.NOTIFICATIONS -> R.string.short_notifications
        else -> label
    }

/** What the preview shows for a source, with what the user has set for it. */
fun FieldSource.sample(values: FieldValues): String = when (this) {
    FieldSource.TIME -> "10:08"
    FieldSource.DATE -> LocalDate.now().dayOfMonth.toString()
    FieldSource.STEPS -> "4512"
    FieldSource.HEART_RATE -> "72"
    FieldSource.WATCH_BATTERY -> "64"
    FieldSource.PHONE_BATTERY -> "82"
    FieldSource.BOTH_BATTERIES -> "64 82"
    FieldSource.NEXT_EVENT -> "14:30"
    FieldSource.SUNRISE_SUNSET -> "16:04"
    FieldSource.NOTIFICATIONS -> "3"
    FieldSource.WORLD_CLOCK -> "04:08"
    FieldSource.OWN_TEXT -> values.text.ifEmpty { "Abc" }
    FieldSource.COUNTDOWN -> values.daysLeft(LocalDate.now())?.toString() ?: "12"
    FieldSource.OWN_DATE -> values.dateText(LocalDate.now())
    FieldSource.SECOND_ZONE -> values.zoneText(ZonedDateTime.now().withHour(10).withMinute(8))
    FieldSource.COUNTER -> "3"
    FieldSource.MOON, FieldSource.PHOTO -> ""
    FieldSource.TEMPERATURE -> "31°"
}

@get:StringRes
val Info.label: Int
    get() = when (this) {
        Info.NONE -> R.string.none
        Info.DATE -> R.string.info_date
        Info.MONTH -> R.string.info_month
        Info.BATTERY -> R.string.rim_battery
        Info.STEPS -> R.string.source_steps
        Info.TEMPERATURE -> R.string.info_temperature
        Info.WEATHER -> R.string.extra_weather
        Info.SECONDS -> R.string.part_seconds
        Info.TIME -> R.string.info_time
    }

/** The symbol above the text of a field, like the watch shows it. */
@get:DrawableRes
val FieldSource.icon: Int?
    get() = when (this) {
        FieldSource.STEPS -> R.drawable.ic_steps
        FieldSource.HEART_RATE -> R.drawable.ic_heart
        FieldSource.NEXT_EVENT -> R.drawable.ic_date
        FieldSource.SUNRISE_SUNSET -> R.drawable.ic_sun
        FieldSource.NOTIFICATIONS -> R.drawable.ic_bell
        FieldSource.COUNTDOWN -> R.drawable.ic_countdown
        FieldSource.SECOND_ZONE -> R.drawable.ic_zone
        FieldSource.COUNTER -> R.drawable.ic_counter
        FieldSource.TEMPERATURE -> R.drawable.ic_temperature
        else -> null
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
    "evening_hills" -> R.string.look_evening_hills
    "summit" -> R.string.look_summit
    "coast" -> R.string.look_coast
    "skyline" -> R.string.look_skyline
    "energy" -> R.string.look_energy
    "sunburst" -> R.string.look_sunburst
    "cabin" -> R.string.look_cabin
    "moonlight" -> R.string.look_moonlight
    "week" -> R.string.look_week
    "dawn" -> R.string.look_dawn
    "dots" -> R.string.look_dots
    "dots_hands" -> R.string.look_dots_hands
    "console" -> R.string.look_console
    "app_ring" -> R.string.look_app_ring
    "terrain" -> R.string.look_terrain
    "sprint" -> R.string.look_sprint
    "modules" -> R.string.look_modules
    "window" -> R.string.look_window
    "tool" -> R.string.look_tool
    "blossom" -> R.string.look_blossom
    "daylight" -> R.string.look_daylight
    "full_moon" -> R.string.look_full_moon
    "crystal" -> R.string.look_crystal
    "forecast" -> R.string.look_forecast
    "four" -> R.string.look_four
    "liquid" -> R.string.look_liquid
    "gilded" -> R.string.look_gilded
    "steel" -> R.string.look_steel
    "ember" -> R.string.look_ember
    "raster" -> R.string.look_raster
    "perforated" -> R.string.look_perforated
    "outpost" -> R.string.look_outpost
    "orbit" -> R.string.look_orbit
    "reef" -> R.string.look_reef
    "pit_stop" -> R.string.look_pit_stop
    "atelier" -> R.string.look_atelier
    "salmon" -> R.string.look_salmon
    "jetty" -> R.string.look_jetty
    "field" -> R.string.look_field
    "platform" -> R.string.look_platform
    "studio" -> R.string.look_studio
    "timekeeper" -> R.string.look_timekeeper
    "whisper" -> R.string.look_whisper
    "half_and_half" -> R.string.look_half_and_half
    "gala" -> R.string.look_gala
    "fir_green" -> R.string.look_fir_green
    "cherry" -> R.string.look_cherry
    "toast" -> R.string.look_toast
    "smoke" -> R.string.look_smoke
    "sector" -> R.string.look_sector
    "opera" -> R.string.look_opera
    "pearl" -> R.string.look_pearl
    "depth" -> R.string.look_depth
    "wreck" -> R.string.look_wreck
    "long_haul" -> R.string.look_long_haul
    "cockpit" -> R.string.look_cockpit
    "panda" -> R.string.look_panda
    "runway" -> R.string.look_runway
    "rally" -> R.string.look_rally
    "coast_road" -> R.string.look_coast_road
    "bright_minute" -> R.string.look_bright_minute
    "metal_fan" -> R.string.look_metal_fan
    "violet_fan" -> R.string.look_violet_fan
    "current" -> R.string.look_current
    "breath" -> R.string.look_breath
    "sparkle" -> R.string.look_sparkle
    "dune" -> R.string.look_dune
    "goldsmith" -> R.string.look_goldsmith
    "tower" -> R.string.look_tower
    "apricot" -> R.string.look_apricot
    "newspaper" -> R.string.look_newspaper
    "gold_duo" -> R.string.look_gold_duo
    "teal_duo" -> R.string.look_teal_duo
    "field_unit" -> R.string.look_field_unit
    "blue_frame" -> R.string.look_blue_frame
    "negative" -> R.string.look_negative
    "night_sky" -> R.string.look_night_sky
    "magnolia" -> R.string.look_magnolia
    "calendar" -> R.string.look_calendar
    "month_ring" -> R.string.look_month_ring
    "dashboard" -> R.string.look_dashboard
    "turntable" -> R.string.look_turntable
    "dial_plate" -> R.string.look_dial_plate
    "regulator" -> R.string.look_regulator
    "night_regulator" -> R.string.look_night_regulator
    "clockwork" -> R.string.look_clockwork
    "freewheel" -> R.string.look_freewheel
    "fortune" -> R.string.look_fortune
    "carousel" -> R.string.look_carousel
    "avocado" -> R.string.look_avocado
    "capsule" -> R.string.look_capsule
    "four_winds" -> R.string.look_four_winds
    "base_camp" -> R.string.look_base_camp
    "head_torch" -> R.string.look_head_torch
    "cloister" -> R.string.look_cloister
    "fine_line" -> R.string.look_fine_line
    "chapter" -> R.string.look_chapter
    "within_reach" -> R.string.look_within_reach
    "all_around" -> R.string.look_all_around
    "broadside" -> R.string.look_broadside
    "good_hand" -> R.string.look_good_hand
    "outlook" -> R.string.look_outlook
    "trio" -> R.string.look_trio
    "four_rooms" -> R.string.look_four_rooms
    "lantern" -> R.string.look_lantern
    "contour" -> R.string.look_contour
    "louvre" -> R.string.look_louvre
    "staircase" -> R.string.look_staircase
    "mezzanine" -> R.string.look_mezzanine
    "lighthouse" -> R.string.look_lighthouse
    "wide_screen" -> R.string.look_wide_screen
    "archway" -> R.string.look_archway
    "ones_and_zeros" -> R.string.look_ones_and_zeros
    "punch_card" -> R.string.look_punch_card
    "moons" -> R.string.look_moons
    "satellites" -> R.string.look_satellites
    "interference" -> R.string.look_interference
    "pleats" -> R.string.look_pleats
    "afterglow" -> R.string.look_afterglow
    "polar_night" -> R.string.look_polar_night
    "scoreboard" -> R.string.look_scoreboard
    "fairy_lights" -> R.string.look_fairy_lights
    "bubblegum" -> R.string.look_bubblegum
    "lollipop" -> R.string.look_lollipop
    "double_core" -> R.string.look_double_core
    else -> R.string.own_look
}

/** The ready-made looks by subject. Each belongs to exactly one, and the last holds all of them. */
enum class Mood(@param:StringRes val title: Int, private vararg val ids: String) {
    PLAIN(R.string.mood_plain, "plain_text", "studio", "night_line", "timekeeper", "workbench", "whisper", "norm", "daily", "grid", "energy", "gauge", "platform", "vinyl", "cabin", "double_core"),
    ELEGANT(R.string.mood_elegant, "dome", "gala", "forum", "fir_green", "sunburst", "cherry", "moonlight", "toast", "small_time", "smoke", "espresso", "sector", "atelier", "opera", "salmon", "pearl", "jetty", "goldsmith", "window", "cloister", "fine_line", "chapter"),
    SPORT(R.string.mood_sport, "depth", "reef", "pit_stop", "wreck", "aviator", "long_haul", "regatta", "cockpit", "field", "panda", "runway", "workshop", "rally", "tool", "coast_road", "bright_minute", "capsule", "four_winds", "base_camp", "head_torch"),
    LIGHT(R.string.mood_light, "ink", "half_and_half", "shadow", "metal_fan", "morning_light", "violet_fan", "panorama", "current", "twilight", "breath", "time_slice", "sparkle", "hover", "interference", "pleats", "afterglow"),
    DIGITAL(R.string.mood_digital, "digits", "tower", "four", "apricot", "stack", "newspaper", "poster", "sprint", "terminal", "week", "duet", "lantern", "contour", "louvre", "staircase", "mezzanine", "lighthouse", "wide_screen"),
    RETRO(R.string.mood_retro, "crystal", "gold_duo", "raster", "teal_duo", "liquid", "field_unit", "gilded", "blue_frame", "dots", "negative", "steel", "perforated", "ember", "outpost", "orbit", "dots_hands", "scoreboard", "fairy_lights"),
    NATURE(R.string.mood_nature, "terrain", "dune", "summit", "night_sky", "full_moon", "magnolia", "evening_hills", "coast", "skyline", "blossom", "daylight", "sunrise", "dawn", "polar_night"),
    VALUES(R.string.mood_values, "modules", "calendar", "app_ring", "month_ring", "forecast", "dashboard", "console", "within_reach", "all_around", "broadside", "good_hand", "outlook", "trio", "four_rooms"),
    SPECIAL(R.string.mood_special, "turntable", "dial_plate", "regulator", "night_regulator", "clockwork", "freewheel", "archway", "ones_and_zeros", "punch_card", "moons", "satellites"),
    PLAYFUL(R.string.mood_playful, "candy", "fortune", "playground", "carousel", "avocado", "bubblegum", "lollipop"),
    ALL(R.string.mood_all),
    ;

    val templates: List<Template> get() = if (this == ALL) entries.flatMap { mood -> mood.ids.mapNotNull { Templates.byId(it) } } else ids.mapNotNull { Templates.byId(it) }

    /** The look that stands for the subject. */
    val face: Template get() = if (this == ALL) Templates.byId("ink")!! else templates.first()
}

/** What the page with all looks can be narrowed down to. */
enum class Filter(@param:StringRes val title: Int, val fits: (Design) -> Boolean) {
    HANDS(R.string.filter_hands, { it.display in setOf(Display.ANALOG, Display.BOTH, Display.REGULATOR) }),
    DIGITS(R.string.filter_digits, { it.display != Display.ANALOG }),
    BRIGHT(R.string.mode_light, { it.mode != Mode.DARK }),
    DARK(R.string.mode_dark, { it.mode == Mode.DARK }),
    VALUES(R.string.filter_values, { it.infoStyle != InfoStyle.NONE || it.rim in setOf(Rim.BATTERY, Rim.STEPS, Rim.BOTH) || it.extra == Extra.WEATHER || it.extra == Extra.FORECAST || it.around == Around.WEATHER }),
}
