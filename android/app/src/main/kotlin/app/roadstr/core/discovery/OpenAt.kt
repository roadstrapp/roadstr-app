package app.roadstr.core.discovery

import app.roadstr.core.time.OpenState
import app.roadstr.core.time.OpeningHours
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/** A day named without a weekday, and the hour it stands for when it is a part of the day. */
enum class NamedDay(val daysAhead: Int?, val time: LocalTime?) {
    TODAY(0, null),
    TONIGHT(0, LocalTime.of(21, 0)),
    TOMORROW(1, null),
    LATE(null, LocalTime.of(23, 0)),
}

/**
 * A time the user named: "open on Sunday", "aperto alle 22", "open tomorrow until 9pm". It is the
 * clock of the place itself, so no time zone is involved.
 */
data class OpenAt(
    val weekday: DayOfWeek? = null,
    val daysAhead: Int? = null,
    val time: LocalTime? = null,
    /** "At 9" may be the morning or the evening; the next one to come is meant. */
    val halfDayUnknown: Boolean = false,
    /** "Until 22": open up to that time, not at it. */
    val until: Boolean = false,
) {
    fun state(openingHours: String?, now: LocalDateTime): OpenState {
        if (openingHours.isNullOrBlank()) return OpenState.UNKNOWN
        val date = date(now)
        if (time != null) return OpeningHours.evaluate(openingHours, moment(date, time, now)).state
        val from = if (date == now.toLocalDate()) now else date.atStartOfDay()
        val states = generateSequence(from) { it.plusMinutes(SAMPLE_MINUTES) }
            .takeWhile { it.toLocalDate() == date }
            .map { OpeningHours.evaluate(openingHours, it).state }
            .toSet()
        return when {
            OpenState.OPEN in states -> OpenState.OPEN
            OpenState.UNKNOWN in states -> OpenState.UNKNOWN
            else -> OpenState.CLOSED
        }
    }

    private fun date(now: LocalDateTime): LocalDate {
        val today = now.toLocalDate()
        return when {
            weekday != null -> today.with(TemporalAdjusters.nextOrSame(weekday))
            else -> today.plusDays((daysAhead ?: 0).toLong())
        }
    }

    private fun moment(date: LocalDate, time: LocalTime, now: LocalDateTime): LocalDateTime {
        // "Until 24" is the end of the day that was named.
        val endsTheDay = until && time == LocalTime.MIDNIGHT && (weekday != null || daysAhead != null)
        var moment = if (endsTheDay) date.plusDays(1).atStartOfDay() else date.atTime(time)
        if (halfDayUnknown && time.hour < NOON) {
            val dayNamed = weekday != null || (daysAhead ?: 0) > 0
            if (if (dayNamed) time.hour < EARLIEST_MORNING else moment.isBefore(now)) moment = moment.plusHours(NOON.toLong())
        }
        if (weekday == null && daysAhead == null && moment.isBefore(now)) moment = moment.plusDays(1)
        if (until) moment = moment.minusMinutes(1)
        // "Tonight" asked at 22:30 means from now on.
        return if (daysAhead == 0 && moment.isBefore(now)) now else moment
    }

    private companion object {
        const val SAMPLE_MINUTES = 30L
        const val NOON = 12
        const val EARLIEST_MORNING = 7
    }
}

/** "Within 5 km", "no more than 10 minutes": along a route it is the detour, elsewhere the way there. */
data class ReachLimit(val meters: Double? = null, val minutes: Double? = null) {
    /** The straight distance that fits in the limit. */
    val reachMeters: Double
        get() = minOf(meters ?: Double.MAX_VALUE, minutes?.let(ArrivalPolicy::straightMetersIn) ?: Double.MAX_VALUE)
}
