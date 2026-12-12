package com.talhaluxury.talhakhata.khata

import com.talhaluxury.talhakhata.domain.report.DateRange
import com.talhaluxury.talhakhata.khata.data.KhataSnapshot
import com.talhaluxury.talhakhata.khata.data.PurchaseBillEntity
import com.talhaluxury.talhakhata.khata.data.PurchaseItemEntity
import com.talhaluxury.talhakhata.khata.data.SaleEntity
import com.talhaluxury.talhakhata.khata.data.SaleItemEntity
import com.talhaluxury.talhakhata.khata.data.SupplierEntity
import com.talhaluxury.talhakhata.khata.data.SupplierPaymentEntity
import com.talhaluxury.talhakhata.khata.domain.PayMethod
import com.talhaluxury.talhakhata.khata.domain.SaleType
import com.talhaluxury.talhakhata.khata.export.Cell
import com.talhaluxury.talhakhata.khata.export.CsvWriter
import com.talhaluxury.talhakhata.khata.export.ExportText
import com.talhaluxury.talhakhata.khata.export.ReportBuilders
import com.talhaluxury.talhakhata.khata.export.ReportKind
import com.talhaluxury.talhakhata.khata.export.ReportTable
import com.talhaluxury.talhakhata.khata.export.XlsxWriter
import java.io.ByteArrayInputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private fun day(d: Int): LocalDate = LocalDate.of(2026, 12, d)
private fun rs(r: Long): Long = r * 100

class KhataExportTest {
    private fun table(vararg rows: List<Cell>, name: String = "Sheet") = ReportTable(
        title = "Test report",
        subtitle = "All dates",
        headerLines = listOf("Supplier: Ali"),
        columns = listOf("Name", "Amount", "Qty"),
        rows = rows.toList(),
        totals = listOf(Cell.text("Total"), Cell.money(150_050), Cell.count(5)),
        rightAligned = setOf(1, 2),
        sheetName = name,
        fileName = "Test",
    )

    private fun unzip(bytes: ByteArray): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                result[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        return result
    }

    @Test fun plainRupeesHasNoFloatingPointErrors() {
        assertEquals("1500.50", ExportText.plainRupees(150_050))
        assertEquals("0.05", ExportText.plainRupees(5))
        assertEquals("-0.05", ExportText.plainRupees(-5))
        assertEquals("10.00", ExportText.plainRupees(1_000))
    }

    @Test fun fileNamePartsAreSafe() {
        assertEquals("Ali_Traders", ExportText.safe(" Ali Traders! "))
        assertEquals("Report", ExportText.safe("???"))
    }

    @Test fun csvQuotesCommasAndWritesPlainNumbers() {
        val bytes = CsvWriter.write(
            table(listOf(Cell.text("Smith, John"), Cell.money(150_050), Cell.count(3)), listOf(Cell.text("=SUM(A1)"), Cell.money(5), Cell.count(1))),
        )
        assertEquals(0xEF.toByte(), bytes[0])
        val text = bytes.toString(Charsets.UTF_8)
        assertTrue(text.contains("\"Smith, John\",1500.50,3"))
        assertTrue(text.contains("'=SUM(A1),0.05,1"))
        assertTrue(text.contains("Name,Amount,Qty"))
        assertTrue(text.contains("Total,1500.50,5"))
    }

    @Test fun xlsxIsAZipWithOneSheetPerTableAndRealNumbers() {
        val bytes = XlsxWriter.write(
            listOf(
                table(listOf(Cell.text("A & B <x>"), Cell.money(150_050), Cell.count(3)), name = "Purchases"),
                table(listOf(Cell.text("Z"), Cell.money(100), Cell.count(1)), name = "Sales"),
            ),
        )
        val files = unzip(bytes)
        assertTrue(files.containsKey("[Content_Types].xml"))
        assertTrue(files.containsKey("xl/workbook.xml"))
        assertTrue(files.containsKey("xl/styles.xml"))
        assertTrue(files.containsKey("xl/worksheets/sheet1.xml"))
        assertTrue(files.containsKey("xl/worksheets/sheet2.xml"))
        val workbook = files.getValue("xl/workbook.xml")
        assertTrue(workbook.contains("name=\"Purchases\""))
        assertTrue(workbook.contains("name=\"Sales\""))
        val sheet1 = files.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet1.contains("A &amp; B &lt;x&gt;"))
        assertTrue(sheet1.contains("<v>1500.50</v>"))
        assertTrue(sheet1.contains("<v>3</v>"))
    }

    @Test fun sheetNamesAreShortUniqueAndLegal() {
        val names = XlsxWriter.sheetNames(
            listOf(
                table(name = "A/B:C"),
                table(name = "Same"),
                table(name = "Same"),
                table(name = "x".repeat(40)),
            ),
        )
        assertEquals(4, names.size)
        assertEquals(4, names.map { it.lowercase() }.toSet().size)
        names.forEach {
            assertTrue(it.length <= 31)
            assertTrue(it.none { c -> c in ":\\/?*[]" })
        }
    }

    // ---- report builders ----

    private fun sampleSnapshot(): KhataSnapshot = KhataSnapshot(
        suppliers = listOf(SupplierEntity("s1", "Ali Traders", "0300", "", 0, "", 1)),
        bills = listOf(PurchaseBillEntity("b1", "s1", day(1), "A-7", "", "", rs(1_000), rs(400), PayMethod.CASH, 1)),
        billItems = listOf(PurchaseItemEntity("i1", "b1", 0, "Suit A", 10, rs(100), rs(1_000))),
        supplierPayments = listOf(SupplierPaymentEntity("p1", "s1", day(5), rs(200), PayMethod.BANK, "", "", 2)),
        sales = listOf(SaleEntity("x1", null, "Walk-in", day(6), SaleType.CASH, "", rs(300), rs(300), PayMethod.CASH, 3)),
        saleItems = listOf(SaleItemEntity("si1", "x1", 0, "Suit A", 2, rs(150), rs(300))),
    )

    @Test fun supplierLedgerReportHasRealRecordsAndTotals() {
        val table = ReportBuilders.build(ReportKind.SUPPLIER_LEDGER, sampleSnapshot(), null, "s1")
        // opening row + bill + paid-with-bill + payment
        assertEquals(4, table.rows.size)
        assertEquals(rs(1_000), table.totals!![3].number)
        assertEquals(rs(600), table.totals!![4].number)
        assertEquals(rs(400), table.totals!![5].number)
        assertTrue(table.headerLines.first().contains("Ali Traders"))
    }

    @Test fun supplierLedgerReportNeedsASupplier() {
        val failed = runCatching { ReportBuilders.build(ReportKind.SUPPLIER_LEDGER, sampleSnapshot(), null, null) }
        assertTrue(failed.isFailure)
    }

    @Test fun purchaseBillDocumentListsItemsAndBalance() {
        val table = ReportBuilders.purchaseBill(sampleSnapshot(), "b1")
        assertEquals(1, table.rows.size)
        assertEquals(rs(1_000), table.totals!![3].number)
        assertTrue(table.headerLines.any { it.contains("Ali Traders") })
        assertTrue(table.fileName.startsWith("Purchase_Bill_A_7"))
    }

    @Test fun reportsOnlyIncludeRecordsInsideTheDateRange() {
        val snap = sampleSnapshot()
        val onlyFirstWeek = ReportBuilders.purchases(snap, DateRange(day(2), day(3)), null)
        assertEquals(0, onlyFirstWeek.rows.size)
        val sales = ReportBuilders.dailySales(snap, DateRange(day(6), day(6)), null)
        assertEquals(1, sales.rows.size)
        assertEquals(rs(300), sales.totals!![5].number)
    }

    @Test fun everythingWorkbookHasASheetForEachRecordType() {
        val tables = ReportBuilders.everything(sampleSnapshot(), null)
        val names = XlsxWriter.sheetNames(tables)
        listOf(
            "Purchases", "Purchase Items", "Supplier Ledger", "Supplier Payments", "Sales", "Sale Items",
            "Customers", "Customer Payments", "Expenses", "Inventory", "Cash Book",
        ).forEach { assertTrue("missing sheet $it", names.contains(it)) }
        val bytes = XlsxWriter.write(tables)
        assertTrue(unzip(bytes).containsKey("xl/worksheets/sheet11.xml"))
    }

    @Test fun periodLabelsMakeUnderstandableFileNames() {
        assertEquals("December_2026", ReportBuilders.periodLabel(DateRange(day(1), day(31))))
        assertEquals("11_December_2026", ReportBuilders.periodLabel(DateRange(day(11), day(11))))
        assertEquals("All_time", ReportBuilders.periodLabel(null))
    }

    @Test fun profitAndLossReportShowsTheCostMethod() {
        val table = ReportBuilders.profitLoss(sampleSnapshot(), null)
        assertTrue(table.headerLines.first().contains("weighted average"))
        // sales 300, cost of 2 suits at 100 = 200, net 100
        assertEquals(rs(100), table.totals!![1].number)
    }
}
