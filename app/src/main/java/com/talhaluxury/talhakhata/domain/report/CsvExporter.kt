package com.talhaluxury.talhakhata.domain.report

import com.talhaluxury.talhakhata.domain.model.CashEntry
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import com.talhaluxury.talhakhata.domain.model.TradeType
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs

private data class CsvLine(val date: LocalDate, val time: LocalTime, val cells: List<String>)

/** Plain CSV that opens in Excel and Google Sheets. Amounts are exact decimals in PKR. */
object CsvExporter {
    private const val BOM = "﻿"

    /** Text that starts like a formula is neutralised so a spreadsheet will not execute it. */
    fun cell(value: String): String {
        val safe = if (value.isNotEmpty() && value.first() in "=+-@\t\r") "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + safe.replace("\"", "\"\"") + "\""
        } else {
            safe
        }
    }

    fun amount(paisa: Long): String {
        val sign = if (paisa < 0) "-" else ""
        val value = abs(paisa)
        return "$sign${value / 100}.${(value % 100).toString().padStart(2, '0')}"
    }

    private fun lines(rows: List<List<String>>): String =
        BOM + rows.joinToString("") { it.joinToString(",") + "\r\n" }

    fun trades(type: TradeType, entries: List<TradeEntry>): String {
        val party = when (type) {
            TradeType.SALE -> "Customer"
            TradeType.MARKET_BILL -> "Supplier"
            TradeType.EXPENSE -> "Paid to"
        }
        val header = listOf(
            "Date", "Time", party, "Invoice number", "Description", "Category",
            "Amount (PKR)", "Paid (PKR)", "Outstanding (PKR)", "Notes",
        )
        val rows = entries.sortedWith(compareBy<TradeEntry> { it.details.date }.thenBy { it.details.time }).map {
            listOf(
                it.details.date.toString(), it.details.time.toString(), cell(it.partyName), cell(it.billNumber),
                cell(it.details.description), cell(it.categoryName), amount(it.details.amountPaisa),
                amount(it.paidPaisa), amount(it.outstandingPaisa), cell(it.details.notes),
            )
        }
        return lines(listOf(header) + rows)
    }

    private fun tradeLine(label: String, e: TradeEntry) = CsvLine(
        e.details.date,
        e.details.time,
        listOf(
            label, e.details.date.toString(), e.details.time.toString(), cell(e.partyName), cell(e.billNumber),
            cell(e.details.description), cell(e.categoryName), amount(e.details.amountPaisa),
            amount(e.paidPaisa), amount(e.outstandingPaisa), cell(e.details.notes),
        ),
    )

    private fun cashLine(e: CashEntry) = CsvLine(
        e.details.date,
        e.details.time,
        listOf(
            e.kind.title, e.details.date.toString(), e.details.time.toString(), "", "",
            cell(e.details.description), cell(e.categoryName), amount(e.details.amountPaisa),
            "", "", cell(e.details.notes),
        ),
    )

    /**
     * Every sale, market bill, expense and manual cash movement in one file, oldest first.
     * Payments of a sale, bill or expense are not listed again: they are the "Paid" column of
     * their transaction, so nothing is counted twice.
     */
    fun allTransactions(
        sales: List<TradeEntry>,
        bills: List<TradeEntry>,
        expenses: List<TradeEntry>,
        cash: List<CashEntry>,
    ): String {
        val header = listOf(
            "Type", "Date", "Time", "Party", "Invoice number", "Description", "Category",
            "Amount (PKR)", "Paid (PKR)", "Outstanding (PKR)", "Notes",
        )
        val records = sales.map { tradeLine("Sale", it) } +
            bills.map { tradeLine("Market bill", it) } +
            expenses.map { tradeLine("Expense", it) } +
            cash.filter { it.kind.isManual }.map { cashLine(it) }
        val rows = records.sortedWith(compareBy<CsvLine> { it.date }.thenBy { it.time }).map { it.cells }
        return lines(listOf(header) + rows)
    }

    fun summary(range: DateRange, report: Report): String {
        val rows = mutableListOf(listOf("Date", "Sales (PKR)", "Market purchases (PKR)", "Expenses (PKR)"))
        report.days.forEach {
            rows.add(listOf(it.date.toString(), amount(it.sales), amount(it.purchases), amount(it.expenses)))
        }
        rows.add(listOf("Total", amount(report.salesPaisa), amount(report.purchasesPaisa), amount(report.expensesPaisa)))
        rows.add(emptyList())
        rows.add(listOf("From", range.start.toString()))
        rows.add(listOf("To", range.end.toString()))
        rows.add(listOf("Cash received (PKR)", amount(report.moneyInPaisa)))
        rows.add(listOf("Cash paid (PKR)", amount(report.moneyOutPaisa)))
        rows.add(listOf("Net cash movement (PKR)", amount(report.netCashFlowPaisa)))
        return lines(rows)
    }
}
