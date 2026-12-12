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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.core.DateTimeFormats
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.khata.data.PaymentInput
import com.talhaluxury.talhakhata.khata.domain.PayMethod
import com.talhaluxury.talhakhata.khata.export.ReportBuilders
import com.talhaluxury.talhakhata.ui.components.AmountField
import com.talhaluxury.talhakhata.ui.components.CenteredContent
import com.talhaluxury.talhakhata.ui.components.ConfirmDialog
import com.talhaluxury.talhakhata.ui.components.DateButton
import com.talhaluxury.talhakhata.ui.components.DropdownField
import com.talhaluxury.talhakhata.ui.components.EmptyState
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.components.SoftCard
import com.talhaluxury.talhakhata.ui.components.TextEntryField
import com.talhaluxury.talhakhata.ui.theme.Spacing
import com.talhaluxury.talhakhata.ui.trade.BillPhotoField
import java.time.LocalDate

/** Supplier payment (money you pay out) or customer payment (money you receive). */
@Composable
fun PaymentFormScreen(vm: KhataViewModel, supplier: Boolean, paymentId: String?, presetParty: String?, back: () -> Unit) {
    var partyId by rememberSaveable { mutableStateOf(presetParty) }
    var day by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    var amountText by rememberSaveable { mutableStateOf("") }
    var method by rememberSaveable { mutableStateOf(PayMethod.CASH) }
    var note by rememberSaveable { mutableStateOf("") }
    var image by rememberSaveable { mutableStateOf("") }
    var initialized by rememberSaveable { mutableStateOf(paymentId == null) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val error by vm.error.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.clearError() }

    val title = (if (paymentId == null) "New " else "Edit ") + if (supplier) "supplier payment" else "customer payment"
    ScreenScaffold(title = title, onBack = back) { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            SnapshotGate(vm) { s ->
                if (!initialized) {
                    LaunchedEffect(Unit) {
                        if (supplier) {
                            s.supplierPayments.firstOrNull { it.id == paymentId }?.let {
                                partyId = it.supplierId
                                day = it.date.toEpochDay()
                                amountText = Money.toInput(it.amountPaisa)
                                method = it.method
                                note = it.note
                                image = it.imagePath
                            }
                        } else {
                            s.customerPayments.firstOrNull { it.id == paymentId }?.let {
                                partyId = it.customerId
                                day = it.date.toEpochDay()
                                amountText = Money.toInput(it.amountPaisa)
                                method = it.method
                                note = it.note
                            }
                        }
                        initialized = true
                    }
                    return@SnapshotGate
                }
                val parties: List<Pair<String, String>> =
                    if (supplier) s.suppliers.map { it.id to it.name } else s.customers.map { it.id to it.name }
                val balance = partyId?.let { if (supplier) s.supplierBalance(it) else s.customerBalance(it) }
                val amount = Money.parseToPaisa(amountText)

                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (parties.isEmpty()) {
                        Text(
                            if (supplier) "Add a supplier first." else "Add a customer first.",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    DropdownField(
                        if (supplier) "Supplier" else "Customer",
                        parties.firstOrNull { it.first == partyId }?.second.orEmpty(),
                        parties, { it.second }, { partyId = it.first },
                    )
                    if (balance != null) {
                        MoneyLine(if (supplier) "You owe this supplier now" else "This customer owes you now", balance, bold = true)
                        if (amount != null && amount > balance && paymentId == null) {
                            Text(
                                "This is more than the current balance. It is allowed and will show as an advance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    DateButton(if (supplier) "Payment date" else "Date received", LocalDate.ofEpochDay(day), { day = it.toEpochDay() }, Modifier.fillMaxWidth())
                    AmountField("Amount", amountText, { amountText = it })
                    Text(if (supplier) "Paid by" else "Received by", style = MaterialTheme.typography.bodySmall)
                    PayMethodChips(method) { method = it }
                    TextEntryField("Note (optional)", note, { note = it }, singleLine = false)
                    if (supplier) BillPhotoField(vm.images, image, { uri -> vm.importPhoto(uri) { image = it } }, { image = "" })
                    ErrorText(localError ?: error)
                    Button(
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            localError = null
                            vm.clearError()
                            val party = partyId
                            val paisa = Money.parseToPaisa(amountText)
                            if (party == null) {
                                localError = if (supplier) "Choose a supplier" else "Choose a customer"
                                return@Button
                            }
                            if (paisa == null || paisa <= 0) {
                                localError = "Enter an amount more than 0"
                                return@Button
                            }
                            val input = PaymentInput(party, LocalDate.ofEpochDay(day), paisa, method, note, image)
                            if (supplier) vm.saveSupplierPayment(paymentId, input, back) else vm.saveCustomerPayment(paymentId, input, back)
                        },
                    ) { Text("Save payment") }
                    if (paymentId != null) OutlinedButton(onClick = { deleting = true }, modifier = Modifier.fillMaxWidth()) { Text("Delete this payment") }
                }
                if (deleting && paymentId != null) {
                    ConfirmDialog(
                        title = "Delete this payment?",
                        message = "The balance is recalculated without it. This cannot be undone.",
                        confirmLabel = "Delete",
                        onConfirm = {
                            deleting = false
                            if (supplier) vm.deleteSupplierPayment(paymentId, back) else vm.deleteCustomerPayment(paymentId, back)
                        },
                        onDismiss = { deleting = false },
                    )
                }
            }
        }
    }
}

private data class PayRow(val id: String, val partyId: String, val party: String, val date: LocalDate, val amount: Long, val method: PayMethod, val note: String)

@Composable
fun PaymentListScreen(vm: KhataViewModel, supplier: Boolean, go: (String) -> Unit, back: () -> Unit) {
    val filter = rememberFilterState()
    ScreenScaffold(
        title = if (supplier) "Supplier payments" else "Customer payments",
        onBack = back,
        onAdd = { go(if (supplier) KhataRoutes.spayNew() else KhataRoutes.cpayNew()) },
        addLabel = "Add payment",
    ) { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            SnapshotGate(vm) { s ->
                val range = filter.range(LocalDate.now())
                val all = if (supplier) {
                    s.supplierPayments.map { PayRow(it.id, it.supplierId, s.supplier(it.supplierId)?.name.orEmpty(), it.date, it.amountPaisa, it.method, it.note) }
                } else {
                    s.customerPayments.map { PayRow(it.id, it.customerId, s.customer(it.customerId)?.name.orEmpty(), it.date, it.amountPaisa, it.method, it.note) }
                }
                val shown = all.filter {
                    (range == null || it.date in range) &&
                        (filter.partyId.value == null || it.partyId == filter.partyId.value) &&
                        (filter.method.value == null || it.method == filter.method.value) &&
                        filter.amountOk(it.amount) && filter.matches(it.party + " " + it.note)
                }
                val parties = if (supplier) s.suppliers.map { it.id to it.name } else s.customers.map { it.id to it.name }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.sm, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { FilterBar(filter, parties, if (supplier) "Supplier" else "Customer", showMethod = true) }
                    item {
                        SoftCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(Spacing.md)) {
                                MoneyLine("${shown.size} payment(s), total", shown.sumOf { it.amount }, bold = true)
                            }
                        }
                    }
                    if (shown.isEmpty()) item { EmptyState("No payments match. Tap the add button to record one.") }
                    items(shown, key = { it.id }) { p ->
                        SoftCard(Modifier.fillMaxWidth(), onClick = { go(if (supplier) KhataRoutes.spayEdit(p.id) else KhataRoutes.cpayEdit(p.id)) }) {
                            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Row {
                                    Text(p.party, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                    Text(Money.format(p.amount), style = MaterialTheme.typography.titleMedium)
                                }
                                Text(DateTimeFormats.date(p.date) + " - " + p.method.title, style = MaterialTheme.typography.bodySmall)
                                if (p.note.isNotBlank()) Text(p.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    item {
                        ExportBar(
                            vm,
                            build = {
                                listOf(
                                    if (supplier) ReportBuilders.supplierPayments(s, range, filter.partyId.value)
                                    else ReportBuilders.customerPayments(s, range, filter.partyId.value),
                                )
                            },
                            fileName = {
                                (
                                    if (supplier) ReportBuilders.supplierPayments(s, range, filter.partyId.value)
                                    else ReportBuilders.customerPayments(s, range, filter.partyId.value)
                                    ).fileName
                            },
                        )
                    }
                }
            }
        }
    }
}
