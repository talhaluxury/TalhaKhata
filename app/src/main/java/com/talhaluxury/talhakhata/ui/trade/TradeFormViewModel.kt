package com.talhaluxury.talhakhata.ui.trade

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.data.repository.CategoryRepository
import com.talhaluxury.talhakhata.data.repository.TradeRepository
import com.talhaluxury.talhakhata.domain.model.EntryDetails
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.domain.model.TradeDraft
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.domain.validation.EntryValidator
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PaymentMode(val title: String) { FULL("Paid in full"), PART("Part paid"), CREDIT("Udhaar") }

data class TradeFormState(
    val amount: String = "",
    val date: LocalDate = LocalDate.now(),
    val time: LocalTime = LocalTime.now(),
    val description: String = "",
    val categoryId: String = "",
    val partyName: String = "",
    val billNumber: String = "",
    val notes: String = "",
    val paymentMode: PaymentMode = PaymentMode.FULL,
    val partAmount: String = "",
    val account: PaymentAccount = PaymentAccount.CASH,
    val error: String? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
)

class TradeFormViewModel(
    private val repository: TradeRepository,
    categories: CategoryRepository,
) : ViewModel() {
    val type = repository.type

    val categories = categories.observeActive()
        .map { all -> all.filter { it.type == type.categoryType } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _state = MutableStateFlow(
        TradeFormState(
            // Market bills are commonly bought on credit; never assume cash left the drawer.
            paymentMode = if (type == TradeType.MARKET_BILL) PaymentMode.CREDIT else PaymentMode.FULL,
        ),
    )
    val state = _state.asStateFlow()

    fun edit(change: (TradeFormState) -> TradeFormState) {
        _state.update { change(it).copy(error = null) }
    }

    fun save() {
        val form = _state.value
        if (form.saving || form.saved) return

        val amount = Money.parseToPaisa(form.amount) ?: return fail("Enter a valid amount")
        val paidNow = when (form.paymentMode) {
            PaymentMode.FULL -> amount
            PaymentMode.CREDIT -> 0L
            PaymentMode.PART -> Money.parseToPaisa(form.partAmount) ?: return fail("Enter the amount paid")
        }
        val draft = TradeDraft(
            details = EntryDetails(amount, form.date, form.time, form.description, form.categoryId, form.notes),
            partyName = form.partyName,
            billNumber = form.billNumber,
            paidNowPaisa = paidNow,
            account = form.account,
        )
        EntryValidator.validate(type, draft)?.let { return fail(it) }

        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                repository.add(draft)
                _state.update { it.copy(saving = false, saved = true) }
            } catch (e: IllegalArgumentException) {
                _state.update { it.copy(saving = false, error = e.message) }
            }
        }
    }

    private fun fail(message: String) {
        _state.update { it.copy(error = message) }
    }
}
