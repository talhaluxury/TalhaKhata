package com.talhaluxury.talhakhata.ui.trade

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talhaluxury.talhakhata.data.images.ImageStore
import com.talhaluxury.talhakhata.data.scan.BillScanner
import com.talhaluxury.talhakhata.data.scan.NoTextFoundException
import com.talhaluxury.talhakhata.data.scan.ScanHandoff
import com.talhaluxury.talhakhata.data.scan.ScanResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface CameraScanState {
    data object Idle : CameraScanState
    data object Reading : CameraScanState
    /** The result is waiting in the handoff; the screen moves on to the review. */
    data object ReadyToReview : CameraScanState
    data class Failed(val message: String) : CameraScanState
}

/** Reads a captured or picked photo. It saves nothing: the review screen does that. */
class BillCameraViewModel(
    private val scanner: BillScanner,
    private val images: ImageStore,
    private val handoff: ScanHandoff,
) : ViewModel() {
    private val _state = MutableStateFlow<CameraScanState>(CameraScanState.Idle)
    val state = _state.asStateFlow()

    fun scan(uri: Uri) {
        // A second tap or a second picture while one is being read is ignored.
        if (_state.value == CameraScanState.Reading) return
        _state.value = CameraScanState.Reading
        viewModelScope.launch {
            try {
                val staged = images.stage(uri)
                // The raw capture is no longer needed once the upright copy exists.
                if (uri.scheme == "file") uri.path?.let { java.io.File(it).delete() }
                try {
                    handoff.put(ScanResult(scanner.scan(staged.toUri()), staged))
                    _state.value = CameraScanState.ReadyToReview
                } catch (e: Exception) {
                    staged.delete()
                    throw e
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: NoTextFoundException) {
                _state.value = CameraScanState.Failed(
                    "No text was found. Hold the phone steady, fill the frame with the bill and use good light.",
                )
            } catch (e: Exception) {
                _state.value = CameraScanState.Failed("Could not read this photo. Try again in better light.")
            }
        }
    }

    fun fail(message: String) {
        _state.value = CameraScanState.Failed(message)
    }

    fun reset() {
        _state.value = CameraScanState.Idle
    }
}

private fun java.io.File.toUri(): Uri = Uri.fromFile(this)
