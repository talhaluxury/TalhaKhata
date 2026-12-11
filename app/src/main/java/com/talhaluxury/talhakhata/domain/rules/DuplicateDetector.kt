package com.talhaluxury.talhakhata.domain.rules

import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.domain.model.CashDraft
import com.talhaluxury.talhakhata.domain.model.CashEntry
import com.talhaluxury.talhakhata.domain.model.TradeDraft
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import com.talhaluxury.talhakhata.domain.model.TradeType

sealed interface DuplicateCheck {
    data object None : DuplicateCheck
    /** Possibly a duplicate: ask the user. */
    data class Warn(val message: String) : DuplicateCheck
    /** Certainly the same document: refuse. */
    data class Block(val message: String) : DuplicateCheck
}

object DuplicateDetector {
    private fun String.key() = trim().lowercase().replace(Regex("\\s+"), " ")

    fun check(type: TradeType, draft: TradeDraft, existing: List<TradeEntry>, editingId: String? = null): DuplicateCheck {
        val others = existing.filter { it.id != editingId }
        val party = draft.partyName.key()
        val number = draft.billNumber.key()

        if (type == TradeType.MARKET_BILL && number.isNotEmpty()) {
            val sameNumber = others.filter { it.partyName.key() == party && it.billNumber.key() == number }
            if (sameNumber.any { it.details.date == draft.details.date }) {
                return DuplicateCheck.Block(
                    "Bill ${draft.billNumber.trim()} from ${draft.partyName.trim()} on this date is already saved.",
                )
            }
            if (sameNumber.isNotEmpty()) {
                return DuplicateCheck.Warn(
                    "This supplier already has a bill with number ${draft.billNumber.trim()} on another date.",
                )
            }
        }

        val similar = others.any {
            it.details.amountPaisa == draft.details.amountPaisa &&
                it.details.date == draft.details.date &&
                it.partyName.key() == party &&
                if (type == TradeType.MARKET_BILL) {
                    // Two different invoice numbers mean two different bills.
                    number.isEmpty() || it.billNumber.key().isEmpty()
                } else {
                    it.details.description.key() == draft.details.description.key()
                }
        }
        return if (similar) {
            DuplicateCheck.Warn("A similar ${type.singular} of ${Money.format(draft.details.amountPaisa)} is already saved for this date.")
        } else {
            DuplicateCheck.None
        }
    }

    fun checkCash(draft: CashDraft, existing: List<CashEntry>, editingId: String? = null): DuplicateCheck {
        val similar = existing.any {
            it.id != editingId &&
                it.kind == draft.kind &&
                it.details.amountPaisa == draft.details.amountPaisa &&
                it.details.date == draft.details.date &&
                it.details.description.key() == draft.details.description.key()
        }
        return if (similar) DuplicateCheck.Warn("The same money movement is already saved for this date.") else DuplicateCheck.None
    }
}
