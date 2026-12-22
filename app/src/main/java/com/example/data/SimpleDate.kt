package com.example.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class SimpleDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) : Comparable<SimpleDate> {

    fun toIsoString(): String = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    /**
     * Returns UTC epoch day count for exact calendar day differences without DST drift.
     */
    fun toEpochDay(): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
        }
        return cal.timeInMillis / MILLIS_PER_DAY
    }

    fun daysUntil(other: SimpleDate): Long = other.toEpochDay() - this.toEpochDay()

    fun daysInMonth(): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /**
     * Returns 0 for Monday, 1 for Tuesday, ..., 6 for Sunday.
     */
    fun firstDayOfMonthMondayBased(): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        return when (dow) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }
    }

    fun isSameMonth(other: SimpleDate): Boolean = year == other.year && month == other.month

    /**
     * Returns 0 for Monday, 1 for Tuesday, ..., 6 for Sunday for this exact date.
     */
    fun dayOfWeekMondayBased(): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
        }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }
    }

    /**
     * Returns the 7 consecutive dates (Monday..Sunday) of the week containing this date.
     */
    fun weekDatesMondayFirst(): List<SimpleDate> {
        val offsetFromMonday = dayOfWeekMondayBased()
        val monday = plusDays(-offsetFromMonday)
        return (0..6).map { monday.plusDays(it) }
    }

    fun previousMonth(): SimpleDate =
        if (month == 1) SimpleDate(year - 1, 12, 1) else SimpleDate(year, month - 1, 1)

    fun nextMonth(): SimpleDate =
        if (month == 12) SimpleDate(year + 1, 1, 1) else SimpleDate(year, month + 1, 1)

    fun withDay(newDay: Int): SimpleDate = copy(day = newDay)

    fun plusDays(days: Int): SimpleDate {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            add(Calendar.DAY_OF_MONTH, days)
        }
        return SimpleDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun monthYearLabelTurkish(): String {
        val monthName = TURKISH_MONTHS.getOrElse(month - 1) { "" }
        return "$monthName $year"
    }

    fun dayMonthLabelTurkish(): String {
        val monthName = TURKISH_MONTHS.getOrElse(month - 1) { "" }
        return "$day $monthName"
    }

    fun shortDayMonthLabelTurkish(): String {
        val monthName = TURKISH_SHORT_MONTHS.getOrElse(month - 1) { "" }
        return "$day $monthName"
    }

    override fun compareTo(other: SimpleDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    companion object {
        private const val MILLIS_PER_DAY = 86_400_000L

        val TURKISH_MONTHS = listOf(
            "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
            "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
        )

        val TURKISH_SHORT_MONTHS = listOf(
            "Oca", "Şub", "Mar", "Nis", "May", "Haz",
            "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara"
        )

        val TURKISH_WEEKDAY_INITIALS = listOf("P", "S", "Ç", "P", "C", "C", "P")

        fun today(): SimpleDate {
            val cal = Calendar.getInstance()
            return SimpleDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun todayInTimeZone(timeZoneId: String): SimpleDate {
            val tz = if (timeZoneId.isBlank()) {
                TimeZone.getTimeZone("UTC")
            } else {
                TimeZone.getTimeZone(timeZoneId)
            }
            val cal = Calendar.getInstance(tz)
            return SimpleDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun yesterday(): SimpleDate = today().plusDays(-1)

        fun fromIsoString(iso: String): SimpleDate? {
            val parts = iso.split("-")
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            return SimpleDate(y, m, d)
        }

        fun fromEpochMillis(millis: Long): SimpleDate {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            return SimpleDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }
    }
}
