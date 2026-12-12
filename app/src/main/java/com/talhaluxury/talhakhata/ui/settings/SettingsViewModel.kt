package com.talhaluxury.talhakhata.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talhaluxury.talhakhata.data.backup.BackupManager
import com.talhaluxury.talhakhata.data.local.entity.BusinessSettingsEntity
import com.talhaluxury.talhakhata.data.prefs.ThemeMode
import com.talhaluxury.talhakhata.data.prefs.ThemePreferences
import com.talhaluxury.talhakhata.data.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: BusinessSettingsEntity = BusinessSettingsEntity(),
    val loaded: Boolean = false,
    val saved: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null,
    /** True when the data from just before the last restore is still kept inside the app. */
    val canUndoRestore: Boolean = false,
)

class SettingsViewModel(
    private val repository: SettingsRepository,
    private val themePreferences: ThemePreferences,
    private val backupManager: BackupManager,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state = _state.asStateFlow()

    val themeMode = themePreferences.mode

    init {
        reload()
        _state.update { it.copy(canUndoRestore = backupManager.hasSafetyCopy()) }
    }

    private fun reload() {
        viewModelScope.launch {
            val stored = repository.observe().first()
            _state.update { it.copy(settings = stored, loaded = true) }
        }
    }

    fun edit(change: (BusinessSettingsEntity) -> BusinessSettingsEntity) {
        _state.update { it.copy(settings = change(it.settings), saved = false) }
    }

    fun save() {
        viewModelScope.launch {
            try {
                repository.save(_state.value.settings)
                _state.update { it.copy(saved = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(message = "The business details could not be saved.") }
            }
        }
    }

    fun setTheme(mode: ThemeMode) = themePreferences.set(mode)

    fun backup(uri: Uri) = runFileTask("Backup saved", "Backup failed") { backupManager.export(uri) }

    fun restore(uri: Uri) = runFileTask(
        "Data restored. If this was a mistake, use \"Undo last restore\" in Settings.",
        "Restore failed",
    ) {
        backupManager.restore(uri)
        reload()
    }

    /** Puts back the data that was in the app just before the last restore. */
    fun undoRestore() = runFileTask("Your earlier data was put back.", "Could not go back") {
        backupManager.restoreSafetyCopy()
        reload()
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

    private fun runFileTask(success: String, failure: String, task: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val message = try {
                task()
                success
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "$failure. ${e.message.orEmpty()}"
            }
            _state.update { it.copy(busy = false, message = message, canUndoRestore = backupManager.hasSafetyCopy()) }
        }
    }
}
