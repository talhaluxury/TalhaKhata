package com.talhaluxury.talhakhata.ui.trade

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.data.repository.TradeRepository
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TradeListViewModel(private val repository: TradeRepository) : ViewModel() {
    val type = repository.type

    /** null while loading. */
    val entries = repository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null as List<TradeEntry>?)

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }

    fun pay(id: String, amountText: String, account: PaymentAccount) {
        val amount = Money.parseToPaisa(amountText)
        if (amount == null) {
            _error.value = "Enter a valid amount"
            return
        }
        viewModelScope.launch {
            try {
                repository.recordPayment(id, amount, account, LocalDate.now(), LocalTime.now())
            } catch (e: IllegalArgumentException) {
                _error.value = e.message
            }
        }
    }

    fun clearError() {
        _error.value = null
    }
}
