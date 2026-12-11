package com.talhaluxury.talhakhata.domain.report

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class DateRange(val start: LocalDate, val end: LocalDate) {
    operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(end)

    fun days(): List<LocalDate> = generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }.toList()
}

enum class ReportPeriod(val title: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    /** The user picks both ends; see the reports screen. */
    CUSTOM("Custom"),
    ;

    /** Weeks run Monday to Sunday. */
    fun rangeFor(date: LocalDate): DateRange = when (this) {
        DAILY -> DateRange(date, date)
        WEEKLY -> {
            val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            DateRange(monday, monday.plusDays(6))
        }
        MONTHLY -> DateRange(date.withDayOfMonth(1), date.withDayOfMonth(date.lengthOfMonth()))
        CUSTOM -> DateRange(date, date)
    }

    fun shift(date: LocalDate, steps: Long): LocalDate = when (this) {
        DAILY -> date.plusDays(steps)
        WEEKLY -> date.plusWeeks(steps)
        MONTHLY -> date.plusMonths(steps)
        CUSTOM -> date
    }
}

enum class DateFilter(val title: String) {
    ALL("All"),
    TODAY("Today"),
    WEEK("This week"),
    MONTH("This month"),
    CUSTOM("Custom"),
    ;

    /** null means no date limit. */
    fun range(today: LocalDate, custom: DateRange): DateRange? = when (this) {
        ALL -> null
        TODAY -> ReportPeriod.DAILY.rangeFor(today)
        WEEK -> ReportPeriod.WEEKLY.rangeFor(today)
        MONTH -> ReportPeriod.MONTHLY.rangeFor(today)
        CUSTOM -> if (custom.start.isAfter(custom.end)) DateRange(custom.end, custom.start) else custom
    }
}
