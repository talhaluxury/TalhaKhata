package com.talhaluxury.talhakhata.domain.validation

import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.domain.model.EntryDetails
import com.talhaluxury.talhakhata.domain.model.TradeDraft
import com.talhaluxury.talhakhata.domain.model.TradeType
import java.time.LocalDate

/** Rules shared by the ViewModels (for messages) and repositories (as the last line of defence). */
object EntryValidator {
    const val MAX_TEXT = 200
    const val MAX_NOTES = 1_000

    fun validate(details: EntryDetails, today: LocalDate = LocalDate.now()): String? = when {
        details.amountPaisa <= 0 -> "Enter an amount greater than zero"
        details.amountPaisa > Money.MAX_PAISA -> "Amount is too large"
        details.description.isBlank() -> "Enter a description"
        details.description.length > MAX_TEXT -> "Description is too long"
        details.notes.length > MAX_NOTES -> "Notes are too long"
        details.date.isAfter(today) -> "Date cannot be in the future"
        details.categoryId.isBlank() -> "Choose a category"
        else -> null
    }

    fun validate(type: TradeType, draft: TradeDraft): String? =
        validate(draft.details) ?: when {
            type == TradeType.MARKET_BILL && draft.partyName.isBlank() -> "Enter the supplier name"
            draft.partyName.length > MAX_TEXT || draft.billNumber.length > MAX_TEXT -> "Name or number is too long"
            draft.paidNowPaisa < 0 -> "Paid amount cannot be negative"
            draft.paidNowPaisa > draft.details.amountPaisa -> "Paid amount is more than the total"
            else -> null
        }

    fun validatePayment(amountPaisa: Long, outstandingPaisa: Long): String? = when {
        amountPaisa <= 0 -> "Enter an amount greater than zero"
        amountPaisa > outstandingPaisa -> "Amount is more than what is outstanding"
        else -> null
    }
}
