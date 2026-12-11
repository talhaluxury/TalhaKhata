package com.talhaluxury.talhakhata.ui.reports

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.core.DateTimeFormats
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.domain.report.CategoryTotal
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.domain.report.DateRange
import com.talhaluxury.talhakhata.domain.report.DayTotals
import com.talhaluxury.talhakhata.domain.report.ReportBuilder
import com.talhaluxury.talhakhata.domain.report.ReportPeriod
import com.talhaluxury.talhakhata.ui.components.AmountCard
import com.talhaluxury.talhakhata.ui.components.BarChart
import com.talhaluxury.talhakhata.ui.components.BarGroup
import com.talhaluxury.talhakhata.ui.components.CenteredContent
import com.talhaluxury.talhakhata.ui.components.ChoiceChips
import com.talhaluxury.talhakhata.ui.components.DateButton
import com.talhaluxury.talhakhata.ui.components.DonutChart
import com.talhaluxury.talhakhata.ui.components.EntryCard
import com.talhaluxury.talhakhata.ui.components.icon
import com.talhaluxury.talhakhata.ui.components.tint
import com.talhaluxury.talhakhata.ui.components.EmptyState
import com.talhaluxury.talhakhata.ui.components.Legend
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.components.SectionTitle
import com.talhaluxury.talhakhata.ui.components.Slice
import com.talhaluxury.talhakhata.ui.components.SoftCard
import com.talhaluxury.talhakhata.ui.theme.LocalAccents
import com.talhaluxury.talhakhata.ui.theme.Spacing
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthTitle = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
private val weekday = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
private val shortMonth = DateTimeFormatter.ofPattern("MMM yy", Locale.ENGLISH)

private val categoryColors = listOf(
    Color(0xFFD97706), Color(0xFF2563EB), Color(0xFF059669), Color(0xFF9333EA), Color(0xFFDB2777), Color(0xFF64748B),
)

private fun title(period: ReportPeriod, range: DateRange): String = when (period) {
    ReportPeriod.DAILY -> DateTimeFormats.date(range.start)
    ReportPeriod.WEEKLY -> "${DateTimeFormats.date(range.start)} – ${DateTimeFormats.date(range.end)}"
    ReportPeriod.MONTHLY -> range.start.format(monthTitle)
    ReportPeriod.CUSTOM -> "${DateTimeFormats.date(range.start)} – ${DateTimeFormats.date(range.end)}"
}

/** At most six slices; smaller categories are combined. */
private fun slicesOf(categories: List<CategoryTotal>): List<Slice> {
    val shown = if (categories.size <= categoryColors.size) {
        categories
    } else {
        val head = categories.take(categoryColors.size - 1)
        head + CategoryTotal("Others", categories.drop(head.size).sumOf { it.amountPaisa })
    }
    return shown.mapIndexed { index, item -> Slice(item.name, item.amountPaisa, categoryColors[index]) }
}

/** Daily bars; long custom ranges are grouped by month so they stay readable. */
private fun barsOf(period: ReportPeriod, days: List<DayTotals>): List<BarGroup> =
    if (days.size > 62) {
        days.groupBy { it.date.withDayOfMonth(1) }.map { (month, list) ->
            BarGroup(
                month.format(shortMonth),
                listOf(list.sumOf { it.sales }, list.sumOf { it.purchases }, list.sumOf { it.expenses }),
            )
        }
    } else {
        days.map { day ->
            BarGroup(
                if (period == ReportPeriod.WEEKLY) day.date.format(weekday) else day.date.dayOfMonth.toString(),
                listOf(day.sales, day.purchases, day.expenses),
            )
        }
    }

@Composable
fun ReportsScreen(viewModel: ReportsViewModel, onDetails: (TradeType, String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val selection = state.selection
    val period = selection.period
    val kind = selection.kind
    val report = state.report
    val accents = LocalAccents.current
    val totals = listOf(
        Slice("Sales", report.salesPaisa, accents.sales),
        Slice("Market purchases", report.purchasesPaisa, accents.purchases),
        Slice("Expenses", report.expensesPaisa, accents.expenses),
    )
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) viewModel.export(uri)
    }
    val exportAll = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) viewModel.exportAll(uri)
    }

    ScreenScaffold(title = "Reports") { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { ChoiceChips(ReportPeriod.entries, period, { it.title }, viewModel::setPeriod) }
                item { ChoiceChips(ReportKind.entries, kind, { it.title }, viewModel::setKind) }

                item {
                    if (period == ReportPeriod.CUSTOM) {
                        Column {
                            DateButton("From", selection.custom.start, {
                                viewModel.setCustom(selection.custom.copy(start = it))
                            }, Modifier.fillMaxWidth())
                            DateButton("To", selection.custom.end, {
                                viewModel.setCustom(selection.custom.copy(end = it))
                            }, Modifier.fillMaxWidth())
                        }
                    } else {
                        SoftCard(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { viewModel.move(-1) }) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous")
                                }
                                Text(
                                    title(period, selection.range),
                                    Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                IconButton(onClick = { viewModel.move(1) }) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next")
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedButton(onClick = { export.launch(viewModel.fileName()) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Export ${kind.title.lowercase()} as CSV")
                    }
                }
                item {
                    OutlinedButton(onClick = { exportAll.launch(viewModel.allFileName()) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Export all transactions as CSV")
                    }
                }

                val type = kind.type
                if (type == null) {
                    item {
                        SoftCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                                Legend(totals, Modifier.fillMaxWidth())
                                BarChart(
                                    groups = if (period == ReportPeriod.DAILY) {
                                        listOf(BarGroup("Sales · Purchases · Expenses", totals.map { it.value }))
                                    } else {
                                        barsOf(period, report.days)
                                    },
                                    colors = totals.map { it.color },
                                    description = "Sales, purchases and expenses",
                                )
                            }
                        }
                    }
                    item { SectionTitle("Cash movement") }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AmountCard("Cash received", Money.format(report.moneyInPaisa), Modifier.weight(1f))
                            AmountCard("Cash paid", Money.format(report.moneyOutPaisa), Modifier.weight(1f))
                        }
                    }
                    item {
                        AmountCard(
                            "Net cash movement (not profit)",
                            Money.format(report.netCashFlowPaisa),
                            Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    item {
                        AmountCard(
                            "Total ${kind.title.lowercase()} · ${state.entries.size} entries",
                            Money.format(ReportBuilder.total(state.entries)),
                            Modifier.fillMaxWidth(),
                        )
                    }
                    if (type == TradeType.EXPENSE && report.expenseCategories.isNotEmpty()) {
                        item {
                            val slices = slicesOf(report.expenseCategories)
                            SoftCard(Modifier.fillMaxWidth()) {
                                Column(
                                    Modifier.padding(Spacing.md),
                                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    DonutChart(slices, "Expenses", Money.format(report.expensesPaisa))
                                    Legend(slices, Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                    if (state.entries.isEmpty()) item { EmptyState("Nothing in this period.") }
                    items(state.entries, key = { it.id }) { entry ->
                        EntryCard(
                            entry.details.description,
                            Money.format(entry.details.amountPaisa),
                            listOf(entry.partyName, entry.categoryName, DateTimeFormats.date(entry.details.date))
                                .filter { it.isNotBlank() }.joinToString(" · "),
                            "",
                            type.icon,
                            type.tint(),
                            { onDetails(type, entry.id) },
                        ) {}
                    }
                }
            }
        }
    }

    message?.let { text ->
        AlertDialog(
            onDismissRequest = viewModel::clearMessage,
            text = { Text(text) },
            confirmButton = { TextButton(onClick = viewModel::clearMessage) { Text("OK") } },
        )
    }
}
