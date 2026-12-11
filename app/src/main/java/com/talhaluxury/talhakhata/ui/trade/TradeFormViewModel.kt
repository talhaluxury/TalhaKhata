package com.talhaluxury.talhakhata.ui.trade

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.data.images.ImageStore
import com.talhaluxury.talhakhata.data.repository.CategoryRepository
import com.talhaluxury.talhakhata.data.repository.TradeRepository
import com.talhaluxury.talhakhata.data.scan.ScanResult
import com.talhaluxury.talhakhata.domain.model.EntryDetails
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.domain.model.TradeDraft
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.domain.rules.DuplicateCheck
import com.talhaluxury.talhakhata.domain.validation.EntryValidator
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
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
    /** Shown when the entry's category has since been removed from the list. */
    val categoryName: String = "",
    val partyName: String = "",
    val billNumber: String = "",
    val notes: String = "",
    val paymentMode: PaymentMode = PaymentMode.FULL,
    val partAmount: String = "",
    val account: PaymentAccount = PaymentAccount.CASH,
    val imageName: String = "",
    /** When editing: how many payments exist and their total. */
    val paymentCount: Int = 0,
    val paidSoFarPaisa: Long = 0,
    val loading: Boolean = false,
    val error: String? = null,
    val duplicateWarning: String? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
)

class TradeFormViewModel(
    private val repository: TradeRepository,
    categories: CategoryRepository,
    private val images: ImageStore,
    private val editingId: String? = null,
    scanned: ScanResult? = null,
) : ViewModel() {
    val type = repository.type
    val isEditing = editingId != null

    val categories = categories.observeActive()
        .map { all -> all.filter { it.type == type.categoryType } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _state = MutableStateFlow(
        TradeFormState(
            // Market bills are commonly bought on credit; never assume cash left the drawer.
            paymentMode = if (type == TradeType.MARKET_BILL) PaymentMode.CREDIT else PaymentMode.FULL,
            loading = editingId != null,
        ),
    )
    val state = _state.asStateFlow()

    /** Photos copied in by this form; unused ones are deleted when it closes. */
    private val addedImages = mutableSetOf<String>()
    private var savedImage = ""

    init {
        if (editingId != null) load(editingId) else if (scanned != null) prefill(scanned)
    }

    private fun load(id: String) {
        viewModelScope.launch {
            val found = repository.load(id)
            if (found == null) {
                _state.update { it.copy(loading = false, saved = true) }
                return@launch
            }
            val (entry, payments) = found
            val details = entry.details
            val paid = entry.paidPaisa
            _state.value = TradeFormState(
                amount = Money.toInput(details.amountPaisa),
                date = details.date,
                time = details.time,
                description = details.description,
                categoryId = details.categoryId,
                categoryName = entry.categoryName,
                partyName = entry.partyName,
                billNumber = entry.billNumber,
                notes = details.notes,
                paymentMode = when {
                    paid == 0L -> PaymentMode.CREDIT
                    paid >= details.amountPaisa -> PaymentMode.FULL
                    else -> PaymentMode.PART
                },
                partAmount = if (paid > 0 && paid < details.amountPaisa) Money.toInput(paid) else "",
                account = payments.firstOrNull()?.account ?: PaymentAccount.CASH,
                imageName = entry.imagePath,
                paymentCount = payments.size,
                paidSoFarPaisa = paid,
            )
        }
    }

    private fun prefill(result: ScanResult) {
        val bill = result.bill
        _state.update {
            it.copy(
                amount = bill.totalPaisa?.let { total -> Money.toInput(total) }.orEmpty(),
                partyName = bill.supplierName,
                billNumber = bill.billNumber,
                description = if (bill.supplierName.isBlank()) "" else "Bill from ${bill.supplierName}",
                date = bill.date ?: it.date,
            )
        }
        result.photo?.let { attachPhoto(it) }
    }

    fun edit(change: (TradeFormState) -> TradeFormState) {
        _state.update { change(it).copy(error = null, duplicateWarning = null) }
    }

    fun attachPhoto(uri: Uri) {
        viewModelScope.launch {
            try {
                val name = images.import(uri)
                addedImages.add(name)
                edit { it.copy(imageName = name) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail("The photo could not be added")
            }
        }
    }

    fun removePhoto() = edit { it.copy(imageName = "") }

    fun dismissDuplicate() {
        _state.update { it.copy(duplicateWarning = null) }
    }

    /** [allowSimilar] is true after the user confirms a possible duplicate. */
    fun save(allowSimilar: Boolean = false) {
        val form = _state.value
        if (form.saving || form.saved || form.loading) return

        val amount = Money.parseToPaisa(form.amount) ?: return fail("Enter a valid amount")
        val paidNow = when {
            // Several payments stay as they are.
            form.paymentCount > 1 -> 0L
            form.paymentMode == PaymentMode.FULL -> amount
            form.paymentMode == PaymentMode.CREDIT -> 0L
            else -> Money.parseToPaisa(form.partAmount) ?: return fail("Enter the amount paid")
        }
        val draft = TradeDraft(
            details = EntryDetails(amount, form.date, form.time, form.description, form.categoryId, form.notes),
            partyName = form.partyName,
            billNumber = form.billNumber,
            paidNowPaisa = paidNow,
            account = form.account,
            imagePath = form.imageName,
        )
        EntryValidator.validate(type, draft)?.let { return fail(it) }

        // Set before any suspension, so a double tap cannot save twice.
        _state.update { it.copy(saving = true, duplicateWarning = null) }
        viewModelScope.launch {
            try {
                val duplicate = repository.duplicateCheck(draft, editingId)
                if (duplicate is DuplicateCheck.Block) {
                    _state.update { it.copy(saving = false, error = duplicate.message) }
                } else if (duplicate is DuplicateCheck.Warn && !allowSimilar) {
                    _state.update { it.copy(saving = false, duplicateWarning = duplicate.message) }
                } else {
                    if (editingId == null) repository.add(draft) else repository.update(editingId, draft)
                    savedImage = draft.imagePath
                    _state.update { it.copy(saving = false, saved = true) }
                }
            } catch (e: IllegalArgumentException) {
                _state.update { it.copy(saving = false, error = e.message) }
            }
        }
    }

    private fun fail(message: String) {
        _state.update { it.copy(error = message) }
    }

    override fun onCleared() {
        addedImages.filter { it != savedImage }.forEach { images.delete(it) }
    }
}
