package com.talhaluxury.talhakhata.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talhaluxury.talhakhata.data.repository.CashRepository
import com.talhaluxury.talhakhata.data.repository.TradeRepository
import com.talhaluxury.talhakhata.domain.report.DateFilter
import com.talhaluxury.talhakhata.domain.report.DateRange
import com.talhaluxury.talhakhata.domain.report.HistoryBuilder
import com.talhaluxury.talhakhata.domain.report.HistoryItem
import com.talhaluxury.talhakhata.domain.report.HistoryKind
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class HistoryFilter(
    val query: String = "",
    val kind: HistoryKind = HistoryKind.ALL,
    val date: DateFilter = DateFilter.ALL,
    val custom: DateRange = DateRange(LocalDate.now().withDayOfMonth(1), LocalDate.now()),
)

data class HistoryState(
    val loading: Boolean = true,
    val filter: HistoryFilter = HistoryFilter(),
    val items: List<HistoryItem> = emptyList(),
)

class HistoryViewModel(
    sales: TradeRepository,
    bills: TradeRepository,
    expenses: TradeRepository,
    cash: CashRepository,
) : ViewModel() {
    private val filter = MutableStateFlow(HistoryFilter())

    val state = combine(
        sales.observeAll(),
        bills.observeAll(),
        expenses.observeAll(),
        cash.observeAll(),
        filter,
    ) { s, b, e, c, f ->
        val range = f.date.range(LocalDate.now(), f.custom)
        HistoryState(false, f, HistoryBuilder.build(s, b, e, c, f.kind, range, f.query))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryState())

    fun edit(change: (HistoryFilter) -> HistoryFilter) = filter.update(change)
}
