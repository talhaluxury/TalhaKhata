package com.talhaluxury.talhakhata.khata.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.khata.data.PartyInput
import com.talhaluxury.talhakhata.khata.domain.LedgerBuilder
import com.talhaluxury.talhakhata.khata.domain.LedgerKind
import com.talhaluxury.talhakhata.khata.export.ReportBuilders
import com.talhaluxury.talhakhata.ui.components.AmountText
import com.talhaluxury.talhakhata.ui.components.CenteredContent
import com.talhaluxury.talhakhata.ui.components.ConfirmDialog
import com.talhaluxury.talhakhata.ui.components.EmptyState
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.components.SoftCard
import com.talhaluxury.talhakhata.ui.components.TextEntryField
import com.talhaluxury.talhakhata.ui.theme.Spacing
import java.time.LocalDate

private data class PartyRow(val id: String, val name: String, val phone: String, val balancePaisa: Long)

@Composable
fun PartyListScreen(vm: KhataViewModel, supplier: Boolean, go: (String) -> Unit, back: () -> Unit) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val error by vm.error.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.clearError() }

    ScreenScaffold(
        title = if (supplier) "Suppliers" else "Customers",
        onBack = back,
        onAdd = { adding = true },
        addLabel = if (supplier) "Add supplier" else "Add customer",
    ) { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            SnapshotGate(vm) { s ->
                val all = if (supplier) {
                    s.suppliers.map { PartyRow(it.id, it.name, it.phone, s.supplierBalance(it.id)) }
                } else {
                    s.customers.map { PartyRow(it.id, it.name, it.phone, s.customerBalance(it.id)) }
                }
                val rows = all.filter { query.isBlank() || it.name.contains(query.trim(), true) || it.phone.contains(query.trim()) }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.sm, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        SoftCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(Spacing.md)) {
                                Text(if (supplier) "Total you owe suppliers" else "Total customers owe you", style = MaterialTheme.typography.titleSmall)
                                AmountText(Money.format(all.sumOf { it.balancePaisa }))
                            }
                        }
                    }
                    item { TextEntryField("Search by name or phone", query, { query = it }) }
                    if (rows.isEmpty()) {
                        item {
                            EmptyState(
                                if (all.isEmpty()) {
                                    if (supplier) "No suppliers yet. Tap the add button to create the first one." else "No customers yet. Tap the add button to create the first one."
                                } else {
                                    "Nothing matches your search."
                                },
                            )
                        }
                    }
                    items(rows, key = { it.id }) { row ->
                        SoftCard(Modifier.fillMaxWidth(), onClick = { go(if (supplier) KhataRoutes.supplier(row.id) else KhataRoutes.customer(row.id)) }) {
                            Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(row.name, style = MaterialTheme.typography.titleMedium)
                                    if (row.phone.isNotBlank()) Text(row.phone, style = MaterialTheme.typography.bodySmall)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(Money.format(row.balancePaisa), style = MaterialTheme.typography.titleMedium)
                                    Text(if (supplier) "you owe" else "owes you", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        PartyDialog(
            title = if (supplier) "New supplier" else "New customer",
            isSupplier = supplier,
            initial = null,
            error = error,
            onSave = { input ->
                if (supplier) vm.saveSupplier(null, input) { adding = false } else vm.saveCustomer(null, input) { adding = false }
            },
            onDismiss = { adding = false },
        )
    }
}

/** One supplier's or customer's account: balance, every transaction, buttons and downloads. */
@Composable
fun PartyLedgerScreen(vm: KhataViewModel, supplier: Boolean, id: String, go: (String) -> Unit, back: () -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val filter = rememberFilterState()
    val error by vm.error.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.clearError() }

    ScreenScaffold(title = if (supplier) "Supplier account" else "Customer account", onBack = back) { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            SnapshotGate(vm) { s ->
                val name = if (supplier) s.supplier(id)?.name else s.customer(id)?.name
                if (name == null) {
                    EmptyState("This account no longer exists.")
                    return@SnapshotGate
                }
                val phone = if (supplier) s.supplier(id)?.phone.orEmpty() else s.customer(id)?.phone.orEmpty()
                val notes = if (supplier) s.supplier(id)?.notes.orEmpty() else s.customer(id)?.notes.orEmpty()
                val full = if (supplier) s.supplierLedger(id) else s.customerLedger(id)
                val range = filter.range(LocalDate.now())
                val shown = LedgerBuilder.slice(full, range)

                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.sm, bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        SoftCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Text(name, style = MaterialTheme.typography.titleLarge)
                                if (phone.isNotBlank()) Text(phone)
                                if (notes.isNotBlank()) Text(notes, style = MaterialTheme.typography.bodySmall)
                                Text(if (supplier) "You owe this supplier" else "This customer owes you", style = MaterialTheme.typography.titleSmall)
                                AmountText(Money.format(full.closingPaisa))
                            }
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                Button(
                                    onClick = { go(if (supplier) KhataRoutes.purchaseNew(id) else KhataRoutes.saleNew(id)) },
                                    modifier = Modifier.weight(1f),
                                ) { Text(if (supplier) "New bill" else "New sale") }
                                Button(
                                    onClick = { go(if (supplier) KhataRoutes.spayNew(id) else KhataRoutes.cpayNew(id)) },
                                    modifier = Modifier.weight(1f),
                                ) { Text(if (supplier) "Pay supplier" else "Receive payment") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                OutlinedButton(onClick = { editing = true }, modifier = Modifier.weight(1f)) { Text("Edit") }
                                OutlinedButton(onClick = { deleting = true }, modifier = Modifier.weight(1f)) { Text("Delete") }
                            }
                            ErrorText(error)
                        }
                    }
                    item { DateRangeChooser(filter) }
                    ledgerItems(
                        shown,
                        if (supplier) "Purchase" else "Sale",
                        if (supplier) "Payment" else "Received",
                    ) { entry ->
                        when (entry.kind) {
                            LedgerKind.BILL, LedgerKind.PAID_WITH_BILL -> go(KhataRoutes.purchase(entry.sourceId))
                            LedgerKind.PAYMENT -> go(KhataRoutes.spayEdit(entry.sourceId))
                            LedgerKind.SALE, LedgerKind.RECEIVED_WITH_SALE -> go(KhataRoutes.sale(entry.sourceId))
                            LedgerKind.CUSTOMER_PAYMENT -> go(KhataRoutes.cpayEdit(entry.sourceId))
                        }
                    }
                    item {
                        ExportBar(
                            vm,
                            build = {
                                listOf(if (supplier) ReportBuilders.supplierLedger(s, range, id) else ReportBuilders.customerLedger(s, range, id))
                            },
                            fileName = {
                                (if (supplier) ReportBuilders.supplierLedger(s, range, id) else ReportBuilders.customerLedger(s, range, id)).fileName
                            },
                        )
                    }
                }

                if (editing) {
                    val initial = if (supplier) {
                        s.supplier(id)?.let { PartyInput(it.name, it.phone, it.address, it.openingPaisa, it.notes) }
                    } else {
                        s.customer(id)?.let { PartyInput(it.name, it.phone, "", it.openingPaisa, it.notes) }
                    }
                    PartyDialog(
                        title = "Edit " + if (supplier) "supplier" else "customer",
                        isSupplier = supplier,
                        initial = initial,
                        error = error,
                        onSave = { input ->
                            if (supplier) vm.saveSupplier(id, input) { editing = false } else vm.saveCustomer(id, input) { editing = false }
                        },
                        onDismiss = { editing = false },
                    )
                }
                if (deleting) {
                    ConfirmDialog(
                        title = "Delete $name?",
                        message = "This removes the account. It is only possible when it has no bills, sales or payments.",
                        confirmLabel = "Delete",
                        onConfirm = {
                            deleting = false
                            if (supplier) vm.deleteSupplier(id) { back() } else vm.deleteCustomer(id) { back() }
                        },
                        onDismiss = { deleting = false },
                    )
                }
            }
        }
    }
}
