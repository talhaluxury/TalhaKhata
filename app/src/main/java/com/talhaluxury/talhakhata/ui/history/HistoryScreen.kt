package com.talhaluxury.talhakhata.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.core.DateTimeFormats
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.domain.model.CashDirection
import com.talhaluxury.talhakhata.domain.model.CashEntry
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.domain.report.DateFilter
import com.talhaluxury.talhakhata.domain.report.HistoryItem
import com.talhaluxury.talhakhata.domain.scan.ScanNotes
import com.talhaluxury.talhakhata.domain.report.HistoryKind
import com.talhaluxury.talhakhata.ui.cash.CashFormDialog
import com.talhaluxury.talhakhata.ui.cash.CashViewModel
import com.talhaluxury.talhakhata.ui.components.CenteredContent
import com.talhaluxury.talhakhata.ui.components.ChoiceChips
import com.talhaluxury.talhakhata.ui.components.ConfirmDialog
import com.talhaluxury.talhakhata.ui.components.DateButton
import com.talhaluxury.talhakhata.ui.components.EmptyState
import com.talhaluxury.talhakhata.ui.components.EntryCard
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.components.TextEntryField
import com.talhaluxury.talhakhata.ui.components.icon
import com.talhaluxury.talhakhata.ui.components.tint
import com.talhaluxury.talhakhata.ui.theme.Spacing

@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    cashViewModel: CashViewModel,
    onDetails: (TradeType, String) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val cashForm by cashViewModel.form.collectAsStateWithLifecycle()
    var cashToDelete by remember { mutableStateOf<CashEntry?>(null) }
    val filter = state.filter

    ScreenScaffold(title = "All transactions", onBack = onBack) { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                item {
                    TextEntryField("Search", filter.query, { q -> viewModel.edit { it.copy(query = q) } })
                }
                item {
                    ChoiceChips(HistoryKind.entries, filter.kind, { it.title }) { kind ->
                        viewModel.edit { it.copy(kind = kind) }
                    }
                }
                item {
                    ChoiceChips(DateFilter.entries, filter.date, { it.title }) { date ->
                        viewModel.edit { it.copy(date = date) }
                    }
                }
                if (filter.date == DateFilter.CUSTOM) {
                    item {
                        Column {
                            DateButton("From", filter.custom.start, { d ->
                                viewModel.edit { it.copy(custom = it.custom.copy(start = d)) }
                            }, Modifier.fillMaxWidth())
                            DateButton("To", filter.custom.end, { d ->
                                viewModel.edit { it.copy(custom = it.custom.copy(end = d)) }
                            }, Modifier.fillMaxWidth())
                        }
                    }
                }
                if (!state.loading && state.items.isEmpty()) {
                    item { EmptyState("No transactions found.") }
                }
                items(state.items, key = { it.id }) { item ->
                    when (item) {
                        is HistoryItem.Trade -> {
                            val type = item.activity.type
                            val entry = item.activity.entry
                            val subtitle = listOf(
                                type.singular.replaceFirstChar { it.uppercase() },
                                entry.partyName,
                                if (ScanNotes.isScanned(entry.details.notes)) "Scanned bill" else "",
                                DateTimeFormats.date(item.date),
                                DateTimeFormats.time(item.time),
                            ).filter { it.isNotBlank() }.joinToString(" · ")
                            EntryCard(
                                entry.details.description, Money.format(entry.details.amountPaisa), subtitle, "",
                                type.icon, type.tint(), { onDetails(type, entry.id) },
                            ) {}
                        }
                        is HistoryItem.Cash -> {
                            val entry = item.entry
                            val sign = if (entry.kind.direction == CashDirection.IN) "+" else "−"
                            EntryCard(
                                entry.details.description,
                                sign + Money.format(entry.details.amountPaisa),
                                "${entry.kind.title} · ${DateTimeFormats.date(item.date)} · ${entry.account.title}",
                                entry.details.notes,
                                Icons.Rounded.Payments,
                                MaterialTheme.colorScheme.primary,
                                { cashViewModel.openEdit(entry) },
                            ) {
                                TextButton(onClick = { cashToDelete = entry }) { Text("Delete") }
                            }
                        }
                    }
                }
            }
        }
    }

    cashForm?.let { CashFormDialog(it, cashViewModel) }

    cashToDelete?.let { entry ->
        ConfirmDialog(
            title = "Delete this movement?",
            message = "${entry.details.description}, ${Money.format(entry.details.amountPaisa)}",
            confirmLabel = "Delete",
            onConfirm = {
                cashViewModel.delete(entry.id)
                cashToDelete = null
            },
            onDismiss = { cashToDelete = null },
        )
    }
}
