package com.talhaluxury.talhakhata.ui.trade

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
import com.talhaluxury.talhakhata.domain.rules.DuplicateCheck
import com.talhaluxury.talhakhata.domain.scan.BillChecks
import com.talhaluxury.talhakhata.domain.scan.ScanNotes
import com.talhaluxury.talhakhata.domain.scan.ScannedItem
import com.talhaluxury.talhakhata.domain.validation.EntryValidator
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReviewItem(val id: Int, val name: String, val amount: String)

data class ScanReviewState(
    /** False when the scan is gone (for example the app was restarted); there is nothing to review. */
    val available: Boolean = true,
    val total: String = "",
    /** The total the reader found, in paisa; null when it was not certain. */
    val detectedTotalPaisa: Long? = null,
    val totalLabel: String = "",
    val totalChecked: Boolean = false,
    val suggestions: List<Long> = emptyList(),
    val supplier: String = "",
    val billNumber: String = "",
    val date: LocalDate = LocalDate.now(),
    val dateDetected: Boolean = false,
    val subtotal: String = "",
    val tax: String = "",
    val discount: String = "",
    val items: List<ReviewItem> = emptyList(),
    val rawText: String = "",
    val categoryId: String = "",
    val paymentMode: PaymentMode = PaymentMode.CREDIT,
    val partAmount: String = "",
    val account: PaymentAccount = PaymentAccount.CASH,
    val notes: String = "",
    /** The user ticked "I checked these values against the bill". Saving needs it. */
    val confirmed: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
    val duplicateWarning: String? = null,
)

/**
 * Review of a scanned bill. The reader's values are only suggestions; nothing is saved until
 * the user has edited them, ticked the confirmation and pressed Save.
 */
class ScanReviewViewModel(
    private val repository: TradeRepository,
    categories: CategoryRepository,
    private val images: ImageStore,
    scan: ScanResult?,
) : ViewModel() {
    private val staged: File? = scan?.photo
    val photo: File? get() = staged

    val categories = categories.observeActive()
        .map { all -> all.filter { it.type == repository.type.categoryType } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _state = MutableStateFlow(initial(scan))
    val state = _state.asStateFlow()

    private var nextItemId = 0

    init {
        if (scan != null) {
            _state.update { it.copy(items = scan.bill.items.map { item -> newItem(item) }) }
            // Start with the first category so that the form is usable straight away.
            viewModelScope.launch {
                val first = this@ScanReviewViewModel.categories.first { it.isNotEmpty() }.first()
                _state.update { if (it.categoryId.isBlank()) it.copy(categoryId = first.id) else it }
            }
        }
    }

    private fun initial(scan: ScanResult?): ScanReviewState {
        if (scan == null) return ScanReviewState(available = false)
        val bill = scan.bill
        return ScanReviewState(
            // The total is only pre-filled when the reader was certain; otherwise the user types it.
            total = bill.totalPaisa?.let { Money.toInput(it) }.orEmpty(),
            detectedTotalPaisa = bill.totalPaisa,
            totalLabel = bill.totalLabel,
            totalChecked = bill.totalChecked,
            suggestions = bill.suggestions,
            supplier = bill.supplierName,
            billNumber = bill.billNumber,
            date = bill.date ?: LocalDate.now(),
            dateDetected = bill.date != null,
            subtotal = bill.subtotalPaisa?.let { Money.toInput(it) }.orEmpty(),
            tax = bill.taxPaisa?.let { Money.toInput(it) }.orEmpty(),
            discount = bill.discountPaisa?.let { Money.toInput(it) }.orEmpty(),
            rawText = bill.rows.joinToString("\n"),
        )
    }

    private fun newItem(item: ScannedItem) = ReviewItem(nextItemId++, item.name, Money.toInput(item.amountPaisa))

    fun edit(change: (ScanReviewState) -> ScanReviewState) {
        // Any change means the previous confirmation no longer covers what is on screen.
        _state.update { current ->
            val changed = change(current)
            changed.copy(error = null, duplicateWarning = null, confirmed = if (changed == current) current.confirmed else false)
        }
    }

    /** The confirmation tick itself must not clear itself. */
    fun setConfirmed(value: Boolean) {
        _state.update { it.copy(confirmed = value, error = null) }
    }

    fun addItem() = edit { it.copy(items = it.items + ReviewItem(nextItemId++, "", "")) }

    fun removeItem(id: Int) = edit { it.copy(items = it.items.filterNot { item -> item.id == id }) }

    fun editItem(id: Int, change: (ReviewItem) -> ReviewItem) =
        edit { it.copy(items = it.items.map { item -> if (item.id == id) change(item) else item }) }

    fun useSuggestion(paisa: Long) = edit { it.copy(total = Money.toInput(paisa)) }

    fun dismissDuplicate() {
        _state.update { it.copy(duplicateWarning = null) }
    }

    /** [allowSimilar] is true after the user confirms a possible duplicate. */
    fun save(allowSimilar: Boolean = false) {
        val form = _state.value
        val file = staged
        if (form.saving || form.saved || !form.available || file == null) return
        if (!form.confirmed) return fail("Tick the box to confirm that you checked the values against the bill")

        val total = Money.parseToPaisa(form.total) ?: return fail("Enter the total amount shown on the bill")
        if (!validOptional(form.subtotal)) return fail("Subtotal is not a valid amount")
        if (!validOptional(form.tax)) return fail("Tax is not a valid amount")
        if (!validOptional(form.discount)) return fail("Discount is not a valid amount")
        // Blank means "not on this bill", which is fine.
        val subtotal = Money.parseToPaisa(form.subtotal)
        val tax = Money.parseToPaisa(form.tax)
        val discount = Money.parseToPaisa(form.discount)
        val items = mutableListOf<ScannedItem>()
        for (item in form.items) {
            if (item.name.isBlank() && item.amount.isBlank()) continue
            val value = Money.parseToPaisa(item.amount)
            if (value == null || item.name.isBlank()) return fail("Check item \"${item.name.ifBlank { "(no name)" }}\": it needs a name and a valid amount")
            items += ScannedItem(item.name.trim(), value)
        }
        val paidNow = when (form.paymentMode) {
            PaymentMode.FULL -> total
            PaymentMode.CREDIT -> 0L
            PaymentMode.PART -> Money.parseToPaisa(form.partAmount) ?: return fail("Enter the amount paid")
        }

        val supplier = form.supplier.trim()
        val details = EntryDetails(
            amountPaisa = total,
            date = form.date,
            time = LocalTime.now(),
            description = (if (supplier.isEmpty()) "Scanned bill" else "Bill from $supplier").take(EntryValidator.MAX_TEXT),
            categoryId = form.categoryId,
            notes = ScanNotes.build(form.notes, subtotal, tax, discount, items, EntryValidator.MAX_NOTES),
        )
        val draft = TradeDraft(
            details = details,
            partyName = supplier,
            billNumber = form.billNumber.trim(),
            paidNowPaisa = paidNow,
            account = form.account,
        )
        EntryValidator.validate(repository.type, draft)?.let { return fail(it) }

        // Set before any suspension, so a double tap cannot save twice.
        _state.update { it.copy(saving = true, duplicateWarning = null, error = null) }
        viewModelScope.launch {
            var storedName = ""
            try {
                val fingerprint = images.fingerprint(file)
                val checked = draft.copy(scanFingerprint = fingerprint)
                val duplicate = repository.duplicateCheck(checked)
                if (duplicate is DuplicateCheck.Block) {
                    _state.update { it.copy(saving = false, error = duplicate.message) }
                } else if (duplicate is DuplicateCheck.Warn && !allowSimilar) {
                    _state.update { it.copy(saving = false, duplicateWarning = duplicate.message) }
                } else {
                    storedName = images.adopt(file)
                    // add() checks again inside its database transaction, so a repeat scan cannot slip through.
                    repository.add(checked.copy(imagePath = storedName))
                    _state.update { it.copy(saving = false, saved = true) }
                }
            } catch (e: CancellationException) {
                images.delete(storedName)
                throw e
            } catch (e: IllegalArgumentException) {
                images.delete(storedName)
                _state.update { it.copy(saving = false, error = e.message) }
            } catch (e: Exception) {
                images.delete(storedName)
                _state.update { it.copy(saving = false, error = "The bill could not be saved. Nothing was added.") }
            }
        }
    }

    private fun validOptional(text: String): Boolean = text.isBlank() || Money.parseToPaisa(text) != null

    private fun fail(message: String) {
        _state.update { it.copy(error = message) }
    }

    override fun onCleared() {
        // The staged photo is only a working copy; the saved bill has its own copy.
        staged?.delete()
    }

    companion object {
        /** Warnings shown beside the form; they never block saving. */
        fun warnings(state: ScanReviewState): List<String> = buildList {
            val total = Money.parseToPaisa(state.total)
            val subtotal = Money.parseToPaisa(state.subtotal)
            val tax = Money.parseToPaisa(state.tax)
            val discount = Money.parseToPaisa(state.discount)
            BillChecks.totalsWarning(total, subtotal, tax, discount)?.let { add(it) }
            val items = state.items.mapNotNull { item ->
                Money.parseToPaisa(item.amount)?.let { ScannedItem(item.name, it) }
            }
            BillChecks.itemsWarning(items, subtotal)?.let { add(it) }
            if (state.supplier.isBlank()) add("The shop name was not found. Type it in.")
            if (!state.dateDetected) add("The date was not found on the bill. Check the date.")
        }
    }
}
