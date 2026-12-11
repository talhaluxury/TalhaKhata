package com.talhaluxury.talhakhata

import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.domain.scan.BillTextParser
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    }

    @Test fun doesNotGuessWithoutATotal() {
        val bill = BillTextParser.parse(listOf("Khan Store", "Phone 03001234567", "Sub Total 500"), today)
        assertNull(bill.totalPaisa)
        assertNull(bill.date)
    }

    @Test fun grandTotalWinsAndInputRoundTrips() {
        val bill = BillTextParser.parse(listOf("Grand Total", "1,250.50", "Total items 3"), today)
        assertEquals(125_050L, bill.totalPaisa)
        assertEquals("1250.50", Money.toInput(125_050))
    }
}
