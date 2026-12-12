package com.talhaluxury.talhakhata.khata.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talhaluxury.talhakhata.data.images.ImageStore
import com.talhaluxury.talhakhata.khata.data.AdjustmentInput
import com.talhaluxury.talhakhata.khata.data.KhataRepository
import com.talhaluxury.talhakhata.khata.data.KhataSnapshot
import com.talhaluxury.talhakhata.khata.data.PartyInput
import com.talhaluxury.talhakhata.khata.data.PaymentInput
import com.talhaluxury.talhakhata.khata.data.PurchaseInput
import com.talhaluxury.talhakhata.khata.data.SaleInput
import com.talhaluxury.talhakhata.khata.export.ExportFormat
import com.talhaluxury.talhakhata.khata.export.ExportService
import com.talhaluxury.talhakhata.khata.export.ReportTable
import com.talhaluxury.talhakhata.khata.export.SavedFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One ViewModel for all Khata screens: they share the same data and the same save / export logic. */
class KhataViewModel(
    private val repository: KhataRepository,
    private val exports: ExportService,
    val images: ImageStore,
) : ViewModel() {
    val snapshot: StateFlow<KhataSnapshot?> = repository.observeSnapshot()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _saved = MutableStateFlow<SavedFile?>(null)
    val savedFile: StateFlow<SavedFile?> = _saved.asStateFlow()

    private val _exportNote = MutableStateFlow<String?>(null)
    val exportNote: StateFlow<String?> = _exportNote.asStateFlow()

    fun clearError() {
        _error.value = null
    }

    fun clearExport() {
        _saved.value = null
        _exportNote.value = null
    }

    fun fail(message: String) {
        _error.value = message
    }

    /** Runs a save or delete. [onDone] is called only if it worked; otherwise the message is shown. */
    private fun run(onDone: () -> Unit, block: suspend () -> Unit) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            try {
                block()
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _error.value = e.message ?: "Please check the details"
            } catch (e: Exception) {
                _error.value = "This could not be saved: " + (e.message ?: "unknown problem") + ". Nothing was lost."
            } finally {
                _busy.value = false
            }
        }
    }

    fun saveSupplier(id: String?, input: PartyInput, onDone: () -> Unit) = run(onDone) { repository.saveSupplier(id, input) }
    fun deleteSupplier(id: String, onDone: () -> Unit) = run(onDone) { repository.deleteSupplier(id) }
    fun saveCustomer(id: String?, input: PartyInput, onDone: () -> Unit) = run(onDone) { repository.saveCustomer(id, input) }
    fun deleteCustomer(id: String, onDone: () -> Unit) = run(onDone) { repository.deleteCustomer(id) }

    fun savePurchase(id: String?, input: PurchaseInput, billNumbers: List<Pair<String, String>>, onDone: () -> Unit) =
        run(onDone) { repository.savePurchase(id, input, billNumbers) }

    fun deletePurchase(id: String, onDone: () -> Unit) = run(onDone) { repository.deletePurchase(id) }
    fun saveSupplierPayment(id: String?, input: PaymentInput, onDone: () -> Unit) = run(onDone) { repository.saveSupplierPayment(id, input) }
    fun deleteSupplierPayment(id: String, onDone: () -> Unit) = run(onDone) { repository.deleteSupplierPayment(id) }
    fun saveSale(id: String?, input: SaleInput, onDone: () -> Unit) = run(onDone) { repository.saveSale(id, input) }
    fun deleteSale(id: String, onDone: () -> Unit) = run(onDone) { repository.deleteSale(id) }
    fun saveCustomerPayment(id: String?, input: PaymentInput, onDone: () -> Unit) = run(onDone) { repository.saveCustomerPayment(id, input) }
    fun deleteCustomerPayment(id: String, onDone: () -> Unit) = run(onDone) { repository.deleteCustomerPayment(id) }
    fun addAdjustment(input: AdjustmentInput, onDone: () -> Unit) = run(onDone) { repository.addAdjustment(input) }
    fun deleteAdjustment(id: String, onDone: () -> Unit) = run(onDone) { repository.deleteAdjustment(id) }

    /** Copies a picked or captured photo into the app and returns its file name. */
    fun importPhoto(uri: Uri, onName: (String) -> Unit) {
        viewModelScope.launch {
            try {
                onName(images.import(uri))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = e.message ?: "This photo could not be read"
            }
        }
    }

    /** Builds the file, writes it where the user chose, and only then reports success. */
    fun export(uri: Uri, format: ExportFormat, tables: List<ReportTable>, fileName: String) {
        viewModelScope.launch {
            _saved.value = null
            _exportNote.value = null
            try {
                val business = snapshot.value?.businessName.orEmpty()
                val bytes = withContext(Dispatchers.Default) { exports.build(format, business, tables) }
                val saved = exports.save(uri, bytes, format, fileName)
                _saved.value = saved
                _exportNote.value = "Saved: $fileName"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _exportNote.value = "The file could not be created: " + (e.message ?: "unknown problem")
            }
        }
    }

    fun open(file: SavedFile): String? = exports.open(file)
    fun share(file: SavedFile): String? = exports.share(file)
    fun print(file: SavedFile, activity: android.content.Context): String? = exports.print(file, activity)

    fun setExportNote(message: String?) {
        _exportNote.value = message
    }
}
