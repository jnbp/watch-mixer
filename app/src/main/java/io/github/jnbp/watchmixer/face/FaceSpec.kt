package io.github.jnbp.watchmixer.face

/** Where a complication can sit. The numeral at that [hour] makes room for it. */
enum class Field(val hour: Int) { LEFT(9), RIGHT(3), BOTTOM(6), TOP(0) }

/**
 * What a complication shows until the wearer picks something else on the watch. [system] is the
 * Wear OS source, and [service] the one of the watch app that is asked first.
 */
enum class FieldSource(val system: String, val systemType: String, val service: String? = null, val serviceType: String? = null) {
    TIME("TIME_AND_DATE", "SHORT_TEXT"),
    DATE("DATE", "SHORT_TEXT"),
    STEPS("STEP_COUNT", "SHORT_TEXT"),
    HEART_RATE("HEART_RATE", "SHORT_TEXT"),
    WATCH_BATTERY("WATCH_BATTERY", "RANGED_VALUE", "WatchBatteryService", "RANGED_VALUE"),
    PHONE_BATTERY("WATCH_BATTERY", "RANGED_VALUE", "PhoneBatteryService", "RANGED_VALUE"),
    BOTH_BATTERIES("WATCH_BATTERY", "RANGED_VALUE", "BothBatteriesService", "SMALL_IMAGE"),
    NEXT_EVENT("NEXT_EVENT", "SHORT_TEXT"),
    SUNRISE_SUNSET("SUNRISE_SUNSET", "SHORT_TEXT"),
    NOTIFICATIONS("UNREAD_NOTIFICATION_COUNT", "SHORT_TEXT"),
    WORLD_CLOCK("WORLD_CLOCK", "SHORT_TEXT"),
    OWN_TEXT("DATE", "SHORT_TEXT", "OwnTextService", "SHORT_TEXT"),
    COUNTDOWN("DATE", "SHORT_TEXT", "CountdownService", "SHORT_TEXT"),
    OWN_DATE("DATE", "SHORT_TEXT", "OwnDateService", "SHORT_TEXT"),
    SECOND_ZONE("WORLD_CLOCK", "SHORT_TEXT", "SecondZoneService", "SHORT_TEXT"),
    COUNTER("STEP_COUNT", "SHORT_TEXT", "CounterService", "RANGED_VALUE"),
    MOON("DATE", "SHORT_TEXT", "MoonService", "SMALL_IMAGE"),
    PHOTO("DATE", "SHORT_TEXT", "PhotoService", "SMALL_IMAGE"),
    TEMPERATURE("WATCH_BATTERY", "SHORT_TEXT", "TemperatureService", "SHORT_TEXT"),
}

/** The complications: the usual ones for looks without fields of their own, and what is the same for all. */
data class Fields(
    val sources: Map<Field, FieldSource> = emptyMap(),
    /** Diameter on a dial 450 wide. */
    val size: Int = 84,
    /** Free space to the marks. */
    val gap: Int = 10,
    /** Whether they stay while the watch rests. */
    val resting: Boolean = false,
    val values: FieldValues = FieldValues(),
) {
    init {
        require(size in SIZES && gap in GAPS) { "Field size $size, gap $gap" }
    }

    /** Outer edge measured from the centre. Inside all marks but the long ones, which are cut. */
    val edge: Int get() = 168 - gap

    operator fun contains(field: Field) = field in sources

    companion object {
        /** The format allows so many fields in all looks together. */
        const val MOST = 8

        /** All different fields of the [looks], those of the [first] one before the others. What is beyond [MOST] finds no room on the watch. */
        fun together(looks: List<Map<Field, FieldSource>>, first: Int? = null): List<Pair<Field, FieldSource>> =
            (listOfNotNull(first) + looks.indices).flatMap { looks[it].toSortedMap().toList() }.distinct()

        val SIZES = 68..96
        val GAPS = 0..28
    }
}

/** One look of the watch face. [label] is the name of a string in the watch face package. */
data class Look(val label: String, val design: Design, val light: Palette = design.colors.light, val dark: Palette = design.colors.dark)

/** Which look the "Automatic" option shows when. The values are indices into [FaceSpec.looks]. */
data class Schedule(val work: Int, val weekend: Int, val otherwise: Int, val workFrom: Int = 8, val workTo: Int = 18)

/** Looks that "Automatic" shows before everything else: in rain or snow, and with an almost empty battery. */
data class Occasions(val weather: Int? = null, val lowBattery: Int? = null)

/** Everything that goes into one watch face package. */
data class FaceSpec(
    val looks: List<Look>, val fields: Fields = Fields(), val schedule: Schedule? = null, val occasions: Occasions = Occasions(),
    /** "Automatic" shows this look at all times. */
    val now: Int? = null,
    /** With another number the watch forgets which look the wearer has set in its own menu, and goes back to "Automatic". */
    val round: Int = 0,
    /** How one look gives way to the next. */
    val change: Change = Change.NONE,
    /** Plays it whenever the watch wakes up, and not only after a change. */
    val changeAlways: Boolean = false,
) {
    init {
        require(looks.size in 1..MAX_LOOKS) { "1 to $MAX_LOOKS looks, not ${looks.size}" }
        schedule?.let { for (index in listOf(it.work, it.weekend, it.otherwise)) require(index in looks.indices) { "No look $index" } }
        for (index in listOfNotNull(occasions.weather, occasions.lowBattery, now)) require(index in looks.indices) { "No look $index" }
    }

    companion object {
        /** The template package has names for this many looks. */
        const val MAX_LOOKS = 12
    }
}
