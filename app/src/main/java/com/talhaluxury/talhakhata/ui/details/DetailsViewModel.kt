package com.talhaluxury.talhakhata.ui.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.data.repository.CashRepository
import com.talhaluxury.talhakhata.data.repository.TradeRepository
import com.talhaluxury.talhakhata.domain.model.CashEntry
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DetailsState(
    val loading: Boolean = true,
    val entry: TradeEntry? = null,
    val payments: List<CashEntry> = emptyList(),
)

class DetailsViewModel(
    private val repository: TradeRepository,
    private val cash: CashRepository,
    private val id: String,
) : ViewModel() {
    val type = repository.type

    val state = combine(repository.observeAll(), cash.observeAll()) { entries, money ->
        DetailsState(
            loading = false,
            entry = entries.firstOrNull { it.id == id },
            payments = money.filter { it.linkedId == id }.sortedBy { it.details.date },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailsState())

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    fun delete() {
        viewModelScope.launch {
            try {
                repository.delete(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = "The ${type.singular} could not be deleted. Nothing was changed."
            }
        }
    }

    fun deletePayment(paymentId: String) {
        viewModelScope.launch {
            try {
                cash.delete(paymentId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = "The payment could not be deleted. Nothing was changed."
            }
        }
    }

    fun pay(amountText: String, account: PaymentAccount) {
        val amount = Money.parseToPaisa(amountText)
        if (amount == null) {
            _error.value = "Enter a valid amount"
            return
        }
        viewModelScope.launch {
            try {
                repository.recordPayment(id, amount, account, LocalDate.now(), LocalTime.now())
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _error.value = e.message
            } catch (e: Exception) {
                _error.value = "The payment could not be saved. Nothing was changed."
            }
        }
    }

    fun clearError() {
        _error.value = null
    }
}
