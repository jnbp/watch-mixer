package io.github.jnbp.watchmixer.face

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How the date of a field is written. The watch gets the pattern and keeps the date up to date itself. */
enum class DatePattern(val pattern: String) {
    WEEKDAY("EEE d"), MONTH("d MMM"), NUMBERS("dd.MM."), NUMBERS_US("MM/dd"), WEEK("'W' w"),
}

/** What the user has set for the fields of this app. It is the same in every look. */
data class FieldValues(
    val text: String = "",
    /** Days since 1970, or null as long as no day is chosen. */
    val countdown: Long? = null,
    /** An id like "America/New_York". */
    val zone: String = "UTC",
    val date: DatePattern = DatePattern.WEEKDAY,
    /** So many taps on the field make a day complete. */
    val goal: Int = 8,
) {
    init {
        require(text.length <= MAX_TEXT && goal in GOALS)
    }

    fun daysLeft(today: LocalDate): Long? = countdown?.let { (it - today.toEpochDay()).coerceAtLeast(0) }

    fun dateText(today: LocalDate): String = DateTimeFormatter.ofPattern(date.pattern, Locale.getDefault()).format(today)

    fun zoneText(now: ZonedDateTime): String = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT).format(now.withZoneSameInstant(zoneOf(zone)))

    companion object {
        const val MAX_TEXT = 7
        val GOALS = 1..20

        /** An unknown zone, from a newer version for example, counts as UTC. */
        fun zoneOf(id: String): ZoneId = try {
            ZoneId.of(id)
        } catch (_: Exception) {
            ZoneId.of("UTC")
        }

        /** Cities to choose from, each for one time zone. */
        val ZONES = listOf(
            "Pacific/Honolulu", "America/Anchorage", "America/Los_Angeles", "America/Denver", "America/Mexico_City", "America/Chicago", "America/Lima",
            "America/New_York", "America/Santiago", "America/Sao_Paulo", "America/Buenos_Aires", "Atlantic/Azores", "Atlantic/Reykjavik", "Europe/London", "Europe/Lisbon",
            "Africa/Casablanca", "Europe/Berlin", "Europe/Madrid", "Africa/Lagos", "Europe/Athens", "Africa/Cairo", "Africa/Johannesburg", "Europe/Istanbul",
            "Africa/Nairobi", "Asia/Dubai", "Asia/Karachi", "Asia/Kolkata", "Asia/Kathmandu", "Asia/Dhaka", "Asia/Bangkok", "Asia/Jakarta", "Asia/Singapore",
            "Asia/Shanghai", "Australia/Perth", "Asia/Tokyo", "Asia/Seoul", "Australia/Adelaide", "Australia/Sydney", "Pacific/Auckland", "UTC",
        )

        /** "New York" for "America/New_York". */
        fun city(zone: String): String = zone.substringAfterLast('/').replace('_', ' ')
    }
}
