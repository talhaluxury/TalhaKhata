package com.talhaluxury.talhakhata.domain.scan

import com.talhaluxury.talhakhata.core.Money
import java.time.DateTimeException
import java.time.LocalDate

data class ScannedBill(
    val totalPaisa: Long?,
    val supplierName: String,
    val billNumber: String,
    val date: LocalDate?,
)

/**
 * Reads the text rows of a printed bill. It only suggests values: the user always checks them
 * before saving. When unsure it returns nothing instead of guessing.
 */
object BillTextParser {
    private val amount = Regex("""\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?""")
    private val strongTotal = Regex("""(grand|net)\s*total|total\s*(amount|payable|due)|amount\s*payable""", RegexOption.IGNORE_CASE)
    private val anyTotal = Regex("""\btotal\b""", RegexOption.IGNORE_CASE)
    private val notTotal = Regex("""sub\s*-?\s*total|total\s*(items?|qty|quantity|discount|tax)""", RegexOption.IGNORE_CASE)
    private val billNo = Regex(
        """\b(?:invoice|bill|receipt)\s*(?:no\b\.?|number\b|#)?\s*[:#-]?\s*([A-Za-z0-9/-]*\d[A-Za-z0-9/-]*)""",
        RegexOption.IGNORE_CASE,
    )
    private val dayMonthYear = Regex("""\b(\d{1,2})[-/.](\d{1,2})[-/.](\d{4})\b""")
    private val header = Regex("""invoice|bill|receipt|date|total|phone|tel|mobile|cash memo""", RegexOption.IGNORE_CASE)

    fun parse(rows: List<String>, today: LocalDate): ScannedBill = ScannedBill(
        totalPaisa = findTotal(rows),
        supplierName = rows.take(5).map { it.trim() }
            .firstOrNull { row -> row.count { it.isLetter() } >= 3 && !header.containsMatchIn(row) }
            .orEmpty(),
        billNumber = rows.firstNotNullOfOrNull { billNo.find(it)?.groupValues?.get(1) }.orEmpty(),
        date = rows.firstNotNullOfOrNull { dateIn(it) }?.takeIf { !it.isAfter(today) },
    )

    private fun findTotal(rows: List<String>): Long? {
        fun search(keyword: Regex): Long? {
            for (index in rows.indices.reversed()) {
                val row = rows[index]
                val match = keyword.find(row) ?: continue
                if (notTotal.containsMatchIn(row)) continue
                val onSameRow = lastAmount(row.substring(match.range.last + 1))
                val value = onSameRow ?: rows.getOrNull(index + 1)?.let { lastAmount(it) }
                if (value != null && value > 0) return value
            }
            return null
        }
        return search(strongTotal) ?: search(anyTotal)
    }

    private fun lastAmount(text: String): Long? =
        amount.findAll(text).lastOrNull()?.let { Money.parseToPaisa(it.value) }

    /** Bills in Pakistan are written day-month-year. */
    private fun dateIn(row: String): LocalDate? {
        val (day, month, year) = dayMonthYear.find(row)?.destructured ?: return null
        return try {
            LocalDate.of(year.toInt(), month.toInt(), day.toInt())
        } catch (e: DateTimeException) {
            null
        }
    }
}
