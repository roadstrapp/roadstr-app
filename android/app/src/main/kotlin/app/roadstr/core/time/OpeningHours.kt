package app.roadstr.core.time

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.MonthDay
import java.time.temporal.ChronoUnit

enum class OpenState { OPEN, CLOSED, UNKNOWN }

data class OpeningStatus(val state: OpenState, val nextChange: LocalDateTime?) {
    companion object {
        val Unknown = OpeningStatus(OpenState.UNKNOWN, null)
    }
}

/**
 * Conservative parser for the common OpenStreetMap opening_hours subset.
 * Unsupported constructs return UNKNOWN. So does a rule for public holidays (`PH off`) on a day that
 * is a holiday in many countries; on any other day the rest of the hours is used, since the app does
 * not know national holidays and most places with hours carry such a rule.
 */
object OpeningHours {
    private val days = mapOf(
        "mo" to 0,
        "tu" to 1,
        "we" to 2,
        "th" to 3,
        "fr" to 4,
        "sa" to 5,
        "su" to 6,
    )

    private const val DAY_TOKEN = "(?:mo|tu|we|th|fr|sa|su|ph|sh)"
    private const val WEEKDAY_TOKEN = "(?:mo|tu|we|th|fr|sa|su)"
    private const val DAY_PART = "$DAY_TOKEN(?:\\s*-\\s*$WEEKDAY_TOKEN)?"
    private const val DAY_LIST = "$DAY_PART(?:\\s*,\\s*$DAY_PART)*"
    private const val TIME = "\\d{1,2}:\\d{2}"
    private const val TIME_SPAN = "$TIME\\s*-\\s*$TIME"
    private const val TIME_LIST = "$TIME_SPAN(?:\\s*,\\s*$TIME_SPAN)*"
    private val group = Regex(
        "($DAY_LIST)?\\s*(off|closed|$TIME_LIST)",
        RegexOption.IGNORE_CASE,
    )
    private val tooComplex = Regex(
        "\\b(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec|week|sunrise|sunset|dawn|dusk|easter)\\b|\"|\\[",
        RegexOption.IGNORE_CASE,
    )
    private val publicHoliday = Regex("\\bPH\\b", RegexOption.IGNORE_CASE)
    private val schoolHoliday = Regex("\\bSH\\b", RegexOption.IGNORE_CASE)

    /** New Year, Epiphany, Labour Day, Assumption, All Saints, Immaculate Conception, Christmas. */
    private val commonHolidays = setOf(
        MonthDay.of(1, 1), MonthDay.of(1, 6), MonthDay.of(5, 1), MonthDay.of(8, 15),
        MonthDay.of(11, 1), MonthDay.of(12, 8), MonthDay.of(12, 25), MonthDay.of(12, 26),
    )
    private val separators = Regex("[\\s;,]+")
    private val clock = Regex("^(\\d{1,2}):(\\d{2})$")

    fun evaluate(raw: String, now: LocalDateTime): OpeningStatus {
        val input = raw.trim()
        if (input.isEmpty()) return OpeningStatus.Unknown
        if (input == "24/7" || input == "00:00-24:00" || input == "Mo-Su 00:00-24:00") {
            return OpeningStatus(OpenState.OPEN, null)
        }
        if (tooComplex.containsMatchIn(input) || schoolHoliday.containsMatchIn(input)) {
            return OpeningStatus.Unknown
        }
        // Below, a PH selector names no weekday and so changes nothing.
        if (publicHoliday.containsMatchIn(input) && isCommonHoliday(now.toLocalDate())) {
            return OpeningStatus.Unknown
        }

        val matches = group.findAll(input).toList()
        val unsupported = separators.replace(group.replace(input, ""), "")
        if (matches.isEmpty() || unsupported.isNotEmpty()) return OpeningStatus.Unknown

        val own = MutableList(7) { mutableListOf<Interval>() }
        val carryover = MutableList(7) { mutableListOf<Interval>() }
        var matched = false
        var invalid = false
        for (match in matches) {
            matched = true
            val daysSpec = match.groups[1]?.value
            val timesSpec = match.groups[2]!!.value.lowercase()
            val selectedDays = parseDays(daysSpec)
            if (selectedDays.isEmpty()) continue
            selectedDays.forEach { day ->
                own[day].clear()
                carryover[(day + 1) % 7].clear()
            }
            if (timesSpec == "off" || timesSpec == "closed") {
                continue
            }
            for (rawSpan in timesSpec.split(',')) {
                val span = parseSpan(rawSpan.trim())
                if (span == null) {
                    invalid = true
                    continue
                }
                for (day in selectedDays) {
                    when {
                        span.end > span.start -> own[day].add(span)
                        span.end < span.start -> {
                            own[day].add(Interval(span.start, MINUTES_PER_DAY))
                            carryover[(day + 1) % 7].add(Interval(0, span.end))
                        }
                    }
                }
            }
        }
        if (!matched || invalid) return OpeningStatus.Unknown

        val week = MutableList(7) { day ->
            val combined = own[day] + carryover[day]
            val sorted = combined.sortedBy(Interval::start)
            val merged = mutableListOf<Interval>()
            for (interval in sorted) {
                val previous = merged.lastOrNull()
                if (previous == null || interval.start > previous.end) {
                    merged += interval
                } else if (interval.end > previous.end) {
                    merged[merged.lastIndex] = previous.copy(end = interval.end)
                }
            }
            merged
        }

        val nowMinute = now.hour * 60 + now.minute
        val today = now.dayOfWeek.value - 1
        for (interval in week[today]) {
            if (nowMinute >= interval.start && nowMinute < interval.end) {
                val midnight = now.toLocalDate().atStartOfDay()
                val nextClose = if (interval.end < MINUTES_PER_DAY) {
                    midnight.plusMinutes(interval.end.toLong())
                } else {
                    followCloseAfterMidnight(week, today, midnight)
                }
                return OpeningStatus(OpenState.OPEN, nextClose)
            }
        }

        val midnight = now.toLocalDate().atStartOfDay()
        for (offset in 0..7) {
            val day = (today + offset) % 7
            for (start in week[day].map(Interval::start).sorted()) {
                if (offset == 0 && start <= nowMinute) continue
                return OpeningStatus(
                    OpenState.CLOSED,
                    midnight.plusDays(offset.toLong()).plusMinutes(start.toLong()),
                )
            }
        }
        return OpeningStatus(OpenState.CLOSED, null)
    }

    private fun isCommonHoliday(date: LocalDate): Boolean {
        if (MonthDay.from(date) in commonHolidays) return true
        val fromEaster = ChronoUnit.DAYS.between(easter(date.year), date)
        return fromEaster in GOOD_FRIDAY..EASTER_MONDAY
    }

    /** Easter Sunday of the Gregorian calendar (Meeus, Jones and Butcher). */
    private fun easter(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30
        val l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val day = h + l - 7 * m + 114
        return LocalDate.of(year, day / 31, day % 31 + 1)
    }

    private fun followCloseAfterMidnight(
        week: List<List<Interval>>,
        today: Int,
        todayMidnight: LocalDateTime,
    ): LocalDateTime? {
        for (offset in 1..7) {
            val nextDay = (today + offset) % 7
            val first = week[nextDay].firstOrNull()
            if (first == null || first.start > 0) {
                return todayMidnight.plusDays(offset.toLong())
            }
            if (first.end < MINUTES_PER_DAY) {
                return todayMidnight.plusDays(offset.toLong()).plusMinutes(first.end.toLong())
            }
        }
        return null
    }

    private data class Interval(val start: Int, val end: Int)

    private fun parseDays(spec: String?): Set<Int> {
        if (spec.isNullOrBlank()) return (0..6).toSet()
        val result = linkedSetOf<Int>()
        for (rawPart in spec.lowercase().split(',')) {
            val part = rawPart.trim()
            if ('-' in part) {
                val ends = part.split('-')
                if (ends.size != 2) continue
                val first = days[ends[0].trim()] ?: continue
                val last = days[ends[1].trim()] ?: continue
                var current = first
                while (true) {
                    result += current
                    if (current == last) break
                    current = (current + 1) % 7
                }
            } else {
                days[part]?.let(result::add)
            }
        }
        return result
    }

    private fun parseSpan(raw: String): Interval? {
        val parts = raw.split('-')
        if (parts.size != 2) return null
        val start = parseTime(parts[0].trim(), allow24 = false) ?: return null
        val end = parseTime(parts[1].trim(), allow24 = true) ?: return null
        if (start == end) return null
        return Interval(start, end)
    }

    private fun parseTime(raw: String, allow24: Boolean): Int? {
        val match = clock.matchEntire(raw) ?: return null
        val hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].toInt()
        if (hour > 24 || minute > 59 || hour == 24 && (!allow24 || minute != 0)) return null
        return hour * 60 + minute
    }

    private const val MINUTES_PER_DAY = 1440
    private const val GOOD_FRIDAY = -2L
    private const val EASTER_MONDAY = 1L
}
