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
import com.talhaluxury.talhakhata.khata.data.SaleInput
import com.talhaluxury.talhakhata.khata.domain.ItemRowInput
import com.talhaluxury.talhakhata.khata.domain.ItemRules
import com.talhaluxury.talhakhata.khata.domain.PayMethod
import com.talhaluxury.talhakhata.khata.domain.SaleType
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
import java.time.LocalDate

@Composable
fun SaleFormScreen(vm: KhataViewModel, saleId: String?, presetCustomer: String?, back: () -> Unit) {
    var type by rememberSaveable { mutableStateOf(if (presetCustomer != null) SaleType.CREDIT else SaleType.CASH) }
    var customerId by rememberSaveable { mutableStateOf(presetCustomer) }
    var customerName by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    val rowsState = rememberItemRows()
    var receivedText by rememberSaveable { mutableStateOf("") }
    var method by rememberSaveable { mutableStateOf(PayMethod.CASH) }
    var notes by rememberSaveable { mutableStateOf("") }
    var initialized by rememberSaveable { mutableStateOf(saleId == null) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    var stockWarning by rememberSaveable { mutableStateOf<String?>(null) }
    var addingCustomer by rememberSaveable { mutableStateOf(false) }
    val error by vm.error.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.clearError() }

    ScreenScaffold(title = if (saleId == null) "New sale" else "Edit sale", onBack = back) { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            SnapshotGate(vm) { s ->
                if (!initialized) {
                    LaunchedEffect(Unit) {
                        val sale = s.sales.firstOrNull { it.id == saleId }
                        if (sale != null) {
                            type = sale.saleType
                            customerId = sale.customerId
                            customerName = sale.customerName
                            day = sale.date.toEpochDay()
                            notes = sale.notes
                            method = sale.receivedMethod
                            if (sale.saleType == SaleType.CREDIT && sale.receivedPaisa > 0) receivedText = Money.toInput(sale.receivedPaisa)
                            rowsState.value = s.itemsOfSale(sale.id).map {
                                ItemRowInput(it.name, it.quantity.toString(), Money.toInput(it.ratePaisa), if (it.profitPaisa == 0L) "" else Money.toInput(it.profitPaisa))
                            }.ifEmpty { listOf(ItemRowInput()) }
                        }
                        initialized = true
                    }
                    return@SnapshotGate
                }
                val rows = rowsState.value
                val total = rows.sumOf { ItemRules.rowTotal(it) ?: 0L }

                /** Checks everything, warns if stock is short (unless [force]), then saves. */
                fun attempt(force: Boolean) {
                    localError = null
                    vm.clearError()
                    val parsed = ItemRules.parseRows(rows)
                    if (parsed.isFailure) {
                        localError = parsed.exceptionOrNull()?.message
                        return
                    }
                    val items = parsed.getOrThrow()
                    val sum = items.sumOf { it.totalPaisa }
                    val customer = customerId
                    var received = sum
                    if (type == SaleType.CREDIT) {
                        if (customer == null) {
                            localError = "A credit sale needs a customer. Choose or add one."
                            return
                        }
                        received = if (receivedText.isBlank()) 0L else (Money.parseToPaisa(receivedText) ?: run {
                            localError = "The amount received is not valid"
                            return
                        })
                    }
                    if (!force) {
                        val stock = s.stock(excludeSaleId = saleId)
                        val needed = items.groupBy { ItemRules.itemKey(it.name) }
                        val short = needed.mapNotNull { (key, list) ->
                            val want = list.sumOf { it.quantity }
                            val have = stock.level(key)?.quantity ?: 0L
                            if (want > have) "${list.first().name}: in stock ${maxOf(have, 0L)}, selling $want" else null
                        }
                        if (short.isNotEmpty()) {
                            stockWarning = short.joinToString("\n")
                            return
                        }
                    }
                    val name = if (type == SaleType.CREDIT) s.customer(customer)?.name.orEmpty() else customerName
                    vm.saveSale(
                        saleId,
                        SaleInput(
                            customerId = if (type == SaleType.CREDIT) customer else null,
                            customerName = name,
                            date = LocalDate.ofEpochDay(day),
                            saleType = type,
                            notes = notes,
                            items = items,
                            receivedPaisa = received,
                            receivedMethod = if (type == SaleType.CREDIT) method else PayMethod.CASH,
                        ),
                        back,
                    )
                }

                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DateButton("Sale date", LocalDate.ofEpochDay(day), { day = it.toEpochDay() }, Modifier.fillMaxWidth())
                    Text("Payment type", style = MaterialTheme.typography.titleSmall)
                    ChoiceChips(SaleType.entries, type, { it.title }, { type = it })
                    if (type == SaleType.CREDIT) {
                        DropdownField("Customer", s.customer(customerId)?.name.orEmpty(), s.customers, { it.name }, { customerId = it.id })
                        TextButton(onClick = { addingCustomer = true }) { Text("+ New customer") }
                    } else {
                        TextEntryField("Customer name (optional)", customerName, { customerName = it })
                    }

                    Text("Items sold", style = MaterialTheme.typography.titleMedium)
                    ItemRowsEditor(rows, { rowsState.value = it }, "Sale rate (per suit)", s.knownItemNames(), profitLabel = "Your profit per suit")

                    if (type == SaleType.CREDIT) {
                        AmountField("Received now (optional)", receivedText, { receivedText = it })
                        val got = Money.parseToPaisa(receivedText) ?: 0L
                        MoneyLine("Goes on the customer's account", (total - got).coerceAtLeast(0))
                        if (got > 0) {
                            Text("Received by", style = MaterialTheme.typography.bodySmall)
                            PayMethodChips(method) { method = it }
                        }
                    } else {
                        Text("A cash sale is paid in full now and is not added to any customer's account.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextEntryField("Notes (optional)", notes, { notes = it }, singleLine = false)
                    ErrorText(localError ?: error)
                    Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = { attempt(false) }) { Text("Save sale") }
                }

                stockWarning?.let { warning ->
                    ConfirmDialog(
                        title = "Not enough stock",
                        message = "$warning\n\nSave this sale anyway? The missing suits will have no cost on record, so profit will be an estimate.",
                        confirmLabel = "Save anyway",
                        onConfirm = {
                            stockWarning = null
                            attempt(true)
                        },
                        onDismiss = { stockWarning = null },
                    )
                }
                if (addingCustomer) {
                    PartyDialog(
                        title = "New customer",
                        isSupplier = false,
                        initial = null,
                        error = error,
                        onSave = { input -> vm.saveCustomer(null, input) { addingCustomer = false } },
                        onDismiss = { addingCustomer = false },
                    )
                }
            }
        }
    }
}

@Composable
fun SaleListScreen(vm: KhataViewModel, go: (String) -> Unit, back: () -> Unit) {
    val filter = rememberFilterState(com.talhaluxury.talhakhata.khata.domain.RangePreset.TODAY)
    var typeFilter by rememberSaveable { mutableStateOf<SaleType?>(null) }
    ScreenScaffold(title = "Sales history", onBack = back, onAdd = { go(KhataRoutes.saleNew()) }, addLabel = "Add sale") { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            SnapshotGate(vm) { s ->
                val range = filter.range(LocalDate.now())
                val shown = s.sales.filter { sale ->
                    (range == null || sale.date in range) &&
                        (typeFilter == null || sale.saleType == typeFilter) &&
                        (filter.partyId.value == null || sale.customerId == filter.partyId.value) &&
                        filter.amountOk(sale.totalPaisa) &&
                        filter.matches(
                            sale.customerName + " " + s.customer(sale.customerId)?.name.orEmpty() + " " + sale.notes + " " +
                                s.itemsOfSale(sale.id).joinToString(" ") { it.name },
                        )
                }
                val ids = shown.map { it.id }.toSet()
                val qty = s.saleItems.filter { it.saleId in ids }.sumOf { it.quantity }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.sm, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            FilterBar(filter, s.customers.map { it.id to it.name }, "Customer")
                            ChoiceChips(listOf<SaleType?>(null) + SaleType.entries, typeFilter, { it?.title ?: "Cash and credit" }, { typeFilter = it })
                        }
                    }
                    item {
                        SoftCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Text("${shown.size} sale(s), $qty suits sold", style = MaterialTheme.typography.titleSmall)
                                MoneyLine("Total sales", shown.sumOf { it.totalPaisa }, bold = true)
                                MoneyLine("Cash sales", shown.filter { it.saleType == SaleType.CASH }.sumOf { it.totalPaisa })
                                MoneyLine("Credit sales", shown.filter { it.saleType == SaleType.CREDIT }.sumOf { it.totalPaisa })
                            }
                        }
                    }
                    if (shown.isEmpty()) item { EmptyState("No sales here. Change the dates or tap the add button.") }
                    items(shown, key = { it.id }) { sale ->
                        SoftCard(Modifier.fillMaxWidth(), onClick = { go(KhataRoutes.sale(sale.id)) }) {
                            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Row {
                                    Text(
                                        sale.customerName.ifBlank { s.customer(sale.customerId)?.name.orEmpty() }.ifBlank { "Walk-in customer" },
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(Money.format(sale.totalPaisa), style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    DateTimeFormats.date(sale.date) + " - " + sale.saleType.title + " - " +
                                        s.itemsOfSale(sale.id).sumOf { it.quantity } + " suits",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    s.itemsOfSale(sale.id).joinToString(", ") { it.name },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                    item {
                        ExportBar(
                            vm,
                            build = { listOf(ReportBuilders.dailySales(s, range, filter.partyId.value), ReportBuilders.monthlySales(s, range)) },
                            fileName = { ReportBuilders.dailySales(s, range, filter.partyId.value).fileName },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SaleDetailsScreen(vm: KhataViewModel, saleId: String, go: (String) -> Unit, back: () -> Unit) {
    var deleting by rememberSaveable { mutableStateOf(false) }
    val error by vm.error.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.clearError() }
    ScreenScaffold(title = "Sale", onBack = back) { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            SnapshotGate(vm) { s ->
                val sale = s.sales.firstOrNull { it.id == saleId }
                if (sale == null) {
                    EmptyState("This sale no longer exists.")
                    return@SnapshotGate
                }
                val items = s.itemsOfSale(saleId)
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SoftCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Text(
                                sale.customerName.ifBlank { s.customer(sale.customerId)?.name.orEmpty() }.ifBlank { "Walk-in customer" },
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(DateTimeFormats.date(sale.date) + " - " + sale.saleType.title + " sale")
                            if (sale.notes.isNotBlank()) Text(sale.notes, style = MaterialTheme.typography.bodySmall)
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
                            MoneyLine("Total", sale.totalPaisa, bold = true)
                            MoneyLine("Received", sale.receivedPaisa)
                            if (sale.saleType == SaleType.CREDIT) MoneyLine("Left on the customer's account", sale.totalPaisa - sale.receivedPaisa)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Button(onClick = { go(KhataRoutes.saleEdit(saleId)) }, modifier = Modifier.weight(1f)) { Text("Edit") }
                        OutlinedButton(onClick = { deleting = true }, modifier = Modifier.weight(1f)) { Text("Delete") }
                    }
                    ErrorText(error)
                    Text("Sale receipt", style = MaterialTheme.typography.titleSmall)
                    ExportBar(
                        vm,
                        build = { listOf(ReportBuilders.saleReceipt(s, saleId)) },
                        fileName = { ReportBuilders.saleReceipt(s, saleId).fileName },
                    )
                }
                if (deleting) {
                    ConfirmDialog(
                        title = "Delete this sale?",
                        message = "The suits go back into stock and the customer's balance is recalculated. This cannot be undone.",
                        confirmLabel = "Delete",
                        onConfirm = {
                            deleting = false
                            vm.deleteSale(saleId) { back() }
                        },
                        onDismiss = { deleting = false },
                    )
                }
            }
        }
    }
}
