package com.example.data.local

import java.util.Calendar

/**
 * 7-bit bitmask representing days of the week (Monday..Sunday).
 * Default value [ALL_DAYS_MASK] has all 7 days selected.
 */
object DaysOfWeek {
    const val MONDAY = 1 shl 0      // 1
    const val TUESDAY = 1 shl 1     // 2
    const val WEDNESDAY = 1 shl 2   // 4
    const val THURSDAY = 1 shl 3    // 8
    const val FRIDAY = 1 shl 4      // 16
    const val SATURDAY = 1 shl 5    // 32
    const val SUNDAY = 1 shl 6      // 64

    const val ALL_DAYS_MASK = MONDAY or TUESDAY or WEDNESDAY or THURSDAY or FRIDAY or SATURDAY or SUNDAY

    data class DayItem(
        val bit: Int,
        val calendarDay: Int,
        val initial: String,
        val shortName: String
    )

    val orderedDays: List<DayItem> = listOf(
        DayItem(MONDAY, Calendar.MONDAY, "L", "Lun"),
        DayItem(TUESDAY, Calendar.TUESDAY, "M", "Mar"),
        DayItem(WEDNESDAY, Calendar.WEDNESDAY, "X", "Mié"),
        DayItem(THURSDAY, Calendar.THURSDAY, "J", "Jue"),
        DayItem(FRIDAY, Calendar.FRIDAY, "V", "Vie"),
        DayItem(SATURDAY, Calendar.SATURDAY, "S", "Sáb"),
        DayItem(SUNDAY, Calendar.SUNDAY, "D", "Dom")
    )

    fun isSelected(mask: Int, bit: Int): Boolean = (mask and bit) != 0

    fun toggle(mask: Int, bit: Int): Int = mask xor bit

    fun bitForCalendarDay(calendarDay: Int): Int = when (calendarDay) {
        Calendar.MONDAY -> MONDAY
        Calendar.TUESDAY -> TUESDAY
        Calendar.WEDNESDAY -> WEDNESDAY
        Calendar.THURSDAY -> THURSDAY
        Calendar.FRIDAY -> FRIDAY
        Calendar.SATURDAY -> SATURDAY
        Calendar.SUNDAY -> SUNDAY
        else -> MONDAY
    }

    fun shortNameForCalendarDay(calendarDay: Int): String =
        orderedDays.firstOrNull { it.calendarDay == calendarDay }?.shortName ?: ""

    fun isCalendarDayEnabled(mask: Int, calendarDay: Int): Boolean {
        val effectiveMask = if (mask == 0) ALL_DAYS_MASK else mask
        return isSelected(effectiveMask, bitForCalendarDay(calendarDay))
    }

    fun formatSummary(mask: Int): String {
        val effectiveMask = if (mask == 0) ALL_DAYS_MASK else mask
        if (effectiveMask == ALL_DAYS_MASK) return "Todos los días"
        val weekdaysMask = MONDAY or TUESDAY or WEDNESDAY or THURSDAY or FRIDAY
        val weekendMask = SATURDAY or SUNDAY
        if (effectiveMask == weekdaysMask) return "Lunes a viernes"
        if (effectiveMask == weekendMask) return "Fines de semana"
        return orderedDays
            .filter { isSelected(effectiveMask, it.bit) }
            .joinToString(" · ") { it.shortName }
    }
}
