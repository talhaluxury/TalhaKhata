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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.core.DateTimeFormats
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.khata.data.AdjustmentInput
import com.talhaluxury.talhakhata.khata.data.KhataSnapshot
import com.talhaluxury.talhakhata.khata.domain.ItemRules
import com.talhaluxury.talhakhata.khata.domain.RangePreset
import com.talhaluxury.talhakhata.khata.domain.describe
import com.talhaluxury.talhakhata.khata.export.ExportFormat
import com.talhaluxury.talhakhata.khata.export.PartyKind
import com.talhaluxury.talhakhata.khata.export.ReportBuilders
import com.talhaluxury.talhakhata.khata.export.ReportKind
import com.talhaluxury.talhakhata.ui.components.CenteredContent
import com.talhaluxury.talhakhata.ui.components.ChoiceChips
import com.talhaluxury.talhakhata.ui.components.ConfirmDialog
import com.talhaluxury.talhakhata.ui.components.DateButton
import com.talhaluxury.talhakhata.ui.components.DropdownField
import com.talhaluxury.talhakhata.ui.components.EmptyState
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.components.SectionTitle
import com.talhaluxury.talhakhata.ui.components.SoftCard
import com.talhaluxury.talhakhata.ui.components.TextEntryField
import com.talhaluxury.talhakhata.ui.theme.Spacing
import java.time.LocalDate

// ---- stock -----------------------------------------------------------------------------------

@Composable
fun StockScreen(vm: KhataViewModel, back: () -> Unit) {
    var adjusting by rememberSaveable { mutableStateOf(false) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val error by vm.error.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.clearError() }

    ScreenScaffold(title = "Stock", onBack = back, onAdd = { adjusting = true }, addLabel = "Adjust stock") { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            SnapshotGate(vm) { s ->
                val stock = s.stock()
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.sm, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        SoftCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Text("Suits in stock: ${stock.totalQuantity}", style = MaterialTheme.typography.titleMedium)
                                MoneyLine("Stock value (at cost)", stock.totalValuePaisa, bold = true)
                                Text(
                                    "Cost method: weighted average cost. Stock goes up with purchase bills and down with sales.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (stock.levels.any { it.quantity < 0 }) {
                                    Text(
                                        "Some items are below zero. This means more suits were sold than bought on record. Check the bills or add the missing purchase.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                    if (stock.levels.isEmpty()) item { EmptyState("No stock yet. Enter a purchase bill and the suits appear here.") }
                    items(stock.levels, key = { it.itemKey }) { level ->
                        SoftCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(level.itemName, style = MaterialTheme.typography.titleMedium)
                                    Text("Average cost ${Money.format(level.averageCostPaisa)}", style = MaterialTheme.typography.bodySmall)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        level.quantity.toString(),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (level.quantity < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(Money.format(level.valuePaisa), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    item { SectionTitle("Stock changes you made") }
                    if (s.adjustments.isEmpty()) item { EmptyState("No manual changes.") }
                    items(s.adjustments, key = { it.id }) { a ->
                        SoftCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(a.itemName, style = MaterialTheme.typography.titleSmall)
                                    Text(DateTimeFormats.date(a.date) + " - " + a.reason, style = MaterialTheme.typography.bodySmall)
                                }
                                Text((if (a.quantityDelta > 0) "+" else "") + a.quantityDelta, style = MaterialTheme.typography.titleMedium)
                                IconButton(onClick = { deleteId = a.id }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete this change") }
                            }
                        }
                    }
                    item {
                        ExportBar(vm, build = { listOf(ReportBuilders.stock(s)) }, fileName = { ReportBuilders.stock(s).fileName })
                    }
                }
                if (adjusting) {
                    AdjustDialog(s, error, onSave = { input -> vm.addAdjustment(input) { adjusting = false } }, onDismiss = { adjusting = false })
                }
                deleteId?.let { id ->
                    ConfirmDialog(
                        title = "Delete this stock change?",
                        message = "The stock goes back to what it was before this change.",
                        confirmLabel = "Delete",
                        onConfirm = {
                            deleteId = null
                            vm.deleteAdjustment(id) {}
                        },
                        onDismiss = { deleteId = null },
                    )
                }
            }
        }
    }
}

@Composable
private fun AdjustDialog(s: KhataSnapshot, error: String?, onSave: (AdjustmentInput) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var removing by rememberSaveable { mutableStateOf(false) }
    var qty by rememberSaveable { mutableStateOf("") }
    var reason by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    var local by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust stock") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                TextEntryField("Item name", name, { name = it })
                val typed = name.trim()
                if (typed.isNotEmpty()) {
                    s.knownItemNames().filter { it.contains(typed, true) && !it.equals(typed, true) }.take(3).forEach {
                        TextButton(onClick = { name = it }) { Text("Use: $it") }
                    }
                }
                ChoiceChips(listOf(false, true), removing, { if (it) "Remove suits" else "Add suits" }, { removing = it })
                OutlinedTextField(
                    value = qty,
                    onValueChange = { qty = it },
                    label = { Text("Number of suits") },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                DateButton("Date", LocalDate.ofEpochDay(day), { day = it.toEpochDay() }, Modifier.fillMaxWidth())
                TextEntryField("Reason (required)", reason, { reason = it })
                ErrorText(local ?: error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val q = ItemRules.parseQuantity(qty)
                if (q == null) {
                    local = "Enter the number of suits (a whole number)"
                    return@TextButton
                }
                if (removing) {
                    val have = s.stock().level(ItemRules.itemKey(name))?.quantity ?: 0L
                    if (q > have) {
                        local = "Only ${maxOf(have, 0L)} in stock. You cannot remove more than that."
                        return@TextButton
                    }
                }
                local = null
                onSave(AdjustmentInput(name, LocalDate.ofEpochDay(day), if (removing) -q else q, reason))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---- cash book -------------------------------------------------------------------------------

@Composable
fun CashBookScreen(vm: KhataViewModel, back: () -> Unit) {
    val filter = rememberFilterState(RangePreset.TODAY)
    ScreenScaffold(title = "Cash book", onBack = back) { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            SnapshotGate(vm) { s ->
                val range = filter.range(LocalDate.now())
                val book = s.cashBook(range)
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.sm, bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { DateRangeChooser(filter) }
                    item {
                        SoftCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Text(range.describe(), style = MaterialTheme.typography.titleSmall)
                                MoneyLine("Opening cash", book.openingPaisa)
                                MoneyLine("Cash in", book.totalInPaisa)
                                MoneyLine("Cash out", book.totalOutPaisa)
                                MoneyLine("Closing cash", book.closingPaisa, bold = true)
                                Text(
                                    "Only cash is counted. Bank and other payments are kept separate. A credit sale is not cash until the customer pays.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    item {
                        if (book.byCategory.isNotEmpty()) {
                            SoftCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                    book.byCategory.forEach { (category, pair) ->
                                        if (pair.first > 0) MoneyLine(category.title, pair.first)
                                        if (pair.second > 0) MoneyLine(category.title, pair.second)
                                    }
                                }
                            }
                        }
                    }
                    if (book.lines.isEmpty()) item { EmptyState("No cash moved in this period.") }
                    items(book.lines) { line ->
                        val e = line.event
                        SoftCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(e.description, style = MaterialTheme.typography.titleSmall)
                                    Text(DateTimeFormats.date(e.date) + " - " + e.category.title, style = MaterialTheme.typography.bodySmall)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        if (e.inPaisa > 0) "+" + Money.format(e.inPaisa) else "-" + Money.format(e.outPaisa),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (e.inPaisa > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                    )
                                    Text("Balance " + Money.format(line.balancePaisa), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    item {
                        ExportBar(vm, build = { listOf(ReportBuilders.cashBook(s, range)) }, fileName = { ReportBuilders.cashBook(s, range).fileName })
                    }
                }
            }
        }
    }
}

// ---- reports ---------------------------------------------------------------------------------

@Composable
fun KhataReportsScreen(vm: KhataViewModel, back: () -> Unit) {
    var kind by rememberSaveable { mutableStateOf(ReportKind.DAILY_SALES) }
    var partyId by rememberSaveable { mutableStateOf<String?>(null) }
    val filter = rememberFilterState(RangePreset.MONTH)
    ScreenScaffold(title = "Reports and downloads", onBack = back) { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            SnapshotGate(vm) { s ->
                val range = filter.range(LocalDate.now())
                val parties: List<Pair<String, String>>? = when (kind.party) {
                    PartyKind.SUPPLIER -> s.suppliers.map { it.id to it.name }
                    PartyKind.CUSTOMER -> s.customers.map { it.id to it.name }
                    null -> null
                }
                val party = if (parties != null && parties.any { it.first == partyId }) partyId else null
                val result = runCatching { ReportBuilders.build(kind, s, range, party) }
                val table = result.getOrNull()
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DropdownField("Report", kind.title, ReportKind.entries, { it.title }, { kind = it; partyId = null })
                    if (parties != null) {
                        val options = (if (kind.partyRequired) emptyList<Pair<String?, String>>() else listOf<Pair<String?, String>>(null to "All")) + parties
                        DropdownField(
                            if (kind.party == PartyKind.SUPPLIER) "Supplier" else "Customer",
                            options.firstOrNull { it.first == party }?.second.orEmpty(),
                            options, { it.second }, { partyId = it.first },
                        )
                    }
                    if (kind != ReportKind.STOCK) DateRangeChooser(filter)

                    if (table == null) {
                        Text(result.exceptionOrNull()?.message ?: "Choose the options above.", color = MaterialTheme.colorScheme.error)
                    } else {
                        SoftCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Text(table.title, style = MaterialTheme.typography.titleMedium)
                                if (table.subtitle.isNotBlank()) Text(table.subtitle, style = MaterialTheme.typography.bodySmall)
                                table.headerLines.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                                Text(table.columns.joinToString("  |  "), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                table.rows.take(25).forEach { row ->
                                    Text(row.joinToString("  |  ") { it.text }, style = MaterialTheme.typography.bodySmall)
                                }
                                if (table.rows.size > 25) Text("... and ${table.rows.size - 25} more rows in the file", style = MaterialTheme.typography.bodySmall)
                                if (table.rows.isEmpty()) Text("Nothing found for these dates.", style = MaterialTheme.typography.bodySmall)
                                table.totals?.let { totals ->
                                    Text(totals.joinToString("  |  ") { it.text }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        ExportBar(vm, build = { listOf(ReportBuilders.build(kind, s, range, party)) }, fileName = { ReportBuilders.build(kind, s, range, party).fileName })
                    }

                    SectionTitle("Everything in one file")
                    Text(
                        "All purchases, supplier ledgers, payments, sales, customers, expenses, stock and the cash book, each on its own sheet, for the dates chosen above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ExportBar(
                        vm,
                        build = { ReportBuilders.everything(s, range) },
                        fileName = { "Talha_Khata_All_Records_" + ReportBuilders.periodLabel(range) },
                        formats = listOf(ExportFormat.EXCEL, ExportFormat.CSV),
                    )
                }
            }
        }
    }
}

// ---- search ----------------------------------------------------------------------------------

private data class Hit(val title: String, val detail: String, val route: String)

private fun searchAll(s: KhataSnapshot, raw: String): List<Hit> {
    val q = raw.trim()
    if (q.isEmpty()) return emptyList()
    val digits = q.replace(",", "")
    fun has(text: String) = text.contains(q, ignoreCase = true)
    fun amount(paisa: Long) = Money.format(paisa).replace(",", "").contains(digits)
    val hits = ArrayList<Hit>()
    for (x in s.suppliers) if (has(x.name) || has(x.phone) || has(x.address)) {
        hits.add(Hit("Supplier: ${x.name}", "You owe " + Money.format(s.supplierBalance(x.id)), KhataRoutes.supplier(x.id)))
    }
    for (x in s.customers) if (has(x.name) || has(x.phone)) {
        hits.add(Hit("Customer: ${x.name}", "Owes you " + Money.format(s.customerBalance(x.id)), KhataRoutes.customer(x.id)))
    }
    for (b in s.bills) {
        val items = s.itemsOfBill(b.id).joinToString(", ") { it.name }
        val supplier = s.supplier(b.supplierId)?.name.orEmpty()
        val date = DateTimeFormats.date(b.date)
        if (has(b.billNumber) || has(b.notes) || has(supplier) || has(items) || has(date) || amount(b.totalPaisa)) {
            hits.add(Hit("Bill: $supplier ${b.billNumber}".trim(), "$date - ${Money.format(b.totalPaisa)} - $items", KhataRoutes.purchase(b.id)))
        }
    }
    for (x in s.sales) {
        val items = s.itemsOfSale(x.id).joinToString(", ") { it.name }
        val who = x.customerName.ifBlank { s.customer(x.customerId)?.name.orEmpty() }
        val date = DateTimeFormats.date(x.date)
        if (has(who) || has(x.notes) || has(items) || has(date) || amount(x.totalPaisa)) {
            hits.add(Hit("Sale: ${who.ifBlank { "Walk-in" }}", "$date - ${Money.format(x.totalPaisa)} - $items", KhataRoutes.sale(x.id)))
        }
    }
    for (p in s.supplierPayments) {
        val who = s.supplier(p.supplierId)?.name.orEmpty()
        val date = DateTimeFormats.date(p.date)
        if (has(who) || has(p.note) || has(date) || amount(p.amountPaisa)) {
            hits.add(Hit("Payment to $who", "$date - ${Money.format(p.amountPaisa)}", KhataRoutes.spayEdit(p.id)))
        }
    }
    for (p in s.customerPayments) {
        val who = s.customer(p.customerId)?.name.orEmpty()
        val date = DateTimeFormats.date(p.date)
        if (has(who) || has(p.note) || has(date) || amount(p.amountPaisa)) {
            hits.add(Hit("Payment from $who", "$date - ${Money.format(p.amountPaisa)}", KhataRoutes.cpayEdit(p.id)))
        }
    }
    for (level in s.stock().levels) if (has(level.itemName)) {
        hits.add(Hit("Item: ${level.itemName}", "In stock: ${level.quantity}", KhataRoutes.STOCK))
    }
    return hits.take(100)
}

@Composable
fun KhataSearchScreen(vm: KhataViewModel, go: (String) -> Unit, back: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    ScreenScaffold(title = "Search", onBack = back) { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            SnapshotGate(vm) { s ->
                val hits = searchAll(s, query)
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.sm, bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { TextEntryField("Supplier, customer, item, bill number, date or amount", query, { query = it }) }
                    if (query.isBlank()) item { EmptyState("Type to search suppliers, customers, items, bills, sales, payments and dates.") }
                    else if (hits.isEmpty()) item { EmptyState("Nothing found.") }
                    items(hits) { hit ->
                        SoftCard(Modifier.fillMaxWidth(), onClick = { go(hit.route) }) {
                            Column(Modifier.padding(Spacing.md)) {
                                Text(hit.title, style = MaterialTheme.typography.titleSmall)
                                Text(hit.detail, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                            }
                        }
                    }
                }
            }
        }
    }
}
