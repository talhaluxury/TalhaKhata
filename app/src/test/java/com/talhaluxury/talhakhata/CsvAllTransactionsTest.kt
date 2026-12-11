package com.talhaluxury.talhakhata

import com.talhaluxury.talhakhata.domain.model.CashEntry
import com.talhaluxury.talhakhata.domain.model.CashKind
import com.talhaluxury.talhakhata.domain.model.EntryDetails
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import com.talhaluxury.talhakhata.domain.report.CsvExporter
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvAllTransactionsTest {
    private val day = LocalDate.of(2026, 12, 11)

    private fun trade(id: String, amount: Long, date: LocalDate, description: String, paid: Long) = TradeEntry(
        id = id,
        details = EntryDetails(amount, date, LocalTime.NOON, description, "c"),
        categoryName = "Stock",
        partyName = "",
        billNumber = "",
        paidPaisa = paid,
    )

    private fun cash(id: String, amount: Long, kind: CashKind) = CashEntry(
        id = id,
        details = EntryDetails(amount, day, LocalTime.NOON, "Float", "c"),
        categoryName = "Owner money",
        kind = kind,
        account = PaymentAccount.CASH,
    )

    private fun rowsOf(csv: String) = csv.removePrefix("\uFEFF").trimEnd().split("\r\n")

    @Test fun listsEveryRecordOnceOldestFirstWithoutRepeatingPayments() {
        val csv = CsvExporter.allTransactions(
            sales = listOf(trade("s", 1_000, day, "Rice sale", 1_000)),
            bills = listOf(trade("b", 5_000, day.minusDays(1), "Stock", 0)),
            expenses = listOf(trade("e", 300, day, "Tea", 300)),
            cash = listOf(cash("c1", 20_000, CashKind.OWNER_DEPOSIT), cash("p", 1_000, CashKind.SALE_RECEIPT)),
        )
        val rows = rowsOf(csv)
        // Header, the bill (oldest), the sale, the expense and the owner's deposit. The sale's payment is not listed again.
        assertEquals(5, rows.size)
        assertTrue(rows[0].startsWith("Type,Date,Time"))
        assertTrue(rows[1].startsWith("Market bill,2026-12-10"))
        assertEquals("Sale,2026-12-11,12:00,,,Rice sale,Stock,10.00,10.00,0.00,", rows[2])
        assertTrue(rows[3].startsWith("Expense,2026-12-11"))
        assertEquals("Owner put money in,2026-12-11,12:00,,,Float,Owner money,200.00,,,", rows[4])
    }

    @Test fun anEmptyBookStillHasAHeader() {
        val rows = rowsOf(CsvExporter.allTransactions(emptyList(), emptyList(), emptyList(), emptyList()))
        assertEquals(1, rows.size)
    }

    @Test fun textThatLooksLikeAFormulaIsNeutralised() {
        val csv = CsvExporter.allTransactions(listOf(trade("s", 100, day, "=1+1", 0)), emptyList(), emptyList(), emptyList())
        assertTrue(csv.contains("'=1+1"))
    }
}
