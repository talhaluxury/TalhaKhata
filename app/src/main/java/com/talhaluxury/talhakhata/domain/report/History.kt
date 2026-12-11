package com.talhaluxury.talhakhata.domain.report

import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.domain.model.CashEntry
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import com.talhaluxury.talhakhata.domain.model.TradeType
import java.time.LocalDate
import java.time.LocalTime

object Search {
    private fun matches(query: String, fields: List<String>): Boolean {
        val needle = query.trim()
        if (needle.isEmpty()) return true
        // "1500" and "1,500" both find the amount.
        val plain = needle.replace(",", "")
        return fields.any { it.contains(needle, ignoreCase = true) || it.replace(",", "").contains(plain, ignoreCase = true) }
    }

    fun matches(entry: TradeEntry, query: String): Boolean = matches(
        query,
        listOf(
            entry.details.description, entry.partyName, entry.billNumber, entry.details.notes,
            entry.categoryName, Money.format(entry.details.amountPaisa),
        ),
    )

    fun matches(entry: CashEntry, query: String): Boolean = matches(
        query,
        listOf(
            entry.details.description, entry.details.notes, entry.categoryName, entry.kind.title,
            Money.format(entry.details.amountPaisa),
        ),
    )
}

enum class HistoryKind(val title: String, val tradeType: TradeType?) {
    ALL("All", null),
    SALES("Sales", TradeType.SALE),
    BILLS("Bills", TradeType.MARKET_BILL),
    EXPENSES("Expenses", TradeType.EXPENSE),
    CASH("Other money", null),
}

sealed interface HistoryItem {
    val id: String
    val date: LocalDate
    val time: LocalTime

    data class Trade(val activity: Activity) : HistoryItem {
        override val id get() = activity.entry.id
        override val date get() = activity.entry.details.date
        override val time get() = activity.entry.details.time
    }

    data class Cash(val entry: CashEntry) : HistoryItem {
        override val id get() = entry.id
        override val date get() = entry.details.date
        override val time get() = entry.details.time
    }
}

object HistoryBuilder {
    /**
     * Payments of a sale, bill or expense are not listed separately: they belong to that
     * transaction, so nothing appears twice. Only manual money movements are listed as cash.
     */
    fun build(
        sales: List<TradeEntry>,
        bills: List<TradeEntry>,
        expenses: List<TradeEntry>,
        cash: List<CashEntry>,
        kind: HistoryKind,
        range: DateRange?,
        query: String,
    ): List<HistoryItem> {
        fun trades(type: TradeType, list: List<TradeEntry>): List<HistoryItem> =
            if (kind == HistoryKind.ALL || kind.tradeType == type) {
                list.filter { Search.matches(it, query) }.map { HistoryItem.Trade(Activity(type, it)) }
            } else {
                emptyList()
            }

        val money: List<HistoryItem> = if (kind == HistoryKind.ALL || kind == HistoryKind.CASH) {
            cash.filter { it.kind.isManual && Search.matches(it, query) }.map { HistoryItem.Cash(it) }
        } else {
            emptyList()
        }

        return (
            trades(TradeType.SALE, sales) + trades(TradeType.MARKET_BILL, bills) +
                trades(TradeType.EXPENSE, expenses) + money
            )
            .filter { range == null || it.date in range }
            .sortedWith(compareByDescending<HistoryItem> { it.date }.thenByDescending { it.time })
    }
}
