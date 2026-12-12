package com.talhaluxury.talhakhata

import com.talhaluxury.talhakhata.domain.model.EntryDetails
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import com.talhaluxury.talhakhata.domain.report.DateFilter
import com.talhaluxury.talhakhata.domain.report.DateRange
import com.talhaluxury.talhakhata.domain.report.ReportBuilder
import com.talhaluxury.talhakhata.domain.report.ReportPeriod
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReportTest {
    private val day = LocalDate.of(2026, 12, 11) // a Friday

    private fun entry(amount: Long, date: LocalDate, category: String = "Rent") = TradeEntry(
        id = "$amount-$date",
        details = EntryDetails(amount, date, LocalTime.NOON, "x", "c"),
        categoryName = category,
        partyName = "",
        billNumber = "",
        paidPaisa = 0,
    )

    @Test fun weekRunsMondayToSunday() {
        val range = ReportPeriod.WEEKLY.rangeFor(day)
        assertEquals(LocalDate.of(2026, 12, 7), range.start)
        assertEquals(LocalDate.of(2026, 12, 13), range.end)
    }

    @Test fun customRangeAcceptsReversedDates() {
        val range = DateFilter.CUSTOM.range(day, DateRange(day, day.minusDays(3)))!!
        assertEquals(day.minusDays(3), range.start)
        assertNull(DateFilter.ALL.range(day, range))
    }

    @Test fun reportKeepsKindsSeparateAndIgnoresOtherDates() {
        val report = ReportBuilder.build(
            ReportPeriod.MONTHLY.rangeFor(day),
            sales = listOf(entry(1_000, day), entry(500, day.minusMonths(1))),
            bills = listOf(entry(300, day)),
            expenses = listOf(entry(100, day, "Rent"), entry(250, day, "Food")),
            cash = emptyList(),
        )
        assertEquals(1_000L, report.salesPaisa)
        assertEquals(300L, report.purchasesPaisa)
        assertEquals(350L, report.expensesPaisa)
        assertEquals(31, report.days.size)
        assertEquals("Food", report.expenseCategories.first().name)
    }

    @Test fun percentNeedsAPreviousValue() {
        assertNull(ReportBuilder.percentChange(100, 0))
        assertEquals(-50, ReportBuilder.percentChange(50, 100))
    }
}
