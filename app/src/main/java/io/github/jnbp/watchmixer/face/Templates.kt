package io.github.jnbp.watchmixer.face

/** A ready-made look. [id] is also part of its string resources: "look_<id>". */
data class Template(val id: String, val design: Design)

object Templates {
    private val dark = Mode.DARK

    val all = listOf(
        Template("plain_text", Design(font = FaceFont.OUTFIT, markers = Markers.TRACK, date = DateStyle.WINDOW_BOTTOM, colors = ColorSets.signal)),
        Template("shadow", Design(numerals = Numerals.NONE, markers = Markers.LONG, surface = Surface.SPLIT, mode = dark, colors = ColorSets.black)),
        Template("night_line", Design(numerals = Numerals.NONE, markers = Markers.LONG, hands = Hands.BATON, mode = dark, colors = ColorSets.signal)),
        Template("forum", Design(numerals = Numerals.ROMAN, font = FaceFont.BODONI, markers = Markers.TRACK, hands = Hands.KITE, colors = ColorSets.paper)),
        Template("twilight", Design(numerals = Numerals.NONE, markers = Markers.BLOCK, hands = Hands.BATON, seconds = Seconds.DOT, surface = Surface.SPLIT, mode = Mode.DAY_NIGHT, colors = ColorSets.stone)),
        Template("ink", Design(numerals = Numerals.NONE, markers = Markers.QUARTERS, hands = Hands.BATON, surface = Surface.SPLIT, mode = Mode.DAY_NIGHT, colors = ColorSets.ink)),
        Template("workbench", Design(numerals = Numerals.NONE, hands = Hands.BATON, date = DateStyle.WINDOW_RIGHT, mode = dark, colors = ColorSets.walnut)),
        Template("stack", Design(display = Display.STACKED, numerals = Numerals.NONE, font = FaceFont.OUTFIT, markers = Markers.NONE, seconds = Seconds.RING, mode = dark, colors = ColorSets.forest)),
        Template("gauge", Design(numerals = Numerals.MINUTES, font = FaceFont.OUTFIT, markers = Markers.NONE, seconds = Seconds.LOOP, colors = ColorSets.stone)),
        Template("hover", Design(numerals = Numerals.NONE, markers = Markers.BLOCK, hands = Hands.FLOATING, date = DateStyle.TEXT, mode = dark, colors = ColorSets.stone)),
        Template("small_time", Design(numerals = Numerals.ARABIC_QUARTERS, markers = Markers.TRACK, hands = Hands.KITE, seconds = Seconds.SMALL_DIAL, colors = ColorSets.copper)),
        Template("morning_light", Design(numerals = Numerals.NONE, markers = Markers.LONG, hands = Hands.BATON, surface = Surface.SPLIT, colors = ColorSets.mist)),
        Template("daily", Design(font = FaceFont.OUTFIT, hands = Hands.BATON, date = DateStyle.WINDOW_BOTTOM, colors = ColorSets.forest)),
        Template("panorama", Design(numerals = Numerals.NONE, markers = Markers.QUARTERS, hands = Hands.NEEDLE, surface = Surface.SPLIT, mode = dark, colors = ColorSets.harbour)),
        Template("digits", Design(display = Display.DIGITAL, numerals = Numerals.NONE, font = FaceFont.OUTFIT, markers = Markers.DOTS, seconds = Seconds.RING, mode = dark, colors = ColorSets.plum)),
        Template("grid", Design(numerals = Numerals.NONE, markers = Markers.DOTS, hands = Hands.BATON, surface = Surface.HOLES, colors = ColorSets.midnight)),
        Template("norm", Design(date = DateStyle.TEXT, colors = ColorSets.mist)),
        Template("workshop", Design(numerals = Numerals.HOURS_24, font = FaceFont.OSWALD, markers = Markers.TRACK, hands = Hands.OUTLINE, mode = dark, colors = ColorSets.lagoon)),
        Template("dome", Design(numerals = Numerals.ROMAN, font = FaceFont.BODONI, markers = Markers.TRACK, hands = Hands.CIRCLE, seconds = Seconds.SMALL_DIAL, surface = Surface.GROOVES, mode = dark, colors = ColorSets.forest)),
        Template("playground", Design(numerals = Numerals.ARABIC_QUARTERS, font = FaceFont.FREDOKA, markers = Markers.DOTS, hands = Hands.BATON, seconds = Seconds.LOOP, mode = Mode.DAY_NIGHT, colors = ColorSets.lagoon)),
        Template("espresso", Design(numerals = Numerals.ROMAN_QUARTERS, font = FaceFont.BODONI, markers = Markers.DOTS, hands = Hands.NEEDLE, mode = dark, colors = ColorSets.walnut)),
        Template("regatta", Design(numerals = Numerals.ARABIC_QUARTERS, font = FaceFont.OSWALD, markers = Markers.BLOCK, hands = Hands.OUTLINE, seconds = Seconds.LOOP, colors = ColorSets.harbour)),
        Template("aviator", Design(font = FaceFont.OSWALD, markers = Markers.LONG, hands = Hands.KITE, mode = dark, colors = ColorSets.black)),
        Template("sunrise", Design(numerals = Numerals.NONE, markers = Markers.QUARTERS, hands = Hands.BATON, seconds = Seconds.DOT, surface = Surface.RAYS, mode = Mode.DAY_NIGHT, colors = ColorSets.copper)),
        Template("vinyl", Design(numerals = Numerals.NONE, markers = Markers.NONE, hands = Hands.FLOATING, seconds = Seconds.LOOP, surface = Surface.GROOVES, mode = dark, colors = ColorSets.signal)),
        Template("terminal", Design(display = Display.DIGITAL, numerals = Numerals.NONE, font = FaceFont.MONO, markers = Markers.FINE, date = DateStyle.TEXT, mode = dark, colors = ColorSets.lagoon)),
        Template("poster", Design(display = Display.STACKED, numerals = Numerals.NONE, font = FaceFont.OSWALD, markers = Markers.NONE, seconds = Seconds.DOT, colors = ColorSets.paper)),
        Template("time_slice", Design(numerals = Numerals.NONE, markers = Markers.DOTS, hands = Hands.STRAIGHT, seconds = Seconds.NONE, surface = Surface.SWEEP, date = DateStyle.WINDOW_BOTTOM, colors = ColorSets.ink)),
        Template("duet", Design(display = Display.BOTH, numerals = Numerals.NONE, font = FaceFont.OUTFIT, markers = Markers.TRACK, hands = Hands.STRAIGHT, mode = dark, colors = ColorSets.midnight)),
        Template("candy", Design(font = FaceFont.FREDOKA, markers = Markers.DOTS, hands = Hands.CIRCLE, seconds = Seconds.RING, surface = Surface.INNER, colors = ColorSets.plum)),
        Template("evening_hills", Design(numerals = Numerals.NONE, markers = Markers.HOURS, hands = Hands.BATON, seconds = Seconds.DOT, surface = Surface.HILLS, mode = Mode.DAY_NIGHT, colors = ColorSets.copper)),
        Template("summit", Design(numerals = Numerals.NONE, font = FaceFont.OUTFIT, markers = Markers.QUARTERS, hands = Hands.SWORD, surface = Surface.MOUNTAINS, extra = Extra.WEATHER, mode = dark, colors = ColorSets.harbour)),
        Template("coast", Design(display = Display.DIGITAL, numerals = Numerals.NONE, font = FaceFont.OUTFIT, markers = Markers.NONE, seconds = Seconds.NONE, surface = Surface.SEA, extra = Extra.WEATHER, mode = Mode.DAY_NIGHT, colors = ColorSets.lagoon)),
        Template("skyline", Design(display = Display.DIGITAL, numerals = Numerals.NONE, font = FaceFont.HEADLINE, markers = Markers.NONE, seconds = Seconds.RING, surface = Surface.CITY, date = DateStyle.TEXT, mode = dark, colors = ColorSets.midnight)),
        Template("energy", Design(font = FaceFont.OUTFIT, markers = Markers.HOURS, hands = Hands.BATON, rim = Rim.BOTH, colors = ColorSets.ink)),
        Template("sunburst", Design(numerals = Numerals.NONE, markers = Markers.DOUBLE, hands = Hands.SWORD, surface = Surface.BRUSHED, date = DateStyle.WINDOW_RIGHT, mode = dark, colors = ColorSets.stone)),
        Template("cabin", Design(numerals = Numerals.ARABIC_QUARTERS, font = FaceFont.BOOK, markers = Markers.DOTS, hands = Hands.ARROW, surface = Surface.WOOD, colors = ColorSets.walnut)),
        Template("moonlight", Design(numerals = Numerals.ROMAN, font = FaceFont.BODONI, markers = Markers.FINE, hands = Hands.NEEDLE, surface = Surface.EDGE, extra = Extra.MOON, mode = dark, colors = ColorSets.ink)),
        Template("week", Design(display = Display.DIGITAL, numerals = Numerals.NONE, font = FaceFont.FUTURE, markers = Markers.NONE, seconds = Seconds.NONE, date = DateStyle.WINDOW_BOTTOM, rim = Rim.DAY, extra = Extra.WEEKDAYS, colors = ColorSets.plum)),
        Template("dots", Design(display = Display.STACKED, numerals = Numerals.NONE, font = FaceFont.DOTS, markers = Markers.NONE, seconds = Seconds.SEGMENTS, surface = Surface.MATRIX, mode = dark, colors = ColorSets.black)),
        Template("dots_hands", Design(display = Display.BOTH, numerals = Numerals.NONE, font = FaceFont.DOTS, markers = Markers.DOTS, colors = ColorSets.signal)),
        Template("console", Design(display = Display.LINES, numerals = Numerals.NONE, font = FaceFont.MONO, markers = Markers.NONE, seconds = Seconds.NONE, rim = Rim.BATTERY, infoStyle = InfoStyle.TEXT, infos = listOf(Info.DATE, Info.BATTERY, Info.STEPS, Info.WEATHER), mode = dark, colors = ColorSets.amber)),
        Template("app_ring", Design(display = Display.HUB, numerals = Numerals.NONE, font = FaceFont.OUTFIT, markers = Markers.NONE, seconds = Seconds.NONE, around = Around.APPS_COLORFUL, infoStyle = InfoStyle.TEXT, mode = dark, colors = ColorSets.black)),
        Template("terrain", Design(display = Display.STACKED, numerals = Numerals.NONE, font = FaceFont.OSWALD, markers = Markers.NONE, seconds = Seconds.DIGITS, surface = Surface.TERRAIN, mode = dark, colors = ColorSets.clay)),
        Template("sprint", Design(display = Display.STACKED, numerals = Numerals.NONE, font = FaceFont.OSWALD, markers = Markers.NONE, seconds = Seconds.NONE, rim = Rim.BOTH, digitLook = DigitLook.SHADOW, mode = dark, colors = ColorSets.glacier)),
        Template("modules", Design(display = Display.SIDE, numerals = Numerals.NONE, font = FaceFont.OUTFIT, markers = Markers.NONE, seconds = Seconds.NONE, infoStyle = InfoStyle.CIRCLES, mode = dark, colors = ColorSets.glacier)),
        Template("window", Design(numerals = Numerals.NONE, font = FaceFont.OUTFIT, markers = Markers.LONG, hands = Hands.BATON, seconds = Seconds.SMALL_DIAL, infoStyle = InfoStyle.CIRCLES, infos = listOf(Info.TEMPERATURE, Info.NONE, Info.NONE, Info.NONE), mode = dark, colors = ColorSets.midnight)),
        Template("tool", Design(numerals = Numerals.ARABIC, font = FaceFont.OSWALD, markers = Markers.FINE, hands = Hands.BATON, around = Around.HOURS_24, rim = Rim.BOTH, numeralSize = Scale.LARGE, mode = dark, colors = ColorSets.walnut)),
        Template("blossom", Design(numerals = Numerals.NONE, markers = Markers.NONE, hands = Hands.BATON, seconds = Seconds.NONE, surface = Surface.BLOSSOM, mode = dark, colors = ColorSets.copper)),
        Template("daylight", Design(display = Display.DIGITAL, numerals = Numerals.NONE, font = FaceFont.OUTFIT, markers = Markers.NONE, seconds = Seconds.NONE, surface = Surface.DAYLIGHT, around = Around.HOURS_24, mode = dark, colors = ColorSets.glacier)),
        Template("full_moon", Design(display = Display.DIGITAL, numerals = Numerals.NONE, font = FaceFont.OUTFIT, markers = Markers.NONE, seconds = Seconds.NONE, surface = Surface.FULL_MOON, mode = dark, colors = ColorSets.black)),
        Template("crystal", Design(display = Display.PANEL, numerals = Numerals.NONE, font = FaceFont.SEGMENTS, markers = Markers.FINE, seconds = Seconds.DIGITS, infoStyle = InfoStyle.TEXT, mode = dark, colors = ColorSets.glass)),
        Template("forecast", Design(numerals = Numerals.NONE, font = FaceFont.OUTFIT, markers = Markers.NONE, hands = Hands.BATON, handLength = Scale.SMALL, around = Around.WEATHER, mode = dark, colors = ColorSets.harbour)),
        Template("four", Design(display = Display.QUARTET, numerals = Numerals.NONE, font = FaceFont.FREDOKA, markers = Markers.NONE, seconds = Seconds.NONE, digitLook = DigitLook.COLORFUL, infoStyle = InfoStyle.ARC, mode = dark, colors = ColorSets.black)),
        Template("dawn", Design(numerals = Numerals.NONE, markers = Markers.PEARLS, hands = Hands.FLOATING, surface = Surface.GRADIENT, mode = Mode.DAY_NIGHT, colors = ColorSets.copper)),
    )

    fun byId(id: String): Template? = all.firstOrNull { it.id == id }
}
