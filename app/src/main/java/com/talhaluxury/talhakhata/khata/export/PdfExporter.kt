package com.talhaluxury.talhakhata.khata.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.time.LocalDate

/**
 * Draws report tables on A4 pages with the phone's own PDF support (no library).
 * Every page has the business name, page number and the date it was made.
 */
object PdfExporter {
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 36f
    private const val ROW_H = 18f
    private const val FOOTER_Y = 820f

    private class PageSpec(val table: ReportTable, val first: Boolean, val rows: List<List<Cell>>, val totals: List<Cell>?)

    /** Splits a table into pages. Heights are fixed, so the page count is known before drawing. */
    private fun paginate(table: ReportTable): List<PageSpec> {
        val allRows = table.rows
        val headerHeight = 24f + 20f + (if (table.subtitle.isBlank()) 0f else 16f) + table.headerLines.size * 15f + 12f
        val firstTop = MARGIN + headerHeight
        val otherTop = MARGIN + 20f
        val bottom = FOOTER_Y - 14f
        val firstCapacity = maxOf(((bottom - firstTop) / ROW_H).toInt() - 1, 1) // minus the column header row
        val otherCapacity = maxOf(((bottom - otherTop) / ROW_H).toInt() - 1, 1)

        val pages = ArrayList<PageSpec>()
        var index = 0
        var first = true
        while (true) {
            val capacity = if (first) firstCapacity else otherCapacity
            val end = minOf(index + capacity, allRows.size)
            val chunk = allRows.subList(index, end)
            index = end
            val last = index >= allRows.size
            // The totals row needs one more line; if it does not fit, it goes on its own page.
            val totalsFit = chunk.size < capacity
            if (last && (table.totals == null || totalsFit)) {
                pages.add(PageSpec(table, first, chunk, table.totals))
                break
            }
            pages.add(PageSpec(table, first, chunk, null))
            first = false
            if (last) {
                pages.add(PageSpec(table, false, emptyList(), table.totals))
                break
            }
        }
        return pages
    }

    private fun columnWidths(table: ReportTable, width: Float, paint: Paint): FloatArray {
        val count = table.columns.size
        val want = FloatArray(count) { i ->
            var longest = paint.measureText(table.columns[i])
            for (row in table.rows.take(200)) {
                if (i < row.size) longest = maxOf(longest, paint.measureText(row[i].text))
            }
            longest = longest.coerceIn(28f, 170f) + 8f
            longest
        }
        val total = want.sum()
        return FloatArray(count) { want[it] / total * width }
    }

    private fun fit(text: String, width: Float, paint: Paint): String {
        if (paint.measureText(text) <= width) return text
        val count = paint.breakText(text, true, maxOf(width - paint.measureText("..."), 1f), null)
        return text.take(count) + "..."
    }

    fun render(businessName: String, tables: List<ReportTable>): ByteArray {
        require(tables.isNotEmpty()) { "Nothing to write" }
        val pages = tables.flatMap { paginate(it) }
        val document = PdfDocument()
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = Color.rgb(20, 24, 40) }
        val bold = Paint(body).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val small = Paint(body).apply { textSize = 8f; color = Color.GRAY }
        val line = Paint().apply { color = Color.rgb(200, 204, 214); strokeWidth = 0.6f }
        val band = Paint().apply { color = Color.rgb(228, 240, 234) }
        val today = com.talhaluxury.talhakhata.core.DateTimeFormats.date(LocalDate.now())
        val width = PAGE_W - 2 * MARGIN

        val result = try {
            pages.forEachIndexed { number, spec ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, number + 1).create())
                val canvas = page.canvas
                val table = spec.table
                var y = MARGIN

                if (spec.first) {
                    canvas.drawText(businessName.ifBlank { "Talha Khata" }, MARGIN, y + 14f, Paint(bold).apply { textSize = 15f })
                    y += 24f
                    canvas.drawText(table.title, MARGIN, y + 12f, Paint(bold).apply { textSize = 12f })
                    y += 20f
                    if (table.subtitle.isNotBlank()) {
                        canvas.drawText(table.subtitle, MARGIN, y + 8f, body)
                        y += 16f
                    }
                    table.headerLines.forEach {
                        canvas.drawText(fit(it, width, body), MARGIN, y + 8f, body)
                        y += 15f
                    }
                    y += 12f
                } else {
                    canvas.drawText(
                        fit(businessName.ifBlank { "Talha Khata" } + " - " + table.title, width, small),
                        MARGIN, y + 8f, small,
                    )
                    y += 20f
                }

                val widths = columnWidths(table, width, body)
                fun drawRow(cells: List<String>, style: Paint, shaded: Boolean) {
                    if (shaded) canvas.drawRect(MARGIN, y, MARGIN + width, y + ROW_H, band)
                    var x = MARGIN
                    for (i in widths.indices) {
                        val text = fit(cells.getOrElse(i) { "" }, widths[i] - 6f, style)
                        if (i in table.rightAligned) {
                            style.textAlign = Paint.Align.RIGHT
                            canvas.drawText(text, x + widths[i] - 3f, y + 12f, style)
                        } else {
                            style.textAlign = Paint.Align.LEFT
                            canvas.drawText(text, x + 3f, y + 12f, style)
                        }
                        x += widths[i]
                    }
                    style.textAlign = Paint.Align.LEFT
                    canvas.drawLine(MARGIN, y + ROW_H, MARGIN + width, y + ROW_H, line)
                    y += ROW_H
                }

                drawRow(table.columns, bold, shaded = true)
                spec.rows.forEach { row -> drawRow(row.map { it.text }, body, shaded = false) }
                spec.totals?.let { totals -> drawRow(totals.map { it.text }, bold, shaded = true) }

                canvas.drawText("Page ${number + 1} of ${pages.size}", PAGE_W - MARGIN - 60f, FOOTER_Y, small)
                canvas.drawText("Made with Talha Khata on $today", MARGIN, FOOTER_Y, small)
                document.finishPage(page)
            }
            val out = ByteArrayOutputStream()
            document.writeTo(out)
            out.toByteArray()
        } finally {
            document.close()
        }
        return result
    }
}
