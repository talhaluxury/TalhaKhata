package com.talhaluxury.talhakhata.ui.cash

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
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
import com.talhaluxury.talhakhata.domain.model.CashDirection
import com.talhaluxury.talhakhata.domain.model.CashEntry
import com.talhaluxury.talhakhata.domain.model.CashKind
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.ui.components.AmountField
import com.talhaluxury.talhakhata.ui.components.ChoiceChips
import com.talhaluxury.talhakhata.ui.components.ConfirmDialog
import com.talhaluxury.talhakhata.ui.components.DateTimeFields
import com.talhaluxury.talhakhata.ui.components.DropdownField
import com.talhaluxury.talhakhata.ui.components.EmptyState
import com.talhaluxury.talhakhata.ui.components.EntryCard
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.components.TextEntryField
import com.talhaluxury.talhakhata.ui.theme.Spacing

@Composable
fun CashScreen(viewModel: CashViewModel, onBack: () -> Unit) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<CashEntry?>(null) }

    ScreenScaffold(title = "Cash book", onBack = onBack, onAdd = viewModel::openForm) { padding ->
        val list = entries
        if (list != null && list.isEmpty()) {
            EmptyState("No money movement yet. Tap + to add an opening balance.", Modifier.padding(padding))
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.sm, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            items(list.orEmpty(), key = { it.id }) { entry ->
                val details = entry.details
                val sign = if (entry.kind.direction == CashDirection.IN) "+" else "−"
                val subtitle = listOf(
                    entry.kind.title,
                    entry.categoryName,
                    entry.account.title,
                    DateTimeFormats.date(details.date),
                    DateTimeFormats.time(details.time),
                ).joinToString(" · ")
                EntryCard(details.description, sign + Money.format(details.amountPaisa), subtitle, details.notes) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.weight(1f))
                        if (entry.kind.isManual) {
                            TextButton(onClick = { viewModel.openEdit(entry) }) { Text("Edit") }
                        }
                        IconButton(onClick = { toDelete = entry }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete")
                        }
                    }
                }
            }
        }
    }

    form?.let { CashFormDialog(it, viewModel) }

    toDelete?.let { entry ->
        ConfirmDialog(
            title = "Delete this movement?",
            message = if (entry.kind.isManual) {
                "${entry.details.description}, ${Money.format(entry.details.amountPaisa)}"
            } else {
                "This is a payment. Deleting it makes the amount outstanding again."
            },
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.delete(entry.id)
                toDelete = null
            },
            onDismiss = { toDelete = null },
        )
    }
}

@Composable
internal fun CashFormDialog(state: CashFormState, viewModel: CashViewModel) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = viewModel::closeForm,
        title = { Text(if (state.editingId == null) "Money in or out" else "Edit money movement") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                DropdownField("Type", state.kind.title, CashKind.entries.filter { it.isManual }, { it.title }) { kind ->
                    viewModel.edit { it.copy(kind = kind) }
                }
                AmountField("Amount", state.amount, { v -> viewModel.edit { it.copy(amount = v) } })
                DateTimeFields(
                    date = state.date,
                    time = state.time,
                    onDate = { v -> viewModel.edit { it.copy(date = v) } },
                    onTime = { v -> viewModel.edit { it.copy(time = v) } },
                )
                TextEntryField("Description", state.description, { v -> viewModel.edit { it.copy(description = v) } })
                DropdownField(
                    label = "Category",
                    selectedText = categories.firstOrNull { it.id == state.categoryId }?.name.orEmpty(),
                    options = categories,
                    text = { it.name },
                    onSelect = { c -> viewModel.edit { it.copy(categoryId = c.id) } },
                )
                ChoiceChips(PaymentAccount.entries, state.account, { it.title }) { account ->
                    viewModel.edit { it.copy(account = account) }
                }
                TextEntryField("Notes (optional)", state.notes, { v -> viewModel.edit { it.copy(notes = v) } })
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                state.duplicateWarning?.let { Text("$it Press Save again to keep both.", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = viewModel::save, enabled = !state.saving) { Text("Save") } },
        dismissButton = { TextButton(onClick = viewModel::closeForm) { Text("Cancel") } },
    )
}
