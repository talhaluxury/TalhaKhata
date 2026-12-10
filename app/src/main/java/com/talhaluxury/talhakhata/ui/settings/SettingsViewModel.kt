package com.talhaluxury.talhakhata.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talhaluxury.talhakhata.data.local.entity.BusinessSettingsEntity
import com.talhaluxury.talhakhata.data.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: BusinessSettingsEntity = BusinessSettingsEntity(),
    val loaded: Boolean = false,
    val saved: Boolean = false,
)

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val stored = repository.observe().first()
            _state.value = SettingsUiState(settings = stored, loaded = true)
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
}
