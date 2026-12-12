package com.talhaluxury.talhakhata.khata.export

/** CSV with a byte-order mark so Excel shows Urdu text correctly. Money is written as plain rupees. */
object CsvWriter {
    private fun escape(value: String): String {
        // A leading = + - @ can be run as a formula in Excel; a quote in front keeps it as text.
        val safe = if (value.isNotEmpty() && value[0] in "=+@" ) "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + safe.replace("\"", "\"\"") + "\""
        } else {
            safe
        }
    }

    private fun cell(c: Cell): String = if (c.number != null) {
        escape(if (c.isMoney) ExportText.plainRupees(c.number) else c.number.toString())
    } else {
        escape(c.text)
    }

    fun write(table: ReportTable): ByteArray {
        val out = StringBuilder()
        out.append(table.title).append("\r\n")
        if (table.subtitle.isNotBlank()) out.append(escape(table.subtitle)).append("\r\n")
        table.headerLines.forEach { out.append(escape(it)).append("\r\n") }
        out.append("\r\n")
        out.append(table.columns.joinToString(",") { escape(it) }).append("\r\n")
        table.rows.forEach { row -> out.append(row.joinToString(",") { cell(it) }).append("\r\n") }
        table.totals?.let { totals -> out.append(totals.joinToString(",") { cell(it) }).append("\r\n") }
        return byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + out.toString().toByteArray(Charsets.UTF_8)
    }
}
