package com.talhaluxury.talhakhata

import com.talhaluxury.talhakhata.domain.model.EntryDetails
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.domain.model.TradeDraft
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.domain.rules.DuplicateCheck
import com.talhaluxury.talhakhata.domain.rules.DuplicateDetector
import com.talhaluxury.talhakhata.domain.scan.BillChecks
import com.talhaluxury.talhakhata.domain.scan.ScanNotes
import com.talhaluxury.talhakhata.domain.scan.ScannedItem
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanSupportTest {
    private val day = LocalDate.of(2026, 12, 11)

    private fun details(amount: Long) = EntryDetails(amount, day, LocalTime.NOON, "Bill from Ali Traders", "c")

    private fun saved(amount: Long, party: String, number: String) =
        TradeEntry("b", details(amount), "Stock", party, number, 0)

    private fun scanned(amount: Long, party: String, number: String) =
        TradeDraft(details(amount), party, number, 0, PaymentAccount.CASH)

    @Test fun totalsThatAddUpGiveNoWarning() {
        assertNull(BillChecks.totalsWarning(280_000, 255_000, 25_000, null))
        // Rounding of up to one rupee is accepted.
        assertNull(BillChecks.totalsWarning(280_050, 255_000, 25_000, null))
    }

    @Test fun totalsThatDoNotAddUpAreFlagged() {
        assertNotNull(BillChecks.totalsWarning(290_000, 255_000, 25_000, null))
        assertNotNull(BillChecks.totalsWarning(100_000, 255_000, null, null))
        // Without a tax figure, a higher total can simply include tax that was not read.
        assertNull(BillChecks.totalsWarning(280_000, 255_000, null, null))
        assertNull(BillChecks.totalsWarning(null, 255_000, 25_000, null))
    }

    @Test fun itemsThatDoNotMatchTheSubtotalAreFlagged() {
        val items = listOf(ScannedItem("Rice", 180_000), ScannedItem("Sugar", 20_000))
        assertNull(BillChecks.itemsWarning(items, 200_000))
        assertNotNull(BillChecks.itemsWarning(items, 255_000))
        assertNull(BillChecks.itemsWarning(items.take(1), 255_000))
    }

    @Test fun scanNotesListTheDetailsAndStayWithinTheLimit() {
        val items = listOf(ScannedItem("Rice 5kg", 180_000))
        val notes = ScanNotes.build("Paid by Ali", 255_000, 25_000, null, items, 1_000)
        assertTrue(notes.startsWith("Paid by Ali"))
        assertTrue(ScanNotes.isScanned(notes))
        assertTrue(notes.contains("Tax: Rs 250"))
        assertTrue(notes.contains("- Rice 5kg: Rs 1,800"))

        val many = (1..200).map { ScannedItem("Item number $it", 10_000) }
        assertTrue(ScanNotes.build("", null, null, null, many, 1_000).length <= 1_000)
    }

    @Test fun listPreviewHidesTheItemList() {
        val notes = ScanNotes.build("Paid by Ali", 255_000, null, null, listOf(ScannedItem("Rice", 100_000)), 1_000)
        assertEquals("Paid by Ali\nScanned bill", ScanNotes.preview(notes))
        assertEquals("Plain note", ScanNotes.preview("Plain note"))
        assertFalse(ScanNotes.isScanned("Plain note"))
    }

    @Test fun repeatedScansOfTheSameInvoiceAreRefused() {
        val existing = listOf(saved(280_000, "Ali Traders", "4587"))
        // Same bill read again with different punctuation, case and a dropped leading zero.
        assertTrue(
            DuplicateDetector.check(TradeType.MARKET_BILL, scanned(280_000, "ALI TRADERS.", "04587"), existing)
                is DuplicateCheck.Block,
        )
        // A different amount does not make it a different bill.
        assertTrue(
            DuplicateDetector.check(TradeType.MARKET_BILL, scanned(290_000, "Ali Traders", "4587"), existing)
                is DuplicateCheck.Block,
        )
    }

    @Test fun sameAmountDateAndShopWithoutAnInvoiceNumberIsQuestioned() {
        val existing = listOf(saved(280_000, "Ali Traders", ""))
        assertTrue(
            DuplicateDetector.check(TradeType.MARKET_BILL, scanned(280_000, "Ali Traders", ""), existing)
                is DuplicateCheck.Warn,
        )
        assertEquals(
            DuplicateCheck.None,
            DuplicateDetector.check(TradeType.MARKET_BILL, scanned(280_000, "Other Shop", ""), existing),
        )
    }
}
