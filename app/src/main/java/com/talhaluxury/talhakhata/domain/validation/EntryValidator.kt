package com.talhaluxury.talhakhata.domain.validation

import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.domain.model.EntryDetails
import com.talhaluxury.talhakhata.domain.model.TradeDraft
import com.talhaluxury.talhakhata.domain.model.TradeType

/** Rules shared by the ViewModels (for messages) and repositories (as the last line of defence). */
object EntryValidator {
    fun validate(details: EntryDetails): String? = when {
        details.amountPaisa <= 0 -> "Enter an amount greater than zero"
        details.amountPaisa > Money.MAX_PAISA -> "Amount is too large"
        details.description.isBlank() -> "Enter a description"
        details.categoryId.isBlank() -> "Choose a category"
        else -> null
    }

    fun validate(type: TradeType, draft: TradeDraft): String? =
        validate(draft.details) ?: when {
            type == TradeType.MARKET_BILL && draft.partyName.isBlank() -> "Enter the supplier name"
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
