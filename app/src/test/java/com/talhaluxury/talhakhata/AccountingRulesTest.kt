package com.talhaluxury.talhakhata

import com.talhaluxury.talhakhata.domain.model.CashEntry
import com.talhaluxury.talhakhata.domain.model.CashKind
import com.talhaluxury.talhakhata.domain.model.EntryDetails
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.domain.model.TradeDraft
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.domain.report.CsvExporter
import com.talhaluxury.talhakhata.domain.report.HistoryBuilder
import com.talhaluxury.talhakhata.domain.report.HistoryKind
import com.talhaluxury.talhakhata.domain.report.ReportBuilder
import com.talhaluxury.talhakhata.domain.report.ReportPeriod
import com.talhaluxury.talhakhata.domain.report.Search
import com.talhaluxury.talhakhata.domain.rules.DuplicateCheck
import com.talhaluxury.talhakhata.domain.rules.DuplicateDetector
import com.talhaluxury.talhakhata.domain.rules.Payment
import com.talhaluxury.talhakhata.domain.rules.PaymentChange
import com.talhaluxury.talhakhata.domain.rules.PaymentPlan
import com.talhaluxury.talhakhata.domain.validation.EntryValidator
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountingRulesTest {
    private val day = LocalDate.of(2026, 12, 11)
    private val noon = LocalTime.NOON

    private fun details(amount: Long, date: LocalDate = day) = EntryDetails(amount, date, noon, "Rice", "c")

    private fun entry(id: String, amount: Long, party: String = "Ali Traders", number: String = "", paid: Long = 0) =
        TradeEntry(id, details(amount), "Stock", party, number, paid)

    private fun draft(amount: Long, paid: Long = 0, number: String = "", party: String = "Ali Traders") =
        TradeDraft(details(amount), party, number, paid, PaymentAccount.CASH)

    private fun cash(id: String, amount: Long, kind: CashKind, linked: String? = null) =
        CashEntry(id, details(amount), "Cash", kind, PaymentAccount.CASH, linked)

    @Test fun aPaidBillIsCountedOnceAsPurchaseAndOnceAsCashPaid() {
        val bill = entry("b", 5_000, paid = 5_000)
        val payment = cash("p", 5_000, CashKind.BILL_PAYMENT, "b")
        val range = ReportPeriod.DAILY.rangeFor(day)
        val report = ReportBuilder.build(range, emptyList(), listOf(bill), emptyList(), listOf(payment))
        assertEquals(5_000L, report.purchasesPaisa)
        assertEquals(0L, report.expensesPaisa)
        assertEquals(5_000L, report.moneyOutPaisa)
        assertEquals(-5_000L, report.netCashFlowPaisa)
        val history = HistoryBuilder.build(
            emptyList(), listOf(bill), emptyList(), listOf(payment), HistoryKind.ALL, null, "",
        )
        assertEquals(1, history.size)
    }

    @Test fun sameInvoiceIsRefusedAndSimilarEntryIsQuestioned() {
        val existing = listOf(entry("b", 5_000, number = "45"))
        assertTrue(
            DuplicateDetector.check(TradeType.MARKET_BILL, draft(9_000, number = " 45 ", party = "ali  traders"), existing)
                is DuplicateCheck.Block,
        )
        assertEquals(
            DuplicateCheck.None,
            DuplicateDetector.check(TradeType.MARKET_BILL, draft(5_000, number = "46"), existing),
        )
        assertTrue(DuplicateDetector.check(TradeType.MARKET_BILL, draft(5_000), existing) is DuplicateCheck.Warn)
        assertTrue(DuplicateDetector.check(TradeType.SALE, draft(5_000), existing) is DuplicateCheck.Warn)
        // Editing an entry does not clash with itself.
        assertEquals(
            DuplicateCheck.None,
            DuplicateDetector.check(TradeType.MARKET_BILL, draft(5_000, number = "45"), existing, "b"),
        )
    }

    @Test fun editingAFullyPaidEntryCorrectsItsPayment() {
        val old = details(5_000)
        val made = Payment("p", 5_000, day, noon, PaymentAccount.CASH)
        val change = PaymentPlan.forEdit(listOf(made), old, draft(500, paid = 500)) as PaymentChange.Update
        assertEquals(500L, change.payment.amountPaisa)
        assertEquals(PaymentChange.Delete("p"), PaymentPlan.forEdit(listOf(made), old, draft(500)))
        assertTrue(PaymentPlan.forEdit(emptyList(), old, draft(500, paid = 500)) is PaymentChange.Insert)
    }

    @Test fun laterPaymentKeepsItsDateAndSeveralPaymentsAreNotRewritten() {
        val old = details(5_000, day.minusDays(5))
        val later = Payment("p", 5_000, day, noon, PaymentAccount.BANK)
        val moved = draft(5_000, paid = 5_000).copy(details = details(5_000, day.minusDays(4)))
        assertEquals(day, (PaymentPlan.forEdit(listOf(later), old, moved) as PaymentChange.Update).payment.date)

        val two = listOf(later.copy(amountPaisa = 2_000), later.copy(id = "q", amountPaisa = 2_000))
        assertEquals(PaymentChange.Keep, PaymentPlan.forEdit(two, old, draft(4_000)))
        assertThrows(IllegalArgumentException::class.java) { PaymentPlan.forEdit(two, old, draft(3_999)) }
    }

    @Test fun futureDatesAreRejected() {
        assertNotNull(EntryValidator.validate(details(100, day.plusDays(1)), today = day))
    }

    @Test fun searchFindsAmountsAndNames() {
        val item = entry("a", 150_000)
        assertTrue(Search.matches(item, "1500"))
        assertTrue(Search.matches(item, "1,500"))
        assertTrue(Search.matches(item, "ali"))
        assertTrue(!Search.matches(item, "sugar"))
    }

    @Test fun csvIsExactAndSafe() {
        assertEquals("'=1+1", CsvExporter.cell("=1+1"))
        assertEquals("\"a,\"\"b\"\"\"", CsvExporter.cell("a,\"b\""))
        assertEquals("-0.05", CsvExporter.amount(-5))
        assertEquals("1234567.89", CsvExporter.amount(123_456_789))
        val csv = CsvExporter.trades(TradeType.MARKET_BILL, listOf(entry("a", 150_000, number = "7", paid = 50_000)))
        assertTrue(csv.contains("1500.00,500.00,1000.00"))
        assertTrue(csv.contains("Supplier"))
    }
}
