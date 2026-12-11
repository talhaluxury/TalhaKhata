package com.talhaluxury.talhakhata.ui.trade

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talhaluxury.talhakhata.data.scan.BillScanner
import com.talhaluxury.talhakhata.data.scan.ScanHandoff
import com.talhaluxury.talhakhata.data.scan.ScanResult
import com.talhaluxury.talhakhata.domain.scan.ScannedBill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ScanState {
    data object Idle : ScanState
    data object Reading : ScanState
    data class Done(val bill: ScannedBill) : ScanState
    data class Failed(val message: String) : ScanState
}

class BillScanViewModel(
    private val scanner: BillScanner,
    private val handoff: ScanHandoff,
) : ViewModel() {
    private val _state = MutableStateFlow<ScanState>(ScanState.Idle)
    val state = _state.asStateFlow()

    private var photo: Uri? = null

    fun scan(uri: Uri) {
        photo = uri
        _state.value = ScanState.Reading
        viewModelScope.launch {
            _state.value = try {
                ScanState.Done(scanner.scan(uri))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ScanState.Failed("Could not read this photo. Try again in better light.")
            }
        }
    }

    fun fail(message: String) {
        _state.value = ScanState.Failed(message)
    }

    /** Sends the result to the bill form; nothing is saved until the user presses Save there. */
    fun accept(bill: ScannedBill) {
        handoff.put(ScanResult(bill, photo))
        reset()
    }

    fun reset() {
        _state.value = ScanState.Idle
    }
}
