package com.talhaluxury.talhakhata.khata.export

import com.talhaluxury.talhakhata.core.Money

/** One table cell. [number] is set for money (in paisa) and counts, so Excel gets real numbers. */
data class Cell(val text: String, val number: Long? = null, val isMoney: Boolean = false) {
    companion object {
        fun text(value: String) = Cell(value)
        fun money(paisa: Long) = Cell(Money.format(paisa), paisa, true)
        fun count(value: Long) = Cell(value.toString(), value, false)
    }
}

/** A finished report or document, ready to be shown, saved as PDF / Excel / CSV, shared or printed. */
data class ReportTable(
    val title: String,
    val subtitle: String,
    /** Lines under the title, such as "Supplier: Ali Traders". */
    val headerLines: List<String>,
    val columns: List<String>,
    val rows: List<List<Cell>>,
    val totals: List<Cell>?,
    val rightAligned: Set<Int>,
    val sheetName: String,
    val fileName: String,
)

object ExportText {
    /** Money without "Rs" or commas, e.g. "1500.50", written without any floating point. */
    fun plainRupees(paisa: Long): String {
        val sign = if (paisa < 0) "-" else ""
        val value = kotlin.math.abs(paisa)
        return sign + (value / 100).toString() + "." + (value % 100).toString().padStart(2, '0')
    }

    /** A safe file name part: letters, digits, underscore. */
    fun safe(text: String): String {
        val cleaned = text.trim().replace(Regex("[^A-Za-z0-9]+"), "_").trim('_')
        return cleaned.ifEmpty { "Report" }
    }
}
