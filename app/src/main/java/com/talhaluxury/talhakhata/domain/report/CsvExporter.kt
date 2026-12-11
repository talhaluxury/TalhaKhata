package com.talhaluxury.talhakhata.domain.report

import com.talhaluxury.talhakhata.domain.model.TradeEntry
import com.talhaluxury.talhakhata.domain.model.TradeType
import kotlin.math.abs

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
