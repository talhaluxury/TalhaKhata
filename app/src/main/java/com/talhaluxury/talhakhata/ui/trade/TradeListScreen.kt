package com.talhaluxury.talhakhata.ui.trade

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.core.DateTimeFormats
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.domain.report.DateFilter
import com.talhaluxury.talhakhata.domain.scan.ScanNotes
import com.talhaluxury.talhakhata.ui.components.AmountCard
import com.talhaluxury.talhakhata.ui.components.AmountField
import com.talhaluxury.talhakhata.ui.components.CenteredContent
import com.talhaluxury.talhakhata.ui.components.DateButton
import com.talhaluxury.talhakhata.ui.components.SectionTitle
import com.talhaluxury.talhakhata.ui.components.TextEntryField
import com.talhaluxury.talhakhata.ui.components.icon
import com.talhaluxury.talhakhata.ui.components.tint
import com.talhaluxury.talhakhata.ui.components.ChoiceChips
import com.talhaluxury.talhakhata.ui.components.ConfirmDialog
import com.talhaluxury.talhakhata.ui.components.EmptyState
import com.talhaluxury.talhakhata.ui.components.EntryCard
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.theme.Spacing

@Composable
fun TradeListScreen(
    viewModel: TradeListViewModel,
    onAdd: () -> Unit,
    onDetails: (String) -> Unit,
    onEdit: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<TradeEntry?>(null) }
    var toPay by remember { mutableStateOf<TradeEntry?>(null) }
    val type = viewModel.type
    val filter = state.filter

    ScreenScaffold(title = type.title, onBack = onBack, onAdd = onAdd, addLabel = "Add ${type.singular}") { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.sm, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (header != null) item { header() }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AmountCard("Total shown", Money.format(state.totalPaisa), Modifier.weight(1f))
                        AmountCard(type.outstandingLabel, Money.format(state.outstandingPaisa), Modifier.weight(1f))
                    }
                }
                item {
                    TextEntryField("Search name, description, amount", filter.query, viewModel::setQuery)
                }
                item {
                    ChoiceChips(DateFilter.entries, filter.date, { it.title }, viewModel::setDateFilter)
                }
                if (filter.date == DateFilter.CUSTOM) {
                    item {
                        Column {
                            DateButton("From", filter.custom.start, { viewModel.setCustomRange(filter.custom.copy(start = it)) }, Modifier.fillMaxWidth())
                            DateButton("To", filter.custom.end, { viewModel.setCustomRange(filter.custom.copy(end = it)) }, Modifier.fillMaxWidth())
                        }
                    }
                }
                if (type == TradeType.EXPENSE && state.categories.isNotEmpty()) {
                    item { SectionTitle("Categories") }
                    item {
                        ChoiceChips(
                            options = listOf<String?>(null) + state.categories.map { it.name },
                            selected = filter.category,
                            label = { name ->
                                val total = state.categories.firstOrNull { it.name == name }
                                if (total == null) "All" else "${total.name} · ${Money.format(total.amountPaisa)}"
                            },
                            onSelect = viewModel::setCategory,
                        )
                    }
                }
                item { SectionTitle("History") }
                if (!state.loading && state.entries.isEmpty()) {
                    item {
                        EmptyState(
                            if (state.hasAnyEntry) "Nothing matches this search or these dates." else "No ${type.singular} recorded yet.",
                        )
                    }
                }
                items(state.entries, key = { it.id }) { entry ->
                    TradeCard(
                        type, entry,
                        onOpen = { onDetails(entry.id) },
                        onEdit = { onEdit(entry.id) },
                        onPay = { toPay = entry },
                        onDelete = { toDelete = entry },
                    )
                }
            }
        }
    }

    toDelete?.let { entry ->
        ConfirmDialog(
            title = "Delete this ${type.singular}?",
            message = "${entry.details.description}, ${Money.format(entry.details.amountPaisa)}. " +
                "Its payments are also removed from the cash book.",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.delete(entry.id)
                toDelete = null
            },
            onDismiss = { toDelete = null },
        )
    }

    toPay?.let { entry ->
        PaymentDialog(
            entry = entry,
            onConfirm = { amount, account ->
                viewModel.pay(entry.id, amount, account)
                toPay = null
            },
            onDismiss = { toPay = null },
        )
    }

    error?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::clearError) { Text("OK") } },
        )
    }
}

@Composable
private fun TradeCard(
    type: TradeType,
    entry: TradeEntry,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onPay: () -> Unit,
    onDelete: () -> Unit,
) {
    val details = entry.details
    val subtitle = listOf(
        entry.categoryName,
        entry.partyName,
        if (entry.billNumber.isBlank()) "" else "Bill ${entry.billNumber}",
        DateTimeFormats.date(details.date),
        DateTimeFormats.time(details.time),
    ).filter { it.isNotBlank() }.joinToString(" · ")

    EntryCard(details.description, Money.format(details.amountPaisa), subtitle, ScanNotes.preview(details.notes), type.icon, type.tint(), onOpen) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (entry.outstandingPaisa > 0) {
                    "${type.outstandingLabel}: ${Money.format(entry.outstandingPaisa)}"
                } else {
                    "Paid"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.weight(1f))
            if (entry.outstandingPaisa > 0) TextButton(onClick = onPay) { Text("Pay") }
            TextButton(onClick = onEdit) { Text("Edit") }
            IconButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete") }
        }
    }
}

@Composable
internal fun PaymentDialog(
    entry: TradeEntry,
    onConfirm: (String, PaymentAccount) -> Unit,
    onDismiss: () -> Unit,
) {
    var amount by remember { mutableStateOf("") }
    var account by remember { mutableStateOf(PaymentAccount.CASH) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("Outstanding: ${Money.format(entry.outstandingPaisa)}")
                AmountField("Amount", amount, { amount = it })
                ChoiceChips(PaymentAccount.entries, account, { it.title }, { account = it })
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(amount, account) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
