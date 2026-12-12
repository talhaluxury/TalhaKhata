package com.talhaluxury.talhakhata.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talhaluxury.talhakhata.data.repository.CashRepository
import com.talhaluxury.talhakhata.data.repository.DashboardRepository
import com.talhaluxury.talhakhata.data.repository.SettingsRepository
import com.talhaluxury.talhakhata.data.repository.TradeRepository
import com.talhaluxury.talhakhata.domain.model.DashboardSummary
import com.talhaluxury.talhakhata.domain.report.Activity
import com.talhaluxury.talhakhata.domain.report.Report
import com.talhaluxury.talhakhata.domain.report.ReportBuilder
import com.talhaluxury.talhakhata.domain.report.ReportPeriod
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
    val salesChangePercent: Int? = null,
    val month: Report = Report(),
    val recent: List<Activity> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    dashboard: DashboardRepository,
    settings: SettingsRepository,
    sales: TradeRepository,
    bills: TradeRepository,
    expenses: TradeRepository,
    cash: CashRepository,
) : ViewModel() {
    private val today = MutableStateFlow(LocalDate.now())

    private val history = combine(
        sales.observeAll(),
        bills.observeAll(),
        expenses.observeAll(),
        cash.observeAll(),
        today,
    ) { s, b, e, c, date ->
        val month = ReportBuilder.build(ReportPeriod.MONTHLY.rangeFor(date), s, b, e, c)
        val todaySales = ReportBuilder.total(s.filter { it.details.date == date })
        val yesterdaySales = ReportBuilder.total(s.filter { it.details.date == date.minusDays(1) })
        Triple(month, ReportBuilder.percentChange(todaySales, yesterdaySales), ReportBuilder.recent(s, b, e, 6))
    }

    val state = combine(
        settings.observe(),
        today.flatMapLatest { date -> dashboard.observe(date) },
        history,
        today,
    ) { business, summary, (month, change, recent), date ->
        DashboardUiState(business.businessName, date, summary, change, month, recent)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    /** Called on resume, so an app left open past midnight shows the new day. */
    fun refreshDate() {
        today.value = LocalDate.now()
    }
}
