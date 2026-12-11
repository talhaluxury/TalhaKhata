package com.talhaluxury.talhakhata.domain.model

import java.time.LocalDate
import java.time.LocalTime

/** Fields every money record must have. */
data class EntryDetails(
    val amountPaisa: Long,
    val date: LocalDate,
    val time: LocalTime,
    val description: String,
    val categoryId: String,
    val notes: String = "",
)

data class TradeDraft(
    val details: EntryDetails,
    val partyName: String = "",
    val billNumber: String = "",
    /** Money that changed hands now. 0 means fully on credit (udhaar). */
    val paidNowPaisa: Long,
    val account: PaymentAccount,
    /** Market bills only. */
    val imagePath: String = "",
    /** Market bills only: SHA-256 of the scanned photo, empty for bills typed in by hand. */
    val scanFingerprint: String = "",
)

data class CashDraft(
    val details: EntryDetails,
    val kind: CashKind,
    val account: PaymentAccount,
)

data class TradeEntry(
    val id: String,
    val details: EntryDetails,
    val categoryName: String,
    val partyName: String,
    val billNumber: String,
    val paidPaisa: Long,
    val imagePath: String = "",
) {
    val outstandingPaisa: Long get() = details.amountPaisa - paidPaisa
}

data class CashEntry(
    val id: String,
    val details: EntryDetails,
    val categoryName: String,
    val kind: CashKind,
    val account: PaymentAccount,
    /** Id of the sale, bill or expense this pays; null for manual money movements. */
    val linkedId: String? = null,
)

/**
 * Deliberately has no "profit" figure. Purchases, expenses and cash movement are different
 * things; profit needs stock and cost-of-goods data and belongs to a later phase.
 */
data class DashboardSummary(
    val salesPaisa: Long = 0,
    val purchasesPaisa: Long = 0,
    val expensesPaisa: Long = 0,
    val cashInPaisa: Long = 0,
    val cashOutPaisa: Long = 0,
    val balances: Map<PaymentAccount, Long> = emptyMap(),
    val receivablePaisa: Long = 0,
    val billsPayablePaisa: Long = 0,
    val expensesPayablePaisa: Long = 0,
) {
    val totalBalancePaisa: Long get() = balances.values.sum()
}
