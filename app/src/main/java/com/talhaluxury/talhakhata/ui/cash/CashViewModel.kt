package com.talhaluxury.talhakhata.ui.cash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.data.local.DefaultCategories
import com.talhaluxury.talhakhata.data.repository.CashRepository
import com.talhaluxury.talhakhata.data.repository.CategoryRepository
import com.talhaluxury.talhakhata.domain.model.CashDraft
import com.talhaluxury.talhakhata.domain.model.CashEntry
import com.talhaluxury.talhakhata.domain.model.CashKind
import com.talhaluxury.talhakhata.domain.model.CategoryType
import com.talhaluxury.talhakhata.domain.model.EntryDetails
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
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

data class CashFormState(
    val amount: String = "",
    val date: LocalDate = LocalDate.now(),
    val time: LocalTime = LocalTime.now(),
    val description: String = "",
    val categoryId: String = "",
    val notes: String = "",
    val kind: CashKind = CashKind.OWNER_DEPOSIT,
    val account: PaymentAccount = PaymentAccount.CASH,
    val error: String? = null,
    val saving: Boolean = false,
)

class CashViewModel(private val cash: CashRepository, categories: CategoryRepository) : ViewModel() {
    val entries = cash.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null as List<CashEntry>?)

    val categories = categories.observeActive()
        .map { all -> all.filter { it.type == CategoryType.CASH && it.id !in DefaultCategories.systemIds } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** null while the add dialog is closed. */
    private val _form = MutableStateFlow<CashFormState?>(null)
    val form = _form.asStateFlow()

    fun openForm() {
        _form.value = CashFormState()
    }

    fun closeForm() {
        _form.value = null
    }

    fun edit(change: (CashFormState) -> CashFormState) {
        _form.update { current -> current?.let { change(it).copy(error = null) } }
    }

    fun save() {
        val form = _form.value ?: return
        if (form.saving) return
        val amount = Money.parseToPaisa(form.amount) ?: return fail("Enter a valid amount")
        val draft = CashDraft(
            details = EntryDetails(amount, form.date, form.time, form.description, form.categoryId, form.notes),
            kind = form.kind,
            account = form.account,
        )
        EntryValidator.validate(draft.details)?.let { return fail(it) }

        _form.update { it?.copy(saving = true) }
        viewModelScope.launch {
            try {
                cash.addManual(draft)
                _form.value = null
            } catch (e: IllegalArgumentException) {
                _form.update { it?.copy(saving = false, error = e.message) }
            }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch { cash.delete(id) }
    }

    private fun fail(message: String) {
        _form.update { it?.copy(error = message) }
    }
}
