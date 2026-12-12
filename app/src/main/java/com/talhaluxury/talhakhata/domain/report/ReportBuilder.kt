package com.talhaluxury.talhakhata.domain.report

import com.talhaluxury.talhakhata.domain.model.CashDirection
import com.talhaluxury.talhakhata.domain.model.CashEntry
import com.talhaluxury.talhakhata.domain.model.CashKind
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import com.talhaluxury.talhakhata.domain.model.TradeType
import java.time.LocalDate

data class DayTotals(val date: LocalDate, val sales: Long, val purchases: Long, val expenses: Long)

data class CategoryTotal(val name: String, val amountPaisa: Long)

/** Sales, purchases and expenses are reported side by side and never netted into a "profit". */
data class Report(
    val salesPaisa: Long = 0,
    val purchasesPaisa: Long = 0,
    val expensesPaisa: Long = 0,
    val moneyInPaisa: Long = 0,
    val moneyOutPaisa: Long = 0,
    val days: List<DayTotals> = emptyList(),
    val expenseCategories: List<CategoryTotal> = emptyList(),
) {
    val netCashFlowPaisa: Long get() = moneyInPaisa - moneyOutPaisa
}

/** One line in a mixed history list. [type] keeps the three kinds distinct. */
data class Activity(val type: TradeType, val entry: TradeEntry)

object ReportBuilder {
    fun build(
        range: DateRange,
        sales: List<TradeEntry>,
        bills: List<TradeEntry>,
        expenses: List<TradeEntry>,
        cash: List<CashEntry>,
    ): Report {
        val s = sales.filter { it.details.date in range }
        val b = bills.filter { it.details.date in range }
        val e = expenses.filter { it.details.date in range }
        // An opening balance is a starting position, not money that moved in the period.
        val c = cash.filter { it.details.date in range && it.kind != CashKind.OPENING_BALANCE }

        val salesByDay = totalsByDay(s)
        val billsByDay = totalsByDay(b)
        val expensesByDay = totalsByDay(e)

        return Report(
            salesPaisa = total(s),
            purchasesPaisa = total(b),
            expensesPaisa = total(e),
            moneyInPaisa = c.filter { it.kind.direction == CashDirection.IN }.sumOf { it.details.amountPaisa },
            moneyOutPaisa = c.filter { it.kind.direction == CashDirection.OUT }.sumOf { it.details.amountPaisa },
            days = range.days().map {
                DayTotals(it, salesByDay[it] ?: 0, billsByDay[it] ?: 0, expensesByDay[it] ?: 0)
            },
            expenseCategories = categoryTotals(e),
        )
    }

    fun total(entries: List<TradeEntry>): Long = entries.sumOf { it.details.amountPaisa }

    fun categoryTotals(entries: List<TradeEntry>): List<CategoryTotal> =
        entries.groupBy { it.categoryName }
            .map { (name, list) -> CategoryTotal(name, total(list)) }
            .sortedByDescending { it.amountPaisa }

    fun recent(
        sales: List<TradeEntry>,
        bills: List<TradeEntry>,
        expenses: List<TradeEntry>,
        limit: Int,
    ): List<Activity> = (
        sales.map { Activity(TradeType.SALE, it) } +
            bills.map { Activity(TradeType.MARKET_BILL, it) } +
            expenses.map { Activity(TradeType.EXPENSE, it) }
        )
        .sortedWith(
            compareByDescending<Activity> { it.entry.details.date }.thenByDescending { it.entry.details.time },
        )
        .take(limit)

    /** Percent change from [before] to [now]; null when there is nothing to compare with. */
    fun percentChange(now: Long, before: Long): Int? =
        if (before <= 0) null else ((now - before) * 100.0 / before).toInt()

    private fun totalsByDay(entries: List<TradeEntry>): Map<LocalDate, Long> =
        entries.groupBy { it.details.date }.mapValues { total(it.value) }
}
