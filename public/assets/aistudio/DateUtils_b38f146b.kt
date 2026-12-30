package com.example.util

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateUtils {
    private val isoRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    private fun isoFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }

    private fun utcIsoFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private fun monthDisplayFormat(): SimpleDateFormat =
        SimpleDateFormat("MMMM yyyy", Locale.getDefault())

    private fun fullDateFormat(): SimpleDateFormat =
        SimpleDateFormat("d MMMM yyyy", Locale.getDefault())

    private fun shortDateFormat(): SimpleDateFormat =
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    private fun dayMonthFormat(): SimpleDateFormat =
        SimpleDateFormat("d MMM", Locale.getDefault())

    private fun dayMonthYearFormat(): SimpleDateFormat =
        SimpleDateFormat("d MMM yyyy", Locale.getDefault())

    fun todayIso(): String = isoFormat().format(Calendar.getInstance().time)

    fun currentMonthPrefix(): String = todayIso().substring(0, 7)

    fun daysInMonth(year: Int, month1Based: Int): Int {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, (month1Based - 1).coerceIn(0, 11))
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun clampedIsoDate(year: Int, month1Based: Int, desiredDay: Int): String {
        val safeMonth = month1Based.coerceIn(1, 12)
        val maxDay = daysInMonth(year, safeMonth)
        val safeDay = desiredDay.coerceIn(1, maxDay)
        return String.format(Locale.US, "%04d-%02d-%02d", year, safeMonth, safeDay)
    }

    /**
     * Returns the `YYYY-MM` prefix representing the start month of the billing cycle
     * containing [isoDate], given a custom monthly cycle [startDay] (1..31).
     *
     * Shorter months are safely clamped so cycles never skip months or produce invalid dates.
     */
    fun cycleStartMonthForDate(isoDate: String, startDay: Int): String {
        val safeStartDay = startDay.coerceIn(1, 31)
        val safeIso = sanitizeIsoDateOrToday(isoDate)
        val parts = safeIso.split("-")
        val year = parts[0].toInt()
        val month = parts[1].toInt()
        val day = parts[2].toInt()

        if (safeStartDay <= 1) {
            return String.format(Locale.US, "%04d-%02d", year, month)
        }

        val effectiveStartDay = safeStartDay.coerceAtMost(daysInMonth(year, month))
        val thisMonthPrefix = String.format(Locale.US, "%04d-%02d", year, month)
        return if (day >= effectiveStartDay) {
            thisMonthPrefix
        } else {
            shiftMonth(thisMonthPrefix, -1)
        }
    }

    /**
     * Returns the inclusive `(startIso, endIso)` date range for the billing cycle starting
     * in [monthPrefix] (`YYYY-MM`) on [startDay] (1..31).
     *
     * Invariant: `endIso(m) + 1 day == startIso(m + 1)` across all months and leap years.
     */
    fun monthCycleRange(monthPrefix: String, startDay: Int = 1): Pair<String, String> {
        val safeStartDay = startDay.coerceIn(1, 31)
        val parts = monthPrefix.split("-")
        val fallback = Calendar.getInstance()
        val year = parts.getOrNull(0)?.toIntOrNull() ?: fallback.get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: (fallback.get(Calendar.MONTH) + 1)).coerceIn(1, 12)
        val normalizedPrefix = String.format(Locale.US, "%04d-%02d", year, month)

        val startIso = clampedIsoDate(year, month, safeStartDay)
        val nextMonthPrefix = shiftMonth(normalizedPrefix, 1)
        val nextParts = nextMonthPrefix.split("-")
        val nextStartIso = clampedIsoDate(nextParts[0].toInt(), nextParts[1].toInt(), safeStartDay)
        val endIso = shiftDays(nextStartIso, -1)
        return startIso to endIso
    }

    fun formatMonthCycleTitle(monthPrefix: String, startDay: Int = 1): String {
        val safeStartDay = startDay.coerceIn(1, 31)
        if (safeStartDay <= 1) {
            return formatMonthTitle(monthPrefix)
        }
        val (startIso, endIso) = monthCycleRange(monthPrefix, safeStartDay)
        val startCal = calendarForIso(startIso)
        val endCal = calendarForIso(endIso)
        val startLabel = dayMonthYearFormat().format(startCal.time)
        val endLabel = dayMonthYearFormat().format(endCal.time)
        return "$startLabel – $endLabel"
    }

    fun shiftMonth(monthPrefix: String, deltaMonths: Int): String {
        val cal = Calendar.getInstance()
        val parts = monthPrefix.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
        cal.set(year, month, 1, 12, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.MONTH, deltaMonths)
        return String.format(
            Locale.US,
            "%04d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1
        )
    }

    fun shiftDays(isoDate: String, deltaDays: Int): String {
        val cal = calendarForIso(isoDate)
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return isoFormat().format(cal.time)
    }

    /**
     * Returns the Monday..Sunday 7-day inclusive ISO range containing [isoDate].
     */
    fun weekRange(isoDate: String): Pair<String, String> {
        val start = calendarForIso(isoDate)
        val dayOfWeek = start.get(Calendar.DAY_OF_WEEK)
        val offsetFromMonday = when (dayOfWeek) {
            Calendar.SUNDAY -> -6
            else -> Calendar.MONDAY - dayOfWeek
        }
        start.add(Calendar.DAY_OF_MONTH, offsetFromMonday)

        val end = start.clone() as Calendar
        end.add(Calendar.DAY_OF_MONTH, 6)

        val fmt = isoFormat()
        return fmt.format(start.time) to fmt.format(end.time)
    }

    fun formatWeekTitle(isoDate: String): String {
        val (startIso, endIso) = weekRange(isoDate)
        val startCal = calendarForIso(startIso)
        val endCal = calendarForIso(endIso)
        val startLabel = if (startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR)) {
            dayMonthFormat().format(startCal.time)
        } else {
            dayMonthYearFormat().format(startCal.time)
        }
        val endLabel = dayMonthYearFormat().format(endCal.time)
        return "$startLabel – $endLabel"
    }

    fun formatMonthTitle(monthPrefix: String): String {
        return try {
            val date = isoFormat().parse("$monthPrefix-01") ?: return monthPrefix
            monthDisplayFormat().format(date)
        } catch (_: ParseException) {
            monthPrefix
        }
    }

    fun formatFullDate(isoDate: String): String {
        return try {
            val date = isoFormat().parse(isoDate) ?: return isoDate
            fullDateFormat().format(date)
        } catch (_: ParseException) {
            isoDate
        }
    }

    fun formatShortDate(isoDate: String): String {
        return try {
            val date = isoFormat().parse(isoDate) ?: return isoDate
            shortDateFormat().format(date)
        } catch (_: ParseException) {
            isoDate
        }
    }

    fun isoToUtcMillis(isoDate: String): Long? {
        return try {
            utcIsoFormat().parse(isoDate.trim())?.time
        } catch (_: ParseException) {
            null
        }
    }

    fun utcMillisToIso(millis: Long): String = utcIsoFormat().format(Date(millis))

    fun isValidIsoDate(value: String): Boolean {
        if (!isoRegex.matches(value.trim())) return false
        return try {
            isoFormat().parse(value.trim()) != null
        } catch (_: ParseException) {
            false
        }
    }

    fun sanitizeIsoDateOrToday(raw: String?): String {
        val candidate = raw.orEmpty().trim()
        return if (isValidIsoDate(candidate)) candidate else todayIso()
    }

    private fun calendarForIso(isoDate: String): Calendar {
        val cal = Calendar.getInstance()
        val parts = isoDate.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
        val day = parts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
        cal.set(year, month, day, 12, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal
    }
}
