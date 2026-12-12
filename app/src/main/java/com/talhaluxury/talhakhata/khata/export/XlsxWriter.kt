package com.talhaluxury.talhakhata.khata.export

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Writes a plain .xlsx workbook without any library: a ZIP of a few XML files.
 * Each table becomes one worksheet. Text is stored inline, money and counts as real numbers.
 */
object XlsxWriter {
    private fun xml(text: String): String {
        val sb = StringBuilder(text.length + 8)
        for (ch in text) {
            when {
                ch == '&' -> sb.append("&amp;")
                ch == '<' -> sb.append("&lt;")
                ch == '>' -> sb.append("&gt;")
                ch == '"' -> sb.append("&quot;")
                ch.code < 32 && ch != '\n' && ch != '\t' -> Unit // not allowed in XML 1.0
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun column(index: Int): String {
        var n = index
        val sb = StringBuilder()
        do {
            sb.append(('A'.code + n % 26).toChar())
            n = n / 26 - 1
        } while (n >= 0)
        return sb.reverse().toString()
    }

    /** Excel sheet names: at most 31 characters, none of : \ / ? * [ ], and unique. */
    fun sheetNames(tables: List<ReportTable>): List<String> {
        val used = HashSet<String>()
        return tables.map { table ->
            var base = table.sheetName.replace(Regex("[:\\\\/?*\\[\\]]"), " ").trim().ifEmpty { "Sheet" }.take(31)
            var name = base
            var n = 2
            while (!used.add(name.lowercase())) {
                val suffix = " ($n)"
                name = base.take(31 - suffix.length) + suffix
                n++
            }
            name
        }
    }

    private fun textCell(ref: String, text: String, style: Int): String =
        "<c r=\"$ref\" t=\"inlineStr\" s=\"$style\"><is><t xml:space=\"preserve\">${xml(text)}</t></is></c>"

    private fun valueCell(ref: String, c: Cell, style: Int): String =
        if (c.number != null) {
            val text = if (c.isMoney) ExportText.plainRupees(c.number) else c.number.toString()
            "<c r=\"$ref\" s=\"$style\"><v>$text</v></c>"
        } else {
            textCell(ref, c.text, style)
        }

    private fun sheetXml(table: ReportTable): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        sb.append("<cols><col min=\"1\" max=\"${maxOf(table.columns.size, 1)}\" width=\"18\" customWidth=\"1\"/></cols>")
        sb.append("<sheetData>")
        var row = 1
        fun textRow(text: String, style: Int) {
            sb.append("<row r=\"$row\">").append(textCell("A$row", text, style)).append("</row>")
            row++
        }
        textRow(table.title, 1)
        if (table.subtitle.isNotBlank()) textRow(table.subtitle, 0)
        table.headerLines.forEach { textRow(it, 0) }
        row++ // blank line
        sb.append("<row r=\"$row\">")
        table.columns.forEachIndexed { i, name -> sb.append(textCell("${column(i)}$row", name, 1)) }
        sb.append("</row>")
        row++
        for (cells in table.rows) {
            sb.append("<row r=\"$row\">")
            cells.forEachIndexed { i, c -> sb.append(valueCell("${column(i)}$row", c, 0)) }
            sb.append("</row>")
            row++
        }
        table.totals?.let { totals ->
            sb.append("<row r=\"$row\">")
            totals.forEachIndexed { i, c -> sb.append(valueCell("${column(i)}$row", c, 1)) }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    fun write(tables: List<ReportTable>): ByteArray {
        require(tables.isNotEmpty()) { "Nothing to write" }
        val names = sheetNames(tables)
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            fun put(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            val head = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            put(
                "[Content_Types].xml",
                head + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                    "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                    "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                    "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
                    "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
                    tables.indices.joinToString("") {
                        "<Override PartName=\"/xl/worksheets/sheet${it + 1}.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
                    } +
                    "</Types>",
            )
            put(
                "_rels/.rels",
                head + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                    "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
                    "</Relationships>",
            )
            put(
                "xl/workbook.xml",
                head + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
                    "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>" +
                    names.mapIndexed { i, n -> "<sheet name=\"${xml(n)}\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>" }.joinToString("") +
                    "</sheets></workbook>",
            )
            put(
                "xl/_rels/workbook.xml.rels",
                head + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                    tables.indices.joinToString("") {
                        "<Relationship Id=\"rId${it + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet${it + 1}.xml\"/>"
                    } +
                    "<Relationship Id=\"rId${tables.size + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
                    "</Relationships>",
            )
            put(
                "xl/styles.xml",
                head + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
                    "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
                    "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>" +
                    "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill></fills>" +
                    "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
                    "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
                    "<cellXfs count=\"2\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
                    "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/></cellXfs>" +
                    "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>" +
                    "</styleSheet>",
            )
            tables.forEachIndexed { i, table -> put("xl/worksheets/sheet${i + 1}.xml", sheetXml(table)) }
        }
        return bytes.toByteArray()
    }
}
