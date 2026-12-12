package com.talhaluxury.talhakhata.ui.reports

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talhaluxury.talhakhata.data.export.TextFileWriter
import com.talhaluxury.talhakhata.data.repository.CashRepository
import com.talhaluxury.talhakhata.data.repository.TradeRepository
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.domain.report.CsvExporter
import com.talhaluxury.talhakhata.domain.report.DateFilter
import com.talhaluxury.talhakhata.domain.report.DateRange
import com.talhaluxury.talhakhata.domain.report.Report
import com.talhaluxury.talhakhata.domain.report.ReportBuilder
import com.talhaluxury.talhakhata.domain.report.ReportPeriod
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ReportKind(val title: String, val type: TradeType?) {
    OVERVIEW("Overview", null),
    SALES("Sales", TradeType.SALE),
    PURCHASES("Purchases", TradeType.MARKET_BILL),
    EXPENSES("Expenses", TradeType.EXPENSE),
}

data class ReportSelection(
    val period: ReportPeriod = ReportPeriod.MONTHLY,
    val anchor: LocalDate = LocalDate.now(),
    val custom: DateRange = DateRange(LocalDate.now().withDayOfMonth(1), LocalDate.now()),
    val kind: ReportKind = ReportKind.OVERVIEW,
) {
    val range: DateRange
        get() = if (period == ReportPeriod.CUSTOM) {
            // Accepts the two dates in either order.
            DateFilter.CUSTOM.range(anchor, custom) ?: custom
        } else {
            period.rangeFor(anchor)
        }
}

data class ReportsState(
    val loaded: Boolean = false,
    val selection: ReportSelection = ReportSelection(),
    val report: Report = Report(),
    /** Rows of the chosen sales, purchases or expense report; empty for the overview. */
    val entries: List<TradeEntry> = emptyList(),
)

class ReportsViewModel(
    private val sales: TradeRepository,
    private val bills: TradeRepository,
    private val expenses: TradeRepository,
    private val cash: CashRepository,
    private val writer: TextFileWriter,
) : ViewModel() {
    private val selection = MutableStateFlow(ReportSelection())

    val state = combine(
        sales.observeAll(),
        bills.observeAll(),
        expenses.observeAll(),
        cash.observeAll(),
        selection,
    ) { s, b, e, c, selected ->
        val range = selected.range
        val rows = when (selected.kind) {
            ReportKind.OVERVIEW -> emptyList()
            ReportKind.SALES -> s
            ReportKind.PURCHASES -> b
            ReportKind.EXPENSES -> e
        }.filter { it.details.date in range }
        ReportsState(true, selected, ReportBuilder.build(range, s, b, e, c), rows)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsState())

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    fun setPeriod(period: ReportPeriod) = selection.update { it.copy(period = period) }

    fun setKind(kind: ReportKind) = selection.update { it.copy(kind = kind) }

    fun setCustom(range: DateRange) = selection.update { it.copy(custom = range) }

    fun move(steps: Long) = selection.update { it.copy(anchor = it.period.shift(it.anchor, steps)) }

    fun fileName(): String {
        val current = state.value.selection
        val range = current.range
        return "talha-khata-${current.kind.title.lowercase()}-${range.start}-to-${range.end}.csv"
    }

    fun export(uri: Uri) {
        viewModelScope.launch {
            _message.value = try {
                // Build from freshly loaded data, even if the screen stopped observing while picking a file.
                val current = state.first { it.loaded }
                val type = current.selection.kind.type
                val csv = if (type == null) {
                    CsvExporter.summary(current.selection.range, current.report)
                } else {
                    CsvExporter.trades(type, current.entries)
                }
                writer.write(uri, csv)
                "CSV saved"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Export failed. ${e.message.orEmpty()}"
            }
        }
    }

    fun allFileName(): String = "talha-khata-all-transactions-${LocalDate.now()}.csv"

    /** Every record in one CSV file, whatever the report on screen is showing. */
    fun exportAll(uri: Uri) {
        viewModelScope.launch {
            _message.value = try {
                val csv = CsvExporter.allTransactions(
                    sales.observeAll().first(),
                    bills.observeAll().first(),
                    expenses.observeAll().first(),
                    cash.observeAll().first(),
                )
                writer.write(uri, csv)
                "CSV saved"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Export failed. ${e.message.orEmpty()}"
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
