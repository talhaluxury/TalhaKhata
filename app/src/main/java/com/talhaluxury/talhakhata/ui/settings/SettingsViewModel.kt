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
            repository.save(_state.value.settings)
            _state.update { it.copy(saved = true) }
        }
    }

    fun setTheme(mode: ThemeMode) = themePreferences.set(mode)

    fun backup(uri: Uri) = runFileTask("Backup saved", "Backup failed") { backupManager.export(uri) }

    fun restore(uri: Uri) = runFileTask("Data restored", "Restore failed. Your data was not changed") {
        backupManager.restore(uri)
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
            _state.update { it.copy(busy = false, message = message) }
        }
    }
}
