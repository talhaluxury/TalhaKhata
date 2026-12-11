package com.talhaluxury.talhakhata.ui.trade

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.data.repository.TradeRepository
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import com.talhaluxury.talhakhata.domain.report.CategoryTotal
import com.talhaluxury.talhakhata.domain.report.DateFilter
import com.talhaluxury.talhakhata.domain.report.DateRange
import com.talhaluxury.talhakhata.domain.report.ReportBuilder
import com.talhaluxury.talhakhata.domain.report.Search
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TradeFilter(
    val date: DateFilter = DateFilter.ALL,
    val custom: DateRange = DateRange(LocalDate.now().withDayOfMonth(1), LocalDate.now()),
    /** null means every category. */
    val category: String? = null,
    val query: String = "",
)

data class TradeListState(
    val loading: Boolean = true,
    val filter: TradeFilter = TradeFilter(),
    val entries: List<TradeEntry> = emptyList(),
    /** Totals per category for the chosen dates (ignores the category filter). */
    val categories: List<CategoryTotal> = emptyList(),
    val totalPaisa: Long = 0,
    val outstandingPaisa: Long = 0,
    val hasAnyEntry: Boolean = false,
)

class TradeListViewModel(private val repository: TradeRepository) : ViewModel() {
    val type = repository.type

    private val filter = MutableStateFlow(TradeFilter())

    val state = combine(repository.observeAll(), filter) { all, filter ->
        val range = filter.date.range(LocalDate.now(), filter.custom)
        val inDates = if (range == null) all else all.filter { it.details.date in range }
        val categories = ReportBuilder.categoryTotals(inDates)
        // Drop a category filter that no longer matches anything.
        val category = filter.category?.takeIf { name -> categories.any { it.name == name } }
        val shown = inDates.filter {
            (category == null || it.categoryName == category) && Search.matches(it, filter.query)
        }
        TradeListState(
            loading = false,
            filter = filter.copy(category = category),
            entries = shown,
            categories = categories,
            totalPaisa = ReportBuilder.total(shown),
            outstandingPaisa = shown.sumOf { it.outstandingPaisa },
            hasAnyEntry = all.isNotEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TradeListState())

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    fun setDateFilter(value: DateFilter) = filter.update { it.copy(date = value) }

    fun setCustomRange(value: DateRange) = filter.update { it.copy(custom = value) }

    fun setCategory(name: String?) = filter.update { it.copy(category = name) }

    fun setQuery(value: String) = filter.update { it.copy(query = value) }

    fun delete(id: String) {
        viewModelScope.launch {
            try {
                repository.delete(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = "The ${type.singular} could not be deleted. Nothing was changed."
            }
        }
    }

    fun pay(id: String, amountText: String, account: PaymentAccount) {
        val amount = Money.parseToPaisa(amountText)
        if (amount == null) {
            _error.value = "Enter a valid amount"
            return
        }
        viewModelScope.launch {
            try {
                repository.recordPayment(id, amount, account, LocalDate.now(), LocalTime.now())
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _error.value = e.message
            } catch (e: Exception) {
                _error.value = "The payment could not be saved. Nothing was changed."
            }
        }
    }

    fun clearError() {
        _error.value = null
    }
}
