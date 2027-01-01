package io.github.jnbp.watchmixer.face

/**
 * How the time stands on the dial. The last ones share out the whole dial themselves: the time on the left,
 * four large digits, lines of text, a panel like on a digital watch, a small time in the middle, turning discs,
 * hours and minutes on dials of their own, a small clock beside two panels, rows of lights that add up to the time,
 * the minutes a step below the hours, four digits from edge to edge, the time between four values, and the time in an arch.
 */
enum class Display {
    ANALOG, DIGITAL, STACKED, BOTH, SIDE, QUARTET, LINES, PANEL, HUB, DISCS, REGULATOR, INSTRUMENT, BITS, STEP, BANNER, CARDS, ARCH;

    val ownsDial: Boolean get() = this >= SIDE
}

/** Where the digits of the time stand. A display that cannot use a place keeps the middle. */
enum class TimePlace { MIDDLE, LEFT, RIGHT, TOP, BOTTOM }

/** What becomes of the digits of the time: as they are, with a shadow, each in a colour of its own, shining, as a contour, or cut by lines. */
enum class DigitLook { PLAIN, SHADOW, COLORFUL, GLOW, CONTOUR, SLATS }

enum class Numerals { ARABIC, ARABIC_QUARTERS, ROMAN, ROMAN_QUARTERS, MINUTES, HOURS_24, EVEN, RADIAL, CALIFORNIA, ROMAN_EDGE, NONE }

/**
 * [resource] is the name of the font file, both in the app and in the watch face package, [wide] how much wider the time runs than usual,
 * and [ink] how much the four digits of a time cover at most at the size 1. [run] is the real length of the widest time at the size 1.
 * For a font of the user they are careful guesses.
 */
enum class FaceFont(val resource: String, val wide: Float, val ink: Float, val run: Float) {
    JOST("wm_jost", 1f, 0.77f, 2.83f), OUTFIT("wm_outfit", 1f, 0.77f, 2.89f), BODONI("wm_bodoni", 1f, 0.66f, 2.74f), OSWALD("wm_oswald", 1f, 0.96f, 2.38f), MONO("wm_mono", 1.12f, 0.91f, 3.0f), FREDOKA("wm_fredoka", 1f, 0.83f, 2.58f),
    SALON("wm_salon", 1.2f, 1.04f, 3.66f), GROTESK("wm_grotesk", 1f, 0.92f, 2.95f), HEADLINE("wm_headline", 1f, 0.72f, 1.84f), FUTURE("wm_future", 1.11f, 1.27f, 3.39f), DISCO("wm_disco", 1f, 1.00f, 2.92f),
    HANDWRITING("wm_handwriting", 1f, 0.77f, 2.68f), FINE("wm_fine", 1f, 0.58f, 2.81f), BOLD("wm_bold", 1f, 1.04f, 3.0f), ANGULAR("wm_angular", 1f, 0.96f, 2.96f), COCKPIT("wm_cockpit", 1.25f, 1.49f, 4.12f),
    PIXEL("wm_pixel", 1.09f, 0.63f, 2.9f), ROUND("wm_round", 1.16f, 1.10f, 3.5f), BOOK("wm_book", 1f, 0.38f, 2.05f), LINES("wm_lines", 1f, 0.86f, 3.06f), TALL("wm_tall", 0.78f, 0.57f, 1.76f),
    DOTS("wm_dots", 1.28f, 0.53f, 3.02f), SEGMENTS("wm_segments", 1.02f, 0.68f, 2.56f),

    /** The font file the user has loaded. The package holds a stand-in, which the phone exchanges. */
    OWN("wm_own", 1f, 1.30f, 3.2f);

    /** Whether it holds letters and not only digits. */
    val writes: Boolean get() = this != SEGMENTS && this != LINES && this != TALL
}

enum class Markers { FINE, TRACK, LONG, BLOCK, DOTS, QUARTERS, HOURS, DOUBLE, PEARLS, DASHES, LUME, APPLIED, SECTOR, DENSE, NONE }

enum class Hands { STRAIGHT, BATON, FLOATING, NEEDLE, OUTLINE, KITE, CIRCLE, SWORD, ARROW, LEAF, SYRINGE, INLAID, BROAD, CAPSULE, ORBIT }

enum class Seconds { HAND, RING, DOT, SMALL_DIAL, LOOP, DIGITS, SEGMENTS, BEAM, NONE }

enum class Surface { PLAIN, SPLIT, RAYS, INNER, HOLES, GROOVES, SWEEP, GRADIENT, EDGE, BRUSHED, WOOD, HILLS, MOUNTAINS, SEA, CITY, MATRIX, TERRAIN, BLOSSOM, DAYLIGHT, FULL_MOON, FAN, SWIRL, BUBBLES, SPRAY, WAVES, STRIPES, HAMMERED, STARS, FLOWERS, SMOKE, DUO, GEARS, GLOW, SHIMMER, PHOTO, PHOTOS }

/** What the line along the rim shows. */
enum class Rim { NONE, BATTERY, STEPS, BOTH, DAY }

/** A wide ring at the edge: for diving, with minutes, day and night in 24 hours, the days of the month, or many fields in two colours. */
enum class Bezel { NONE, DIVER, MINUTES, DAY_NIGHT, MONTH, WHEEL }

/** What runs around the middle of the dial. */
enum class Around { NONE, HOURS_24, WEATHER, APPS, APPS_COLORFUL }

/**
 * How the values of the look are shown: along the rim, in circles, as plain text, on small dials with a hand, also in the opposite colours,
 * in open rings, on tiles, or as four lines along the rim.
 */
enum class InfoStyle { NONE, ARC, CIRCLES, TEXT, DIALS, DIALS_STRONG, GAUGES, TILES, RIMS }

/** A value that belongs to the look itself, other than the fields, which are the same in every look. */
enum class Info { NONE, DATE, MONTH, BATTERY, STEPS, TEMPERATURE, WEATHER, SECONDS, TIME }

/** One more thing on the dial, above or below the centre. */
enum class Extra { NONE, WEATHER, MOON, WEEKDAYS, FORECAST }

enum class Scale { SMALL, NORMAL, LARGE }

enum class DateStyle { NONE, WINDOW_RIGHT, WINDOW_BOTTOM, TEXT, LARGE }

enum class AlwaysOn { HANDS, MARKERS, OUTLINE, NUMERALS, DIGITAL, COLOR }

enum class Mode { LIGHT, DARK, DAY_NIGHT }

/** What the colours of the phone apply to: nothing, only the accents, or everything. */
enum class PhoneColors { OFF, ACCENTS, ALL }

/**
 * Colours as "#rrggbb": the dial, everything drawn on it, and the seconds with other accents. The
 * [hands] can have a colour of their own.
 */
data class Palette(val dial: String, val ink: String, val accent: String, val hands: String? = null) {
    init {
        for (color in listOfNotNull(dial, ink, accent, hands)) require(COLOR.matches(color)) { "Not a colour: $color" }
    }

    private companion object {
        val COLOR = Regex("#[0-9a-fA-F]{6}")
    }
}

data class ColorSet(val id: String, val light: Palette, val dark: Palette) {
    /** Mixed by the user, whether kept for other looks or not. */
    val isOwn: Boolean get() = id.startsWith(ColorSets.OWN)
}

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
    val rim: Rim = Rim.NONE,
    val extra: Extra = Extra.NONE,
    val bezel: Bezel = Bezel.NONE,
    /** A few words of the user on the dial, where otherwise a name stands. */
    val inscription: String = "",
    val inscriptionSize: Scale = Scale.NORMAL,
    /** The fonts of these words and of the values, or null for the one of the look. */
    val inscriptionFont: FaceFont? = null,
    val valuesFont: FaceFont? = null,
    val digitLook: DigitLook = DigitLook.PLAIN,
    val timePlace: TimePlace = TimePlace.MIDDLE,
    val timeSize: Scale = Scale.NORMAL,
    val around: Around = Around.NONE,
    val infoStyle: InfoStyle = InfoStyle.NONE,
    /** At the top, on the right, at the bottom and on the left. Displays of their own use them in this order. */
    val infos: List<Info> = INFOS,
    /** Whether the fields of the watch are there in this look. */
    val showFields: Boolean = true,
    /** The fields that belong to this look, or null for the usual ones. */
    val ownFields: Map<Field, FieldSource>? = null,
    /** Which of the own photos lies on the dial. */
    val photo: Int = 0,
    /** So many own photos take turns with [Surface.PHOTOS]. */
    val photos: Int = 1,
    val numeralSize: Scale = Scale.NORMAL,
    val handLength: Scale = Scale.NORMAL,
    val handWidth: Scale = Scale.NORMAL,
    val alwaysOn: AlwaysOn = AlwaysOn.OUTLINE,
    val mode: Mode = Mode.LIGHT,
    val colors: ColorSet = ColorSets.mist,
    /** Taken over from the phone when the face is sent. */
    val phoneColors: PhoneColors = PhoneColors.OFF,
    /** The dial is black whatever the colours say, so on many watches it runs into the case. */
    val black: Boolean = false,
    /** The seconds glide instead of ticking. */
    val glide: Boolean = false,
    /** Hands and dial shift slightly against each other when the wrist tilts. */
    val depth: Boolean = false,
) {
    init {
        require(inscription.length <= MAX_INSCRIPTION && infos.size == INFOS.size && photo in 0 until MAX_PHOTOS && photos in 1..MAX_PHOTOS)
    }

    /** The ring that there is room for: large times leave none. */
    val ring: Around get() = if (display == Display.HUB || !display.ownsDial) around else Around.NONE

    /** The ring at the edge, where the display leaves room for it. */
    val bezelShown: Bezel get() = if (ring == Around.WEATHER || ring == Around.APPS || ring == Around.APPS_COLORFUL || display in setOf(Display.LINES, Display.PANEL, Display.DISCS, Display.INSTRUMENT, Display.BANNER, Display.CARDS, Display.ARCH)) Bezel.NONE else bezel

    /** The place the time really has on this display. */
    val timeAt: TimePlace get() = when {
        display == Display.SIDE -> if (timePlace == TimePlace.MIDDLE) TimePlace.LEFT else timePlace
        ring == Around.WEATHER || ring == Around.APPS || ring == Around.APPS_COLORFUL || surface == Surface.FULL_MOON -> TimePlace.MIDDLE
        display == Display.STACKED -> timePlace
        display == Display.DIGITAL && (timePlace == TimePlace.TOP || timePlace == TimePlace.BOTTOM) -> timePlace
        else -> TimePlace.MIDDLE
    }

    val fieldsShown: Boolean get() = showFields && !display.ownsDial && (ring == Around.NONE || ring == Around.HOURS_24)

    val usesOwnFont: Boolean get() = font == FaceFont.OWN || valuesFont == FaceFont.OWN || (inscriptionFont == FaceFont.OWN && inscription.isNotEmpty())

    /** The field in the place of the time would lie under it. */
    val timeField: Field? get() = when (timeAt) {
        TimePlace.MIDDLE -> null
        TimePlace.LEFT -> Field.LEFT
        TimePlace.RIGHT -> Field.RIGHT
        TimePlace.TOP -> Field.TOP
        TimePlace.BOTTOM -> Field.BOTTOM
    }

    /** What the user has put into the fields, whether there is room for them or not. */
    fun chosenFields(usual: Fields): Map<Field, FieldSource> = ownFields ?: usual.sources

    /** The fields this look really shows. */
    fun fieldsOn(usual: Fields): Map<Field, FieldSource> = if (fieldsShown) chosenFields(usual) - setOfNotNull(timeField) else emptyMap()

    fun withField(usual: Fields, field: Field, source: FieldSource?): Design {
        val before = if (showFields) chosenFields(usual) else emptyMap()
        return copy(ownFields = (if (source == null) before - field else before + (field to source)).toSortedMap(), showFields = true)
    }

    /** So many of the [infos] have a place. */
    val infoPlaces: Int get() = if (display in setOf(Display.BITS, Display.STEP, Display.BANNER, Display.ARCH) && (infoStyle == InfoStyle.ARC || infoStyle == InfoStyle.RIMS)) 4 else when (display) {
        Display.HUB, Display.DISCS, Display.INSTRUMENT, Display.STEP -> 2
        Display.BITS, Display.BANNER, Display.ARCH -> 3
        Display.REGULATOR -> 0
        Display.SIDE -> if (infoStyle == InfoStyle.ARC || infoStyle == InfoStyle.RIMS) 4 else 3
        else -> if (ring == Around.WEATHER || ring == Around.APPS || ring == Around.APPS_COLORFUL) 0 else 4
    }

    /** On a phone that has only [count] own photos. */
    fun withPhotos(count: Int): Design = when (surface) {
        Surface.PHOTO -> if (count == 0) copy(surface = Surface.PLAIN) else if (photo >= count) copy(photo = 0) else this
        Surface.PHOTOS -> if (count == 0) copy(surface = Surface.PLAIN) else copy(photos = minOf(count, MAX_PHOTOS))
        else -> this
    }

    companion object {
        /** The package holds stand-ins for this many photos. */
        const val MAX_PHOTOS = 4
        const val MAX_INSCRIPTION = 16

        /** Without signs that no document can hold, and without cutting one that takes two characters. */
        fun inscription(text: String): String = buildString {
            val plain = text.replace(Regex("\\s+"), " ")
            var index = 0
            while (index < plain.length) {
                val point = Character.codePointAt(plain, index)
                val signs = Character.charCount(point)
                index += signs
                if (Character.isISOControl(point) || point in 0xD800..0xDFFF || point in 0xFFFE..0xFFFF) continue
                if (length + signs > MAX_INSCRIPTION) break
                append(plain, index - signs, index)
            }
        }
        val INFOS = listOf(Info.DATE, Info.BATTERY, Info.STEPS, Info.TEMPERATURE)
    }
}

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
    val amber = set("amber", "#f4ead2", "#4a3512", "#a8671b", "#0d0b07", "#ecd9ae", "#e9b765")
    val glass = set("glass", "#d8ded2", "#262c25", "#4f6d58", "#2b2e31", "#b9c4ae", "#dfe6d5")
    val clay = set("clay", "#f6eee6", "#33221a", "#c0623a", "#0b0a0a", "#fdf6ee", "#c8683a")
    val glacier = set("glacier", "#e6eef5", "#16263a", "#33689e", "#0b1018", "#d5e3f4", "#8fb3ea")
    val mono = set("mono", "#f2f2f0", "#111213", "#c23a31", "#0a0a0b", "#f3f3f1", "#d8493f")
    val liquid = set("liquid", "#c3ccb4", "#1f241d", "#465a3e", "#1b1f1a", "#c3ccb4", "#a5b792")
    val gold = set("gold", "#c8a55a", "#1d1a14", "#5c3d0d", "#1d1a14", "#dcbd78", "#efd9a6")
    val steel = set("steel", "#cdd2d4", "#14181a", "#285a82", "#1a1f22", "#cdd2d4", "#8dbad8")
    val ember = set("ember", "#f6e7e3", "#4a1612", "#ae3a30", "#120808", "#e2594d", "#f0a08c")
    val deep = set("deep", "#dfe9f2", "#0d2742", "#a5502b", "#0d2742", "#eef4f8", "#e39a4f")
    val olive = set("olive", "#e6e6d6", "#2c3022", "#8f5226", "#2c3022", "#e9e6d2", "#dd9f5b")
    val salmon = set("salmon", "#e9bfa6", "#2c1f1a", "#7a3324", "#3a2620", "#f0cdb8", "#e6a382")

    val petrol = set("petrol", "#dcebed", "#0f3f4b", "#8f4a2c", "#0f4a58", "#e9f1f1", "#e0b27c")
    val bottle = set("bottle", "#e2ebe2", "#123d2a", "#8a5a1e", "#12402c", "#eef1e6", "#d9b46a")
    val cherry = set("cherry", "#f3e4e2", "#5a1a1e", "#5a1a1e", "#6e1f25", "#f6ebe6", "#e3c08c")
    val violet = set("violet", "#ebe6f2", "#37265c", "#6a4aa0", "#1b1230", "#e6dcf6", "#9a7fd0")
    val champagne = set("champagne", "#efe3c8", "#3a2d18", "#8a6420", "#2a2114", "#ecd9ae", "#cda75c")
    val rose = set("rose", "#f4dfd8", "#54302a", "#a8584a", "#160e0e", "#f3d5cc", "#d9958a")
    val bronze = set("bronze", "#e6ddd6", "#2b2420", "#8a5a3c", "#171311", "#e0cdbd", "#b98a68")
    val sky = set("sky", "#cfe0ec", "#143049", "#a63c34", "#2b5f8c", "#f1f4f3", "#e59a86")
    val avocado = set("avocado", "#c9d48c", "#22361f", "#3d6a35", "#22361f", "#dbe3ab", "#a9bf62")
    val sunset = set("sunset", "#f3c9a4", "#4a1d12", "#a83c1e", "#5a1f12", "#f8dcc0", "#eb9552")

    // For a dial that runs into the black of the case.
    val moss = set("moss", "#eef0dc", "#2b3012", "#6f7d1e", "#0a0b07", "#eef1e0", "#c3d468")
    val iris = set("iris", "#e9e7f6", "#262044", "#5a4bb0", "#09090f", "#e9e7f8", "#a79be8")
    val aqua = set("aqua", "#dff0f0", "#0f3537", "#1f7377", "#070c0d", "#e4f4f4", "#8ccfd2")
    val coral = set("coral", "#f8e5e0", "#45201a", "#b0452f", "#0c0808", "#f7e9e5", "#ea806c")
    val tangerine = set("tangerine", "#f8e9d8", "#43290f", "#a85c12", "#0c0906", "#f7ecdf", "#ea9a4a")
    val mint = set("mint", "#dff1e8", "#123a2a", "#21704e", "#070c0a", "#e4f4ec", "#8ed5ad")

    val all = listOf(ink, mist, midnight, forest, copper, lagoon, plum, stone, paper, signal, walnut, black, harbour, amber, glass, clay, glacier, mono, liquid, gold, steel, ember, deep, olive, salmon, petrol, bottle, cherry, violet, champagne, rose, bronze, sky, avocado, sunset, moss, iris, aqua, coral, tangerine, mint)

    const val OWN = "own"

    /** Colours mixed by the user for the light or the [dark] dial. The other one swaps dial and ink. */
    fun own(palette: Palette, dark: Boolean): ColorSet {
        val other = Palette(dial = palette.ink, ink = palette.dial, accent = palette.accent)
        return if (dark) ColorSet(OWN, other, palette) else ColorSet(OWN, palette, other)
    }

    fun byId(id: String): ColorSet? = all.firstOrNull { it.id == id }

    private fun set(id: String, dial: String, ink: String, accent: String, darkDial: String, darkInk: String, darkAccent: String) =
        ColorSet(id, Palette(dial, ink, accent), Palette(darkDial, darkInk, darkAccent))
}
