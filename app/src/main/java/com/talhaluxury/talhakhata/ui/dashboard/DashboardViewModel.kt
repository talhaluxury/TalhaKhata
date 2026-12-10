package com.talhaluxury.talhakhata.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talhaluxury.talhakhata.data.repository.DashboardRepository
import com.talhaluxury.talhakhata.data.repository.SettingsRepository
import com.talhaluxury.talhakhata.domain.model.DashboardSummary
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class DashboardUiState(
    val businessName: String = "",
    val date: LocalDate = LocalDate.now(),
    val summary: DashboardSummary = DashboardSummary(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(dashboard: DashboardRepository, settings: SettingsRepository) : ViewModel() {
    private val today = MutableStateFlow(LocalDate.now())

    val state = combine(
        settings.observe(),
        today.flatMapLatest { date -> dashboard.observe(date) },
        today,
    ) { business, summary, date -> DashboardUiState(business.businessName, date, summary) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    /** Called on resume, so an app left open past midnight shows the new day. */
    fun refreshDate() {
        today.value = LocalDate.now()
    }
}
