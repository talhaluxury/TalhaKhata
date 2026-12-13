package com.talhaluxury.talhakhata.khata.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.core.DateTimeFormats
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.domain.report.DateRange
import com.talhaluxury.talhakhata.khata.data.KhataSnapshot
import com.talhaluxury.talhakhata.khata.data.PartyInput
import com.talhaluxury.talhakhata.khata.domain.ItemRowInput
import com.talhaluxury.talhakhata.khata.domain.ItemRules
import com.talhaluxury.talhakhata.khata.domain.Ledger
import com.talhaluxury.talhakhata.khata.domain.LedgerEntry
import com.talhaluxury.talhakhata.khata.domain.LedgerLine
import com.talhaluxury.talhakhata.khata.domain.PayMethod
import com.talhaluxury.talhakhata.khata.domain.RangePreset
import com.talhaluxury.talhakhata.khata.export.ExportFormat
import com.talhaluxury.talhakhata.khata.export.ReportTable
import com.talhaluxury.talhakhata.ui.components.AmountField
import com.talhaluxury.talhakhata.ui.components.ChoiceChips
import com.talhaluxury.talhakhata.ui.components.DateButton
import com.talhaluxury.talhakhata.ui.components.DropdownField
import com.talhaluxury.talhakhata.ui.components.SoftCard
import com.talhaluxury.talhakhata.ui.components.TextEntryField
import com.talhaluxury.talhakhata.ui.theme.Spacing
import java.time.LocalDate

/** Shows a spinner until the data is read, then the screen. */
@Composable
fun SnapshotGate(vm: KhataViewModel, content: @Composable (KhataSnapshot) -> Unit) {
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val s = snapshot
    if (s == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    } else {
        content(s)
    }
}

@Composable
fun ErrorText(message: String?) {
    if (message != null) Text(message, color = MaterialTheme.colorScheme.error)
}

@Composable
fun MoneyLine(label: String, paisa: Long, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(Money.format(paisa), fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
fun PayMethodChips(selected: PayMethod, onSelect: (PayMethod) -> Unit) {
    ChoiceChips(PayMethod.entries, selected, { it.title }, onSelect)
}

/** Rows of two buttons; each pair is (label, route). */
@Composable
fun ButtonGrid(items: List<Pair<String, () -> Unit>>) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        items.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                pair.forEach { (label, action) ->
                    OutlinedButton(onClick = action, modifier = Modifier.weight(1f)) { Text(label, maxLines = 2, textAlign = TextAlign.Center) }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

// ---- filters ---------------------------------------------------------------------------------

class FilterState(
    val preset: MutableState<RangePreset>,
    val startDay: MutableState<Long>,
    val endDay: MutableState<Long>,
    val query: MutableState<String>,
    val partyId: MutableState<String?>,
    val method: MutableState<PayMethod?>,
    val minText: MutableState<String>,
    val maxText: MutableState<String>,
) {
    fun range(today: LocalDate): DateRange? = preset.value.range(
        today,
        DateRange(LocalDate.ofEpochDay(startDay.value), LocalDate.ofEpochDay(endDay.value)),
    )

    fun minPaisa(): Long? = Money.parseToPaisa(minText.value)
    fun maxPaisa(): Long? = Money.parseToPaisa(maxText.value)
    fun amountOk(paisa: Long): Boolean {
        val min = minPaisa()
        val max = maxPaisa()
        return (min == null || paisa >= min) && (max == null || paisa <= max)
    }

    fun matches(text: String): Boolean = query.value.isBlank() || text.contains(query.value.trim(), ignoreCase = true)
}

@Composable
fun rememberFilterState(initial: RangePreset = RangePreset.ALL): FilterState {
    val today = LocalDate.now().toEpochDay()
    return FilterState(
        rememberSaveable { mutableStateOf(initial) },
        rememberSaveable { mutableStateOf(today) },
        rememberSaveable { mutableStateOf(today) },
        rememberSaveable { mutableStateOf("") },
        rememberSaveable { mutableStateOf<String?>(null) },
        rememberSaveable { mutableStateOf<PayMethod?>(null) },
        rememberSaveable { mutableStateOf("") },
        rememberSaveable { mutableStateOf("") },
    )
}

@Composable
fun DateRangeChooser(filter: FilterState, presets: List<RangePreset> = RangePreset.entries) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        ChoiceChips(presets, filter.preset.value, { it.title }, { filter.preset.value = it })
        if (filter.preset.value == RangePreset.CUSTOM) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DateButton("From", LocalDate.ofEpochDay(filter.startDay.value), { filter.startDay.value = it.toEpochDay() }, Modifier.weight(1f))
                DateButton("To", LocalDate.ofEpochDay(filter.endDay.value), { filter.endDay.value = it.toEpochDay() }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun FilterBar(
    filter: FilterState,
    parties: List<Pair<String, String>>? = null,
    partyLabel: String = "Party",
    showMethod: Boolean = false,
) {
    var more by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        DateRangeChooser(filter)
        TextEntryField("Search", filter.query.value, { filter.query.value = it })
        TextButton(onClick = { more = !more }) { Text(if (more) "Fewer filters" else "More filters (amount, name, method)") }
        if (more) {
            if (parties != null) {
                val options = listOf<Pair<String?, String>>(null to "All") + parties
                DropdownField(
                    partyLabel,
                    options.firstOrNull { it.first == filter.partyId.value }?.second ?: "All",
                    options, { it.second }, { filter.partyId.value = it.first },
                )
            }
            if (showMethod) {
                ChoiceChips(listOf<PayMethod?>(null) + PayMethod.entries, filter.method.value, { it?.title ?: "Any method" }, { filter.method.value = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AmountField("Smallest amount", filter.minText.value, { filter.minText.value = it }, Modifier.weight(1f))
                AmountField("Largest amount", filter.maxText.value, { filter.maxText.value = it }, Modifier.weight(1f))
            }
        }
    }
}

// ---- item rows -------------------------------------------------------------------------------

val ItemRowsSaver = listSaver<List<ItemRowInput>, String>(
    save = { rows -> rows.flatMap { listOf(it.name, it.quantity, it.rate, it.profit) } },
    restore = { flat -> flat.chunked(4).map { ItemRowInput(it[0], it[1], it[2], it[3]) } },
)

@Composable
fun rememberItemRows(initial: List<ItemRowInput> = listOf(ItemRowInput())): MutableState<List<ItemRowInput>> =
    rememberSaveable(stateSaver = ItemRowsSaver) { mutableStateOf(initial) }

/** Item name, quantity, rate and an automatic total, with a plus button for more rows. */
@Composable
fun ItemRowsEditor(
    rows: List<ItemRowInput>,
    onChange: (List<ItemRowInput>) -> Unit,
    rateLabel: String,
    knownNames: List<String>,
    profitLabel: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        rows.forEachIndexed { index, row ->
            SoftCard {
                Column(Modifier.padding(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Item ${index + 1}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        if (rows.size > 1) {
                            IconButton(onClick = { onChange(rows.filterIndexed { i, _ -> i != index }) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove item ${index + 1}")
                            }
                        }
                    }
                    TextEntryField("Item name", row.name, { v -> onChange(rows.mapIndexed { i, r -> if (i == index) r.copy(name = v) else r }) })
                    val typed = row.name.trim()
                    if (typed.isNotEmpty()) {
                        val matches = knownNames.filter {
                            it.contains(typed, ignoreCase = true) && !it.equals(typed, ignoreCase = true)
                        }.take(3)
                        matches.forEach { name ->
                            TextButton(onClick = { onChange(rows.mapIndexed { i, r -> if (i == index) r.copy(name = name) else r }) }) {
                                Text("Use: $name")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        OutlinedTextField(
                            value = row.quantity,
                            onValueChange = { v -> onChange(rows.mapIndexed { i, r -> if (i == index) r.copy(quantity = v) else r }) },
                            label = { Text("Quantity (suits)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        AmountField(rateLabel, row.rate, { v -> onChange(rows.mapIndexed { i, r -> if (i == index) r.copy(rate = v) else r }) }, Modifier.weight(1f))
                    }
                    if (profitLabel != null) {
                        AmountField(profitLabel, row.profit, { v -> onChange(rows.mapIndexed { i, r -> if (i == index) r.copy(profit = v) else r }) }, Modifier.fillMaxWidth())
                    }
                    val total = ItemRules.rowTotal(row)
                    Text(
                        "Total: " + (total?.let { Money.format(it) } ?: "-"),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
        OutlinedButton(onClick = { onChange(rows + ItemRowInput()) }, modifier = Modifier.fillMaxWidth()) { Text("+ Add another item") }
        val sum = rows.sumOf { ItemRules.rowTotal(it) ?: 0L }
        MoneyLine("Bill total", sum, bold = true)
        if (profitLabel != null) {
            MoneyLine("Your profit on this sale", rows.sumOf { ItemRules.rowProfit(it) ?: 0L }, bold = true)
        }
    }
}

// ---- ledger ----------------------------------------------------------------------------------

fun LazyListScope.ledgerItems(
    ledger: Ledger,
    increaseTitle: String,
    decreaseTitle: String,
    onEntry: (LedgerEntry) -> Unit,
) {
    item {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            val style = MaterialTheme.typography.labelSmall
            Text("Date", Modifier.weight(1.1f), style = style, fontWeight = FontWeight.Bold)
            Text("Details", Modifier.weight(1.9f), style = style, fontWeight = FontWeight.Bold)
            Text(increaseTitle, Modifier.weight(1.3f), style = style, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
            Text(decreaseTitle, Modifier.weight(1.3f), style = style, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
            Text("Balance", Modifier.weight(1.4f), style = style, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
        }
        HorizontalDivider()
    }
    item {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Text("", Modifier.weight(1.1f))
            Text("Opening balance", Modifier.weight(4.5f), style = MaterialTheme.typography.bodySmall)
            Text(Money.format(ledger.openingPaisa), Modifier.weight(1.4f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End)
        }
    }
    items(ledger.lines) { line -> LedgerRow(line, onEntry) }
    item {
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            val style = MaterialTheme.typography.bodySmall
            Text("Total", Modifier.weight(3.0f), style = style, fontWeight = FontWeight.Bold)
            Text(Money.format(ledger.totalIncreasePaisa), Modifier.weight(1.3f), style = style, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
            Text(Money.format(ledger.totalDecreasePaisa), Modifier.weight(1.3f), style = style, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
            Text(Money.format(ledger.closingPaisa), Modifier.weight(1.4f), style = style, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
        }
    }
}

@Composable
private fun LedgerRow(line: LedgerLine, onEntry: (LedgerEntry) -> Unit) {
    val e = line.entry
    val style = MaterialTheme.typography.bodySmall
    Column {
        Row(Modifier.fillMaxWidth().clickable { onEntry(e) }.padding(vertical = 6.dp)) {
            Text(DateTimeFormats.date(e.date), Modifier.weight(1.1f), style = style)
            Text(e.reference + "\n" + e.details, Modifier.weight(1.9f), style = style)
            Text(if (e.increasePaisa > 0) Money.format(e.increasePaisa) else "", Modifier.weight(1.3f), style = style, textAlign = TextAlign.End)
            Text(if (e.decreasePaisa > 0) Money.format(e.decreasePaisa) else "", Modifier.weight(1.3f), style = style, textAlign = TextAlign.End)
            Text(Money.format(line.balancePaisa), Modifier.weight(1.4f), style = style, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

// ---- party dialog ----------------------------------------------------------------------------

@Composable
fun PartyDialog(
    title: String,
    isSupplier: Boolean,
    initial: PartyInput?,
    error: String?,
    onSave: (PartyInput) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(initial?.phone.orEmpty()) }
    var address by rememberSaveable { mutableStateOf(initial?.address.orEmpty()) }
    var opening by rememberSaveable { mutableStateOf(initial?.let { if (it.openingPaisa == 0L) "" else Money.toInput(it.openingPaisa) }.orEmpty()) }
    var notes by rememberSaveable { mutableStateOf(initial?.notes.orEmpty()) }
    var local by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                TextEntryField(if (isSupplier) "Supplier name" else "Customer name", name, { name = it })
                TextEntryField("Phone (optional)", phone, { phone = it })
                if (isSupplier) TextEntryField("Address (optional)", address, { address = it })
                AmountField("Opening balance (optional)", opening, { opening = it })
                Text(
                    if (isSupplier) "What you already owed this supplier before using the app." else "What this customer already owed you before using the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextEntryField("Notes (optional)", notes, { notes = it }, singleLine = false)
                ErrorText(local ?: error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val paisa = if (opening.isBlank()) 0L else Money.parseToPaisa(opening)
                if (paisa == null) {
                    local = "The opening balance is not a valid amount"
                } else {
                    local = null
                    onSave(PartyInput(name, phone, address, paisa, notes))
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---- export ----------------------------------------------------------------------------------

/**
 * Choose PDF / Excel / CSV, pick where to save, and then open, share or print the file.
 * The success message is only shown after the file was really written.
 */
@Composable
fun ExportBar(
    vm: KhataViewModel,
    build: () -> List<ReportTable>,
    fileName: () -> String,
    formats: List<ExportFormat> = ExportFormat.entries,
) {
    var format by rememberSaveable { mutableStateOf(formats.first()) }
    var pending by remember { mutableStateOf<Pair<List<ReportTable>, String>?>(null) }
    var actionNote by remember { mutableStateOf<String?>(null) }
    val saved by vm.savedFile.collectAsStateWithLifecycle()
    val note by vm.exportNote.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) { vm.clearExport() }

    fun finish(uri: Uri?, chosen: ExportFormat) {
        val p = pending
        pending = null
        if (uri != null && p != null) vm.export(uri, chosen, p.first, p.second)
    }

    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.PDF.mime)) { finish(it, ExportFormat.PDF) }
    val excel = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.EXCEL.mime)) { finish(it, ExportFormat.EXCEL) }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.CSV.mime)) { finish(it, ExportFormat.CSV) }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text("Download", style = MaterialTheme.typography.titleSmall)
        ChoiceChips(formats, format, { it.title }, { format = it })
        Button(
            onClick = {
                try {
                    val tables = build()
                    val name = fileName() + "." + format.extension
                    pending = tables to name
                    actionNote = null
                    when (format) {
                        ExportFormat.PDF -> pdf.launch(name)
                        ExportFormat.EXCEL -> excel.launch(name)
                        ExportFormat.CSV -> csv.launch(name)
                    }
                } catch (e: IllegalArgumentException) {
                    vm.setExportNote(e.message ?: "Please check your choices")
                } catch (e: Exception) {
                    vm.setExportNote("The file could not be prepared: " + (e.message ?: "unknown problem"))
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Save ${format.title} file") }

        note?.let {
            Text(it, color = if (saved != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        }
        saved?.let { file ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedButton(onClick = { actionNote = vm.open(file) }, modifier = Modifier.weight(1f)) { Text("Open") }
                OutlinedButton(onClick = { actionNote = vm.share(file) }, modifier = Modifier.weight(1f)) { Text("Share") }
                if (file.format == ExportFormat.PDF) {
                    OutlinedButton(onClick = { actionNote = vm.print(file, context) }, modifier = Modifier.weight(1f)) { Text("Print") }
                }
            }
        }
        ErrorText(actionNote)
    }
}
