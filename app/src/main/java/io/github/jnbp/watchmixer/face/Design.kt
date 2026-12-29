package io.github.jnbp.watchmixer.face

enum class Display { ANALOG, DIGITAL, STACKED, BOTH }

enum class Numerals { ARABIC, ARABIC_QUARTERS, ROMAN, ROMAN_QUARTERS, MINUTES, HOURS_24, NONE }

/** [resource] is the name of the font file, both in the app and in the watch face package. */
enum class FaceFont(val resource: String) {
    JOST("wm_jost"), OUTFIT("wm_outfit"), BODONI("wm_bodoni"), OSWALD("wm_oswald"), MONO("wm_mono"), FREDOKA("wm_fredoka"),
    SALON("wm_salon"), GROTESK("wm_grotesk"), HEADLINE("wm_headline"), FUTURE("wm_future"), DISCO("wm_disco"),
    HANDWRITING("wm_handwriting"), FINE("wm_fine"), BOLD("wm_bold"), ANGULAR("wm_angular"), COCKPIT("wm_cockpit"),
    PIXEL("wm_pixel"), ROUND("wm_round"), BOOK("wm_book"), LINES("wm_lines"),

    /** The font file the user has loaded. The package holds a stand-in, which the phone exchanges. */
    OWN("wm_own"),
}

enum class Markers { FINE, TRACK, LONG, BLOCK, DOTS, QUARTERS, NONE }

enum class Hands { STRAIGHT, BATON, FLOATING, NEEDLE, OUTLINE, KITE, CIRCLE }

enum class Seconds { HAND, RING, DOT, SMALL_DIAL, LOOP, NONE }

enum class Surface { PLAIN, SPLIT, RAYS, INNER, HOLES, GROOVES, SWEEP }

enum class DateStyle { NONE, WINDOW_RIGHT, WINDOW_BOTTOM, TEXT, LARGE }

enum class AlwaysOn { HANDS, MARKERS, OUTLINE, NUMERALS, DIGITAL, COLOR }

enum class Mode { LIGHT, DARK, DAY_NIGHT }

/** What the colours of the phone apply to: nothing, only the accents, or everything. */
enum class PhoneColors { OFF, ACCENTS, ALL }

/** Three colours as "#rrggbb": the dial, everything drawn on it, and the seconds with other accents. */
data class Palette(val dial: String, val ink: String, val accent: String) {
    init {
        for (color in listOf(dial, ink, accent)) require(COLOR.matches(color)) { "Not a colour: $color" }
    }

    private companion object {
        val COLOR = Regex("#[0-9a-fA-F]{6}")
    }
}

data class ColorSet(val id: String, val light: Palette, val dark: Palette)

/** Everything one look consists of. The app draws it, and [WatchFaceXml] writes it for the watch. */
data class Design(
    val display: Display = Display.ANALOG,
    val numerals: Numerals = Numerals.ARABIC,
    val font: FaceFont = FaceFont.JOST,
    val markers: Markers = Markers.FINE,
    val hands: Hands = Hands.STRAIGHT,
    val seconds: Seconds = Seconds.HAND,
    val surface: Surface = Surface.PLAIN,
    val date: DateStyle = DateStyle.NONE,
    val alwaysOn: AlwaysOn = AlwaysOn.OUTLINE,
    val mode: Mode = Mode.LIGHT,
    val colors: ColorSet = ColorSets.mist,
    /** Taken over from the phone when the face is sent. */
    val phoneColors: PhoneColors = PhoneColors.OFF,
    /** The seconds glide instead of ticking. */
    val glide: Boolean = false,
    /** Hands and dial shift slightly against each other when the wrist tilts. */
    val depth: Boolean = false,
)

object ColorSets {
    val mist = set("mist", "#f1f2f1", "#1b1e1d", "#56775f", "#1d2122", "#eceeed", "#8fb99a")
    val midnight = set("midnight", "#e4eaee", "#20303b", "#a86a2c", "#20303b", "#eef2f4", "#d9a05c")
    val forest = set("forest", "#e3ebe3", "#1f3a2f", "#a4553a", "#1c2b23", "#dfeae2", "#d9a05c")
    val copper = set("copper", "#f0e4dd", "#4a2a26", "#a4553a", "#331e1b", "#f1dcd3", "#d08a63")
    val lagoon = set("lagoon", "#dcebec", "#173a44", "#a4553a", "#173a44", "#e6f0f2", "#8cc0bb")
    val plum = set("plum", "#efe4ea", "#5a3049", "#7a5a2a", "#4a273c", "#f6e6ea", "#e8b796")
    val stone = set("stone", "#d9dddc", "#26292b", "#3f7186", "#26292b", "#d9dddc", "#8fb0c4")
    val paper = set("paper", "#f2f1ee", "#2a2622", "#7a3b3b", "#20262f", "#ece6da", "#d4a08a")
    val ink = set("ink", "#f0f3f7", "#11243f", "#1c62d6", "#11243f", "#f0f3f7", "#ffbe2e")
    val signal = set("signal", "#f4f5f4", "#17191a", "#c4682f", "#191b1c", "#d4d7d5", "#cf7a3c")
    val walnut = set("walnut", "#ece5da", "#2b2420", "#a4622c", "#2b2420", "#ece5da", "#d98b4a")
    val black = set("black", "#f1f3f2", "#0b0c0d", "#b2493f", "#0b0c0d", "#f1f3f2", "#c25a4e")
    val harbour = set("harbour", "#eef3f5", "#122029", "#b05f34", "#122029", "#eef3f5", "#e08a5a")

    val all = listOf(ink, mist, midnight, forest, copper, lagoon, plum, stone, paper, signal, walnut, black, harbour)

    fun byId(id: String): ColorSet? = all.firstOrNull { it.id == id }

    private fun set(id: String, dial: String, ink: String, accent: String, darkDial: String, darkInk: String, darkAccent: String) =
        ColorSet(id, Palette(dial, ink, accent), Palette(darkDial, darkInk, darkAccent))
}
