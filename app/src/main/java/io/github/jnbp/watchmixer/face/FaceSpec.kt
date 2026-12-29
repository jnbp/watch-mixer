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
}

/** The complications. They are the same for all looks, because the format allows no others. */
data class Fields(
    val sources: Map<Field, FieldSource> = emptyMap(),
    /** Diameter on a dial 450 wide. */
    val size: Int = 84,
    /** Free space to the marks. */
    val gap: Int = 10,
) {
    init {
        require(size in SIZES && gap in GAPS) { "Field size $size, gap $gap" }
    }

    /** Outer edge measured from the centre. Inside all marks but the long ones, which are cut. */
    val edge: Int get() = 168 - gap

    operator fun contains(field: Field) = field in sources

    companion object {
        val SIZES = 68..96
        val GAPS = 0..28
    }
}

/** One look of the watch face. [label] is the name of a string in the watch face package. */
data class Look(val label: String, val design: Design, val light: Palette = design.colors.light, val dark: Palette = design.colors.dark)

/** Which look the "Automatic" option shows when. The values are indices into [FaceSpec.looks]. */
data class Schedule(val work: Int, val weekend: Int, val otherwise: Int, val workFrom: Int = 8, val workTo: Int = 18)

/** Everything that goes into one watch face package. */
data class FaceSpec(val looks: List<Look>, val fields: Fields = Fields(), val schedule: Schedule? = null) {
    init {
        require(looks.size in 1..MAX_LOOKS) { "1 to $MAX_LOOKS looks, not ${looks.size}" }
        schedule?.let { for (index in listOf(it.work, it.weekend, it.otherwise)) require(index in looks.indices) { "No look $index" } }
    }

    companion object {
        /** The template package has names for this many looks. */
        const val MAX_LOOKS = 12
    }
}
