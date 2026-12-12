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
import androidx.compose.material3.TextButton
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
import com.talhaluxury.talhakhata.khata.data.PurchaseInput
import com.talhaluxury.talhakhata.khata.domain.ItemRowInput
import com.talhaluxury.talhakhata.khata.domain.ItemRules
import com.talhaluxury.talhakhata.khata.domain.PayMethod
import com.talhaluxury.talhakhata.khata.export.ReportBuilders
import com.talhaluxury.talhakhata.ui.components.AmountField
import com.talhaluxury.talhakhata.ui.components.CenteredContent
import com.talhaluxury.talhakhata.ui.components.ChoiceChips
import com.talhaluxury.talhakhata.ui.components.ConfirmDialog
import com.talhaluxury.talhakhata.ui.components.DateButton
import com.talhaluxury.talhakhata.ui.components.DropdownField
import com.talhaluxury.talhakhata.ui.components.EmptyState
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.components.SoftCard
import com.talhaluxury.talhakhata.ui.components.TextEntryField
import com.talhaluxury.talhakhata.ui.theme.Spacing
import com.talhaluxury.talhakhata.ui.trade.BillImage
import com.talhaluxury.talhakhata.ui.trade.BillPhotoField
import java.time.LocalDate

private enum class PayMode(val title: String) {
    FULL("Paid in full"),
    CREDIT("On credit (nothing paid)"),
    PART("Part paid"),
}

@Composable
fun PurchaseFormScreen(vm: KhataViewModel, billId: String?, presetSupplier: String?, back: () -> Unit) {
    var supplierId by rememberSaveable { mutableStateOf(presetSupplier) }
    var day by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    var billNo by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    val rowsState = rememberItemRows()
    var payMode by rememberSaveable { mutableStateOf(PayMode.CREDIT) }
    var paidText by rememberSaveable { mutableStateOf("") }
    var method by rememberSaveable { mutableStateOf(PayMethod.CASH) }
    var image by rememberSaveable { mutableStateOf("") }
    var initialized by rememberSaveable { mutableStateOf(billId == null) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    var addingSupplier by rememberSaveable { mutableStateOf(false) }
    val error by vm.error.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.clearError() }

    ScreenScaffold(title = if (billId == null) "New purchase bill" else "Edit purchase bill", onBack = back) { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            SnapshotGate(vm) { s ->
                if (!initialized) {
                    LaunchedEffect(Unit) {
                        val bill = s.bills.firstOrNull { it.id == billId }
                        if (bill != null) {
                            supplierId = bill.supplierId
                            day = bill.date.toEpochDay()
                            billNo = bill.billNumber
                            notes = bill.notes
                            image = bill.imagePath
                            method = bill.payMethod
                            rowsState.value = s.itemsOfBill(bill.id).map {
                                ItemRowInput(it.name, it.quantity.toString(), Money.toInput(it.ratePaisa))
                            }.ifEmpty { listOf(ItemRowInput()) }
                            when {
                                bill.paidPaisa == bill.totalPaisa -> payMode = PayMode.FULL
                                bill.paidPaisa == 0L -> payMode = PayMode.CREDIT
                                else -> {
                                    payMode = PayMode.PART
                                    paidText = Money.toInput(bill.paidPaisa)
                                }
                            }
                        }
                        initialized = true
                    }
                    return@SnapshotGate
                }
                val rows = rowsState.value
                val total = rows.sumOf { ItemRules.rowTotal(it) ?: 0L }
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (s.suppliers.isEmpty()) Text("Add a supplier first, then choose it here.", color = MaterialTheme.colorScheme.error)
                    DropdownField("Supplier", s.supplier(supplierId)?.name.orEmpty(), s.suppliers, { it.name }, { supplierId = it.id })
                    TextButton(onClick = { addingSupplier = true }) { Text("+ New supplier") }
                    DateButton("Bill date", LocalDate.ofEpochDay(day), { day = it.toEpochDay() }, Modifier.fillMaxWidth())
                    TextEntryField("Bill number (optional)", billNo, { billNo = it })

                    Text("Items", style = MaterialTheme.typography.titleMedium)
                    ItemRowsEditor(rows, { rowsState.value = it }, "Rate (per suit)", s.knownItemNames())

                    Text("Payment", style = MaterialTheme.typography.titleMedium)
                    ChoiceChips(PayMode.entries, payMode, { it.title }, { payMode = it })
                    if (payMode == PayMode.PART) {
                        AmountField("Amount paid now", paidText, { paidText = it })
                        val paid = Money.parseToPaisa(paidText) ?: 0L
                        MoneyLine("Left on credit", (total - paid).coerceAtLeast(0))
                    }
                    if (payMode != PayMode.CREDIT) {
                        Text("Paid by", style = MaterialTheme.typography.bodySmall)
                        PayMethodChips(method) { method = it }
                    }

                    BillPhotoField(vm.images, image, { uri -> vm.importPhoto(uri) { image = it } }, { image = "" })
                    TextEntryField("Notes (optional)", notes, { notes = it }, singleLine = false)
                    ErrorText(localError ?: error)
                    Button(
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            localError = null
                            vm.clearError()
                            val supplier = supplierId
                            if (supplier == null) {
                                localError = "Choose a supplier"
                                return@Button
                            }
                            val parsed = ItemRules.parseRows(rows)
                            if (parsed.isFailure) {
                                localError = parsed.exceptionOrNull()?.message
                                return@Button
                            }
                            val items = parsed.getOrThrow()
                            val sum = items.sumOf { it.totalPaisa }
                            val paid = when (payMode) {
                                PayMode.FULL -> sum
                                PayMode.CREDIT -> 0L
                                PayMode.PART -> Money.parseToPaisa(paidText) ?: run {
                                    localError = "Enter the amount paid now"
                                    return@Button
                                }
                            }
                            val numbers = s.bills.filter { it.supplierId == supplier }.map { it.id to it.billNumber }
                            vm.savePurchase(
                                billId,
                                PurchaseInput(supplier, LocalDate.ofEpochDay(day), billNo, notes, image, items, paid, method),
                                numbers,
                                back,
                            )
                        },
                    ) { Text("Save bill") }
                }
                if (addingSupplier) {
                    PartyDialog(
                        title = "New supplier",
                        isSupplier = true,
                        initial = null,
                        error = error,
                        onSave = { input -> vm.saveSupplier(null, input) { addingSupplier = false } },
                        onDismiss = { addingSupplier = false },
                    )
                }
            }
        }
    }
}

@Composable
fun PurchaseListScreen(vm: KhataViewModel, go: (String) -> Unit, back: () -> Unit) {
    val filter = rememberFilterState()
    ScreenScaffold(title = "Purchase bills", onBack = back, onAdd = { go(KhataRoutes.purchaseNew()) }, addLabel = "Add purchase bill") { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            SnapshotGate(vm) { s ->
                val range = filter.range(LocalDate.now())
                val shown = s.bills.filter { b ->
                    (range == null || b.date in range) &&
                        (filter.partyId.value == null || b.supplierId == filter.partyId.value) &&
                        (filter.method.value == null || (b.paidPaisa > 0 && b.payMethod == filter.method.value)) &&
                        filter.amountOk(b.totalPaisa) &&
                        filter.matches(
                            s.supplier(b.supplierId)?.name.orEmpty() + " " + b.billNumber + " " + b.notes + " " +
                                s.itemsOfBill(b.id).joinToString(" ") { it.name },
                        )
                }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.sm, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { FilterBar(filter, s.suppliers.map { it.id to it.name }, "Supplier", showMethod = true) }
                    item {
                        SoftCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Text("${shown.size} bill(s)", style = MaterialTheme.typography.titleSmall)
                                MoneyLine("Total purchases", shown.sumOf { it.totalPaisa }, bold = true)
                                MoneyLine("Paid", shown.sumOf { it.paidPaisa })
                                MoneyLine("Still due on these bills", shown.sumOf { it.totalPaisa - it.paidPaisa })
                            }
                        }
                    }
                    if (shown.isEmpty()) item { EmptyState("No purchase bills match. Tap the add button to enter one.") }
                    items(shown, key = { it.id }) { b ->
                        SoftCard(Modifier.fillMaxWidth(), onClick = { go(KhataRoutes.purchase(b.id)) }) {
                            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Row {
                                    Text(
                                        s.supplier(b.supplierId)?.name.orEmpty() + if (b.billNumber.isBlank()) "" else "  #${b.billNumber}",
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(Money.format(b.totalPaisa), style = MaterialTheme.typography.titleMedium)
                                }
                                Text(DateTimeFormats.date(b.date) + " - " + s.itemsOfBill(b.id).sumOf { it.quantity } + " suits", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "Paid ${Money.format(b.paidPaisa)}  -  Due ${Money.format(b.totalPaisa - b.paidPaisa)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    item {
                        ExportBar(
                            vm,
                            build = {
                                listOf(ReportBuilders.purchases(s, range, filter.partyId.value))
                            },
                            fileName = { ReportBuilders.purchases(s, range, filter.partyId.value).fileName },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PurchaseDetailsScreen(vm: KhataViewModel, billId: String, go: (String) -> Unit, back: () -> Unit) {
    var deleting by rememberSaveable { mutableStateOf(false) }
    val error by vm.error.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.clearError() }
    ScreenScaffold(title = "Purchase bill", onBack = back) { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            SnapshotGate(vm) { s ->
                val bill = s.bills.firstOrNull { it.id == billId }
                if (bill == null) {
                    EmptyState("This bill no longer exists.")
                    return@SnapshotGate
                }
                val items = s.itemsOfBill(billId)
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SoftCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Text(s.supplier(bill.supplierId)?.name.orEmpty(), style = MaterialTheme.typography.titleLarge)
                            Text(DateTimeFormats.date(bill.date) + if (bill.billNumber.isBlank()) "" else "   Bill no. ${bill.billNumber}")
                            if (bill.notes.isNotBlank()) Text(bill.notes, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    SoftCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            items.forEach {
                                Row {
                                    Text("${it.name}\n${it.quantity} x ${Money.format(it.ratePaisa)}", Modifier.weight(1f))
                                    Text(Money.format(it.totalPaisa))
                                }
                            }
                            MoneyLine("Bill total", bill.totalPaisa, bold = true)
                            MoneyLine("Paid (${bill.payMethod.title})", bill.paidPaisa)
                            MoneyLine("Left on this bill", bill.totalPaisa - bill.paidPaisa)
                        }
                    }
                    if (bill.imagePath.isNotEmpty()) BillImage(vm.images, bill.imagePath)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Button(onClick = { go(KhataRoutes.purchaseEdit(billId)) }, modifier = Modifier.weight(1f)) { Text("Edit") }
                        OutlinedButton(onClick = { deleting = true }, modifier = Modifier.weight(1f)) { Text("Delete") }
                    }
                    ErrorText(error)
                    ExportBar(
                        vm,
                        build = { listOf(ReportBuilders.purchaseBill(s, billId)) },
                        fileName = { ReportBuilders.purchaseBill(s, billId).fileName },
                    )
                }
                if (deleting) {
                    val before = s.stock()
                    val after = s.stock(excludeBillId = billId)
                    val short = after.levels.filter { it.quantity < 0 && (before.level(it.itemKey)?.quantity ?: 0L) >= 0 }
                    val warning = if (short.isEmpty()) {
                        ""
                    } else {
                        "\n\nWarning: stock of " + short.joinToString(", ") { it.itemName } +
                            " would go below zero because these suits were already sold."
                    }
                    ConfirmDialog(
                        title = "Delete this bill?",
                        message = "The bill is removed from the supplier's account and the stock. This cannot be undone.$warning",
                        confirmLabel = "Delete",
                        onConfirm = {
                            deleting = false
                            vm.deletePurchase(billId) { back() }
                        },
                        onDismiss = { deleting = false },
                    )
                }
            }
        }
    }
}
