package com.talhaluxury.talhakhata

import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.domain.scan.BillTextParser
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BillTextParserTest {
    private val today = LocalDate.of(2026, 12, 11)

    @Test fun readsAPrintedBill() {
        val bill = BillTextParser.parse(
            listOf(
                "Ali Traders", "Wholesale Store", "Invoice # 4587", "Date: 10-12-2026",
                "Rice 5kg 1,800", "Sugar 1kg 200", "Subtotal: 2,550", "Tax: 250", "TOTAL: Rs. 2,800",
            ),
            today,
        )
        assertEquals(280_000L, bill.totalPaisa)
        assertEquals("Ali Traders", bill.supplierName)
        assertEquals("4587", bill.billNumber)
        assertEquals(LocalDate.of(2026, 12, 10), bill.date)
        assertEquals(255_000L, bill.subtotalPaisa)
        assertEquals(25_000L, bill.taxPaisa)
        assertTrue(bill.totalChecked)
    }

    @Test fun doesNotGuessWithoutATotal() {
        val bill = BillTextParser.parse(listOf("Khan Store", "Phone 03001234567", "Sub Total 500"), today)
        assertNull(bill.totalPaisa)
        assertNull(bill.date)
        // The subtotal is offered as a suggestion, never filled in.
        assertEquals(listOf(50_000L), bill.suggestions)
    }

    @Test fun grandTotalWinsAndInputRoundTrips() {
        val bill = BillTextParser.parse(listOf("Grand Total", "1,250.50", "Total items 3"), today)
        assertEquals(125_050L, bill.totalPaisa)
        assertEquals("1250.50", Money.toInput(125_050))
    }

    @Test fun theLargestNumberIsNotTheTotal() {
        val bill = BillTextParser.parse(
            listOf(
                "Al Madina Store", "Bill No: 7781", "Date: 05/12/2026",
                "Oil 5L 2,400", "Flour 20kg 3,600",
                "Sub Total 6,000", "GST 17% 1,020", "Discount 100", "Grand Total 6,920",
                "Cash 10,000", "Change 3,080",
            ),
            today,
        )
        assertEquals(692_000L, bill.totalPaisa)
        assertEquals("GRAND TOTAL", bill.totalLabel.uppercase())
        assertEquals(600_000L, bill.subtotalPaisa)
        assertEquals(102_000L, bill.taxPaisa)
        assertEquals(10_000L, bill.discountPaisa)
        assertTrue(bill.totalChecked)
        assertEquals("7781", bill.billNumber)
        assertEquals(LocalDate.of(2026, 12, 5), bill.date)
        assertEquals("Al Madina Store", bill.supplierName)
        assertEquals(listOf("Oil 5L", "Flour 20kg"), bill.items.map { it.name })
        assertEquals(listOf(240_000L, 360_000L), bill.items.map { it.amountPaisa })
    }

    @Test fun twoDifferentTotalsWithoutProofAreNotGuessed() {
        val bill = BillTextParser.parse(listOf("Karim Bros", "Total 1,200", "Total 1,500"), today)
        assertNull(bill.totalPaisa)
        assertEquals(listOf(120_000L, 150_000L), bill.suggestions)
    }

    @Test fun previousBalanceIsNotTheTotal() {
        val bill = BillTextParser.parse(listOf("Noor Traders", "Soap 600", "Previous Balance Total 5,000", "Total 600"), today)
        assertEquals(60_000L, bill.totalPaisa)
    }

    @Test fun totalOnTheNextRow() {
        val bill = BillTextParser.parse(listOf("Zam Zam Mart", "NET PAYABLE", "Rs 4,550"), today)
        assertEquals(455_000L, bill.totalPaisa)
    }

    @Test fun aTotalLabelWithoutAnAmountGivesNothing() {
        val bill = BillTextParser.parse(listOf("Khan Store", "Tel 0300-1234567", "Total", "Thank you"), today)
        assertNull(bill.totalPaisa)
    }

    @Test fun percentagesAreNotAmounts() {
        val bill = BillTextParser.parse(listOf("Shop One", "Tax 17%", "Total 1,170"), today)
        assertNull(bill.taxPaisa)
        assertEquals(117_000L, bill.totalPaisa)
    }

    @Test fun readsUrduLabelsAndDigits() {
        val bill = BillTextParser.parse(listOf("احمد اسٹور", "انوائس نمبر ۱۲۳", "کل رقم ۲٬۸۰۰"), today)
        assertEquals(280_000L, bill.totalPaisa)
        assertEquals("123", bill.billNumber)
        assertEquals("احمد اسٹور", bill.supplierName)
    }

    @Test fun datesInSeveralWritings() {
        assertEquals(LocalDate.of(2026, 12, 10), BillTextParser.parse(listOf("Shop", "Dated 10 Dec 2026"), today).date)
        assertEquals(LocalDate.of(2026, 12, 9), BillTextParser.parse(listOf("Shop", "2026-12-09"), today).date)
        assertEquals(LocalDate.of(2026, 12, 10), BillTextParser.parse(listOf("Shop", "Date 10/12/26"), today).date)
        assertEquals(LocalDate.of(2026, 12, 3), BillTextParser.parse(listOf("Shop", "Dec 3, 2026"), today).date)
    }

    @Test fun aFutureDateIsIgnoredAndTheDateLabelIsPreferred() {
        assertNull(BillTextParser.parse(listOf("Shop", "Date: 05/01/2027"), today).date)
        val bill = BillTextParser.parse(listOf("Shop", "Due 20/12/2026", "Date: 08/12/2026"), today)
        assertEquals(LocalDate.of(2026, 12, 8), bill.date)
    }

    @Test fun anInvoiceNumberIsNotADate() {
        assertEquals("", BillTextParser.parse(listOf("Shop", "Invoice: 10-12-2026"), today).billNumber)
        assertEquals("INV-2026/15", BillTextParser.parse(listOf("Shop", "Invoice No: INV-2026/15"), today).billNumber)
    }

    @Test fun shopNameSkipsFrameAndContactRows() {
        val bill = BillTextParser.parse(listOf("Cash Memo", "Phone: 0300 1234567", "Billal Traders", "Rice 500"), today)
        assertEquals("Billal Traders", bill.supplierName)
    }

    @Test fun itemsLikeCashewAreNotTreatedAsSummaryRows() {
        val bill = BillTextParser.parse(listOf("Dry Fruit House", "Cashew nuts 500", "Almonds 800", "Total 1,300"), today)
        assertEquals(2, bill.items.size)
        assertEquals(130_000L, bill.totalPaisa)
        assertTrue(bill.totalChecked)
    }

    @Test fun emptyInputGivesEmptyResult() {
        val bill = BillTextParser.parse(emptyList(), today)
        assertNull(bill.totalPaisa)
        assertEquals("", bill.supplierName)
        assertFalse(bill.totalChecked)
    }
}
