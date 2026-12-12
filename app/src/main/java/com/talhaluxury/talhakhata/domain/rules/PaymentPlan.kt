package com.talhaluxury.talhakhata.domain.rules

import com.talhaluxury.talhakhata.domain.model.EntryDetails
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.domain.model.TradeDraft
import java.time.LocalDate
import java.time.LocalTime

data class Payment(
    val id: String,
    val amountPaisa: Long,
    val date: LocalDate,
    val time: LocalTime,
    val account: PaymentAccount,
)

sealed interface PaymentChange {
    data object Keep : PaymentChange
    data class Insert(val payment: Payment) : PaymentChange
    data class Update(val payment: Payment) : PaymentChange
    data class Delete(val id: String) : PaymentChange
}

/** What must happen to the cash book when a sale, bill or expense is edited. */
object PaymentPlan {
    fun forEdit(existing: List<Payment>, old: EntryDetails, new: TradeDraft): PaymentChange {
        // Several payments are real history: never rewrite them, only refuse an impossible total.
        if (existing.size > 1) {
            require(new.details.amountPaisa >= existing.sumOf { it.amountPaisa }) {
                "Payments already recorded are more than this amount. Delete a payment first."
            }
            return PaymentChange.Keep
        }
        val paid = new.paidNowPaisa
        val current = existing.firstOrNull()
        if (current == null) {
            return if (paid > 0) {
                PaymentChange.Insert(Payment("", paid, new.details.date, new.details.time, new.account))
            } else {
                PaymentChange.Keep
            }
        }
        if (paid == 0L) return PaymentChange.Delete(current.id)
        // A payment made together with the entry moves with it; a later payment keeps its own date.
        val madeWithEntry = current.date == old.date && current.time == old.time
        return PaymentChange.Update(
            current.copy(
                amountPaisa = paid,
                date = if (madeWithEntry) new.details.date else current.date,
                time = if (madeWithEntry) new.details.time else current.time,
                account = new.account,
            ),
        )
    }
}
