package com.talhaluxury.talhakhata.domain.scan

import com.talhaluxury.talhakhata.core.Money
import java.time.DateTimeException
import java.time.LocalDate

data class ScannedItem(val name: String, val amountPaisa: Long)

/**
 * What the text reader found on a bill. Every value is only a suggestion: the user checks and
 * corrects it before anything is saved. A value that could not be found with confidence is
 * null or empty, never a guess.
 */
data class ScannedBill(
    val totalPaisa: Long?,
    val supplierName: String,
    val billNumber: String,
    val date: LocalDate?,
    val subtotalPaisa: Long? = null,
    val taxPaisa: Long? = null,
    val discountPaisa: Long? = null,
    val items: List<ScannedItem> = emptyList(),
    /** The words next to the total on the bill, e.g. "GRAND TOTAL". Empty when no total was found. */
    val totalLabel: String = "",
    /** True when subtotal, discount and tax (or the items) add up to the total. */
    val totalChecked: Boolean = false,
    /** Amounts that might be the total when it was not certain. Never filled in automatically. */
    val suggestions: List<Long> = emptyList(),
    /** The recognised text, one entry per printed row. */
    val rows: List<String> = emptyList(),
)

/**
 * Reads the text rows of a printed bill (English; Urdu words and digits are understood when the
 * text reader provides them). When unsure it returns nothing instead of guessing, and it never
 * treats "the biggest number" as the total.
 */
object BillTextParser {
    private const val MAX_INTEGER_DIGITS = 9
    private const val LETTERS_ALLOWED_IN_AMOUNT_ROW = 3

    /** Not preceded by a digit, not followed by a digit, a percent sign, or letters ("5kg"). */
    private val amount = Regex(
        """(?<!\d)(?:\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)(?![\d%\p{L}]|\.\d|\s*%)""",
    )

    private val strongTotal = Regex(
        """(?<![\p{L}])(?:(?:grand|net)\s*total|total\s*(?:amount|payable|due|bill)|(?:amount|net)\s*payable|""" +
            """amount\s*due|net\s*(?:amount|bill)|bill\s*total|invoice\s*total|kul\s*ra[kq]am|""" +
            """کل\s*رقم|قابل\s*ادائیگی|کل\s*بل)""",
        RegexOption.IGNORE_CASE,
    )
    private val anyTotal = Regex("""(?<![\p{L}])(?:total|kul|ٹوٹل|کل)(?![\p{L}])""", RegexOption.IGNORE_CASE)
    private val notTotal = Regex(
        """sub\s*-?\s*total|سب\s*ٹوٹل|total\s*(?:items?|qty|quantity|discount|tax|saving|weight|pieces|pcs)|""" +
            """(?:items?|qty)\s*total""",
        RegexOption.IGNORE_CASE,
    )
    private val skipRow = Regex(
        """previous|prev\.?\s*bal|arrears|old\s*balance|b/f|received|tendered|change\s*due|پچھلا|وصول""",
        RegexOption.IGNORE_CASE,
    )
    private val subtotal = Regex("""sub\s*-?\s*total|سب\s*ٹوٹل|ذیلی\s*کل""", RegexOption.IGNORE_CASE)
    private val discount = Regex("""(?<![\p{L}])(?:discount|disc|رعایت|چھوٹ)""", RegexOption.IGNORE_CASE)
    private val tax = Regex(
        """(?<![\p{L}])(?:(?:sales|service|further)\s*tax|tax|gst|vat|ٹیکس|جی\s*ایس\s*ٹی)(?![\p{L}])""",
        RegexOption.IGNORE_CASE,
    )
    private val notTax = Regex("""tax\s*invoice|ntn|strn|cnic|reg(?:istration)?\s*(?:no|#)|gst\s*(?:no|#)""", RegexOption.IGNORE_CASE)
    private val totalTax = Regex("""total\s*tax|tax\s*total""", RegexOption.IGNORE_CASE)

    private val billNo = Regex(
        """(?<![\p{L}\p{N}])(?:invoice|inv|bill|receipt|cash\s*memo|memo|slip|بل|انوائس|رسید)\s*""" +
            """(?:no\b\.?|number\b|nbr|#|نمبر)?\s*[:#.\-]?\s*([A-Za-z0-9/-]*\d[A-Za-z0-9/-]*)""",
        RegexOption.IGNORE_CASE,
    )

    private val numericDate = Regex("""(?<!\d)(\d{1,2})[-/.](\d{1,2})[-/.](\d{4}|\d{2})(?!\d)""")
    private val isoDate = Regex("""(?<!\d)(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})(?!\d)""")
    private val dayMonthName = Regex("""(?<!\d)(\d{1,2})[\s-]*([A-Za-z]{3,9})\.?[\s,-]*(\d{4}|\d{2})(?!\d)""")
    private val monthNameDay = Regex("""(?<![\p{L}])([A-Za-z]{3,9})\.?\s+(\d{1,2})(?:st|nd|rd|th)?,?\s+(\d{4})(?!\d)""")
    private val dateLabel = Regex("""(?<![\p{L}])(?:date|dt|تاریخ)""", RegexOption.IGNORE_CASE)
    private val notIssueDate = Regex("""due|expiry|expires|exp\b|valid""", RegexOption.IGNORE_CASE)
    private val months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

    /** Words that make a row part of the bill's frame, not a shop name or an item. */
    private val frameWord = Regex(
        """(?<![\p{L}])(?:invoice|bill|receipt|date|total|cash\s*memo|memo|estimate|thank(?:s|\s*you)?|customer|""" +
            """cashier|salesman|time|slip|تاریخ|ٹوٹل|بل)(?![\p{L}])""",
        RegexOption.IGNORE_CASE,
    )
    private val contactWord = Regex("""phone|tel\b|mobile|cell|fax|cnic|ntn|strn|address|www|http|@|\.com""", RegexOption.IGNORE_CASE)
    private val columnHeader = Regex("""(?<![\p{L}])(?:item|qty|quantity|rate|price|description|particulars|amount)(?![\p{L}])""", RegexOption.IGNORE_CASE)
    private val summaryWord = Regex(
        """(?<![\p{L}])(?:total|tax|gst|vat|discount|cash|change|paid|balance|tender|round(?:ing|ed)?|received|""" +
            """credit|due|net|payable|saving|points|ٹوٹل|ٹیکس|رقم|رعایت)(?![\p{L}])""",
        RegexOption.IGNORE_CASE,
    )
    private val currencySuffix = Regex("""\s*(?:rs\.?|pkr|₨)\s*$""", RegexOption.IGNORE_CASE)

    fun parse(rawRows: List<String>, today: LocalDate): ScannedBill {
        val rows = rawRows.map { normalise(it) }.filter { it.isNotBlank() }

        val subtotalValue = candidates(rows, subtotal, allowNext = true).lastOrNull()?.value
        val discountValue = candidates(rows, discount, allowNext = false).lastOrNull()?.value
        val taxValue = findTax(rows)
        val items = findItems(rows)
        val itemsSum = items.sumOf { it.amountPaisa }

        fun agrees(value: Long): Boolean {
            if (subtotalValue != null && BillChecks.near(value, subtotalValue - (discountValue ?: 0) + (taxValue ?: 0))) return true
            return items.size >= 2 && BillChecks.near(value, itemsSum - (discountValue ?: 0) + (taxValue ?: 0))
        }

        val strong = candidates(rows, strongTotal, allowNext = true)
        val weak = candidates(rows, anyTotal, allowNext = true)
        val picked: Candidate? = when {
            strong.isNotEmpty() -> strong.lastOrNull { agrees(it.value) } ?: strong.last()
            else -> {
                val distinct = weak.map { it.value }.distinct()
                when {
                    distinct.size == 1 -> weak.last()
                    else -> weak.filter { agrees(it.value) }.takeIf { found -> found.map { it.value }.distinct().size == 1 }?.last()
                }
            }
        }

        val suggestions = if (picked != null) emptyList() else buildList {
            addAll(weak.map { it.value })
            if (subtotalValue != null) add(subtotalValue - (discountValue ?: 0) + (taxValue ?: 0))
        }.filter { it > 0 }.distinct().take(4)

        return ScannedBill(
            totalPaisa = picked?.value,
            supplierName = findSupplier(rows),
            billNumber = findBillNumber(rows),
            date = findDate(rows, today),
            subtotalPaisa = subtotalValue,
            taxPaisa = taxValue,
            discountPaisa = discountValue,
            items = items,
            totalLabel = picked?.label.orEmpty(),
            totalChecked = picked != null && agrees(picked.value),
            suggestions = suggestions,
            rows = rows,
        )
    }

    /** Arabic-Indic and Persian digits become ordinary digits so that amounts can be read. */
    internal fun normalise(row: String): String = buildString(row.length) {
        for (ch in row) {
            append(
                when (ch) {
                    in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')
                    in '\u06F0'..'\u06F9' -> '0' + (ch - '\u06F0')
                    '\u066C' -> ','
                    '\u066B' -> '.'
                    '\u00A0' -> ' '
                    else -> ch
                },
            )
        }
    }.trim()

    private data class Candidate(val row: Int, val value: Long, val label: String)

    /** Rows that carry [keyword] together with a positive amount after it. */
    private fun candidates(rows: List<String>, keyword: Regex, allowNext: Boolean): List<Candidate> =
        rows.indices.mapNotNull { index ->
            val row = rows[index]
            val match = keyword.find(row) ?: return@mapNotNull null
            val isTotalKeyword = keyword === strongTotal || keyword === anyTotal
            if (isTotalKeyword && notTotal.containsMatchIn(row)) return@mapNotNull null
            if (skipRow.containsMatchIn(row)) return@mapNotNull null
            val value = valueAfter(rows, index, match.range.last + 1, allowNext) ?: return@mapNotNull null
            Candidate(index, value, match.value.trim())
        }

    private fun valueAfter(rows: List<String>, index: Int, from: Int, allowNext: Boolean): Long? {
        lastAmount(rows[index].substring(from))?.let { return it.takeIf { value -> value > 0 } }
        if (!allowNext) return null
        // Some layouts put the amount on the next row, alone (or with just "Rs").
        val next = rows.getOrNull(index + 1) ?: return null
        if (next.count { it.isLetter() } > LETTERS_ALLOWED_IN_AMOUNT_ROW) return null
        return lastAmount(next)?.takeIf { it > 0 }
    }

    private fun amountsIn(text: String): List<Long> = amount.findAll(text).mapNotNull { match ->
        val integerDigits = match.value.substringBefore('.').replace(",", "").length
        if (integerDigits > MAX_INTEGER_DIGITS) null else Money.parseToPaisa(match.value)
    }.toList()

    private fun lastAmount(text: String): Long? = amountsIn(text).lastOrNull()

    private fun findTax(rows: List<String>): Long? {
        val taxRows = rows.indices.filter { index ->
            tax.containsMatchIn(rows[index]) && !notTax.containsMatchIn(rows[index]) && !skipRow.containsMatchIn(rows[index])
        }.mapNotNull { index ->
            val match = tax.find(rows[index]) ?: return@mapNotNull null
            valueAfter(rows, index, match.range.last + 1, allowNext = false)?.let { index to it }
        }
        if (taxRows.isEmpty()) return null
        // A "Total tax" row already includes the other tax rows.
        taxRows.lastOrNull { totalTax.containsMatchIn(rows[it.first]) }?.let { return it.second }
        return taxRows.sumOf { it.second }
    }

    private fun findItems(rows: List<String>): List<ScannedItem> {
        val firstSummary = rows.indexOfFirst {
            strongTotal.containsMatchIn(it) || anyTotal.containsMatchIn(it) || subtotal.containsMatchIn(it) ||
                (tax.containsMatchIn(it) && !notTax.containsMatchIn(it))
        }.takeIf { it >= 0 } ?: rows.size
        return rows.take(firstSummary).mapNotNull { itemOf(it) }.take(MAX_ITEMS)
    }

    private fun itemOf(row: String): ScannedItem? {
        if (frameWord.containsMatchIn(row) || summaryWord.containsMatchIn(row)) return null
        if (columnHeader.containsMatchIn(row) || (contactWord.containsMatchIn(row) && row.any { it.isDigit() })) return null
        val last = amount.findAll(row).lastOrNull() ?: return null
        val value = amountsIn(last.value).firstOrNull()?.takeIf { it > 0 } ?: return null
        if (row.substring(last.range.last + 1).trim().trim('/', '-', '=').isNotEmpty()) return null
        val name = row.substring(0, last.range.first).replace(currencySuffix, "").trim().trimEnd(':', '-', '.', ' ')
        if (name.count { it.isLetter() } < 2) return null
        return ScannedItem(name, value)
    }

    private fun findSupplier(rows: List<String>): String = rows.take(6).withIndex().firstOrNull { (index, row) ->
        row.count { it.isLetter() } >= 3 &&
            row.count { it.isDigit() } <= row.length / 2 &&
            !frameWord.containsMatchIn(row) &&
            !columnHeader.containsMatchIn(row) &&
            !(contactWord.containsMatchIn(row) && (row.any { it.isDigit() } || row.contains(':'))) &&
            !(index >= 2 && itemOf(row) != null)
    }?.value.orEmpty()

    private fun findBillNumber(rows: List<String>): String {
        for (row in rows) {
            for (match in billNo.findAll(row)) {
                val number = match.groupValues[1].trim('-', '/')
                // "Invoice: 10-12-2026" is a date, not a number.
                if (number.isEmpty() || numericDate.matches(number) || isoDate.matches(number)) continue
                return number
            }
        }
        return ""
    }

    private fun findDate(rows: List<String>, today: LocalDate): LocalDate? {
        val valid = { date: LocalDate? -> date?.takeIf { !it.isAfter(today) && it.year >= 2000 } }
        val labelled = rows.filter { dateLabel.containsMatchIn(it) && !notIssueDate.containsMatchIn(it) }
        val others = rows.filter { it !in labelled && !notIssueDate.containsMatchIn(it) }
        return (labelled + others).firstNotNullOfOrNull { valid(dateIn(it)) }
    }

    /** Bills in Pakistan are written day-month-year. */
    private fun dateIn(row: String): LocalDate? {
        isoDate.find(row)?.destructured?.let { (year, month, day) ->
            return build(year.toInt(), month.toInt(), day.toInt())
        }
        numericDate.find(row)?.destructured?.let { (day, month, year) ->
            return build(fullYear(year), month.toInt(), day.toInt())
        }
        dayMonthName.find(row)?.destructured?.let { (day, month, year) ->
            monthNumber(month)?.let { return build(fullYear(year), it, day.toInt()) }
        }
        monthNameDay.find(row)?.destructured?.let { (month, day, year) ->
            monthNumber(month)?.let { return build(year.toInt(), it, day.toInt()) }
        }
        return null
    }

    private fun fullYear(text: String): Int = if (text.length == 2) 2000 + text.toInt() else text.toInt()

    private fun monthNumber(name: String): Int? =
        months.indexOf(name.take(3).lowercase()).takeIf { it >= 0 }?.plus(1)

    private fun build(year: Int, month: Int, day: Int): LocalDate? = try {
        LocalDate.of(year, month, day)
    } catch (e: DateTimeException) {
        null
    }

    private const val MAX_ITEMS = 60
}
