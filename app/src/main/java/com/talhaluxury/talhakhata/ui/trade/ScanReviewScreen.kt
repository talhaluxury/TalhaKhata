package com.talhaluxury.talhakhata.ui.trade

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.data.images.ImageStore
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.ui.components.AmountField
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

/** Editable review of a scanned bill. Saving needs the user's explicit confirmation. */
@Composable
fun ScanReviewScreen(viewModel: ScanReviewViewModel, images: ImageStore, onDone: () -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    LaunchedEffect(state.saved) {
        if (state.saved) onDone()
    }

    ScreenScaffold(title = "Check scanned bill", onBack = onBack) { padding ->
        if (!state.available) {
            EmptyState("This scan is no longer available. Go back and scan the bill again.", Modifier.padding(padding))
            return@ScreenScaffold
        }
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(
                    "The values below were read automatically and can be wrong. Compare each one with the bill, " +
                        "correct what is needed, then confirm.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StagedPhoto(viewModel, images)
                TotalCard(state, viewModel)

                SectionTitle("Bill details")
                TextEntryField("Shop / supplier name", state.supplier, { v -> viewModel.edit { it.copy(supplier = v) } })
                TextEntryField("Invoice number (optional)", state.billNumber, { v -> viewModel.edit { it.copy(billNumber = v) } })
                DateButton("Bill date", state.date, { v -> viewModel.edit { it.copy(date = v, dateDetected = true) } }, Modifier.fillMaxWidth())
                AmountField("Subtotal (optional)", state.subtotal, { v -> viewModel.edit { it.copy(subtotal = v) } })
                AmountField("Discount (optional)", state.discount, { v -> viewModel.edit { it.copy(discount = v) } })
                AmountField("Tax (optional)", state.tax, { v -> viewModel.edit { it.copy(tax = v) } })

                SectionTitle("Items", action = "Add item", onAction = viewModel::addItem)
                if (state.items.isEmpty()) {
                    Text(
                        "No items were read. Items are optional; the total is what is saved to your books.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.items.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            TextEntryField("Item", item.name, { v -> viewModel.editItem(item.id) { it.copy(name = v) } })
                            AmountField("Amount", item.amount, { v -> viewModel.editItem(item.id) { it.copy(amount = v) } })
                        }
                        IconButton(onClick = { viewModel.removeItem(item.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove item")
                        }
                    }
                }

                val warnings = ScanReviewViewModel.warnings(state)
                warnings.forEach { warning ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Text(warning, style = MaterialTheme.typography.bodySmall)
                    }
                }

                SectionTitle("Book it")
                DropdownField(
                    label = "Category",
                    selectedText = categories.firstOrNull { it.id == state.categoryId }?.name.orEmpty(),
                    options = categories,
                    text = { it.name },
                    onSelect = { c -> viewModel.edit { it.copy(categoryId = c.id) } },
                )
                Text("Payment", style = MaterialTheme.typography.titleSmall)
                ChoiceChips(PaymentMode.entries, state.paymentMode, { it.title }) { mode ->
                    viewModel.edit { it.copy(paymentMode = mode) }
                }
                if (state.paymentMode == PaymentMode.PART) {
                    AmountField("Amount paid", state.partAmount, { v -> viewModel.edit { it.copy(partAmount = v) } })
                }
                if (state.paymentMode != PaymentMode.CREDIT) {
                    ChoiceChips(PaymentAccount.entries, state.account, { it.title }) { account ->
                        viewModel.edit { it.copy(account = account) }
                    }
                }
                TextEntryField("Notes (optional)", state.notes, { v -> viewModel.edit { it.copy(notes = v) } }, singleLine = false)

                RecognisedText(state.rawText)

                Row(
                    Modifier.fillMaxWidth().clickable { viewModel.setConfirmed(!state.confirmed) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = state.confirmed, onCheckedChange = { viewModel.setConfirmed(it) })
                    Text(
                        "I checked the total and the other values against the bill",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(
                    onClick = { viewModel.save() },
                    enabled = state.confirmed && !state.saving,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (state.saving) "Saving…" else "Confirm and save bill") }
                Text(
                    "The bill photo is kept on this phone and can be opened from the bill's details.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    state.duplicateWarning?.let { warning ->
        ConfirmDialog(
            title = "Possible duplicate",
            message = warning,
            confirmLabel = "Save anyway",
            onConfirm = { viewModel.save(allowSimilar = true) },
            onDismiss = viewModel::dismissDuplicate,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TotalCard(state: ScanReviewState, viewModel: ScanReviewViewModel) {
    val typed = Money.parseToPaisa(state.total)
    val detected = state.detectedTotalPaisa
    val matchesDetected = detected != null && typed == detected
    val notFound = detected == null

    val accent = when {
        matchesDetected -> MaterialTheme.colorScheme.primary
        notFound && typed == null -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outline
    }
    SoftCard(
        Modifier.fillMaxWidth().border(2.dp, accent, MaterialTheme.shapes.large),
        color = if (matchesDetected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Icon(
                    if (matchesDetected) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = accent,
                )
                Text(
                    when {
                        matchesDetected -> "Detected total"
                        notFound -> "Total not found. Enter it from the bill."
                        else -> "Total changed by you"
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            AmountField("Total amount", state.total, { v -> viewModel.edit { it.copy(total = v) } })
            if (matchesDetected) {
                val source = if (state.totalLabel.isBlank()) "" else " next to \"${state.totalLabel}\""
                Text("Found$source.", style = MaterialTheme.typography.bodySmall)
                Text(
                    if (state.totalChecked) {
                        "It agrees with the subtotal, discount and tax (or items) that were read."
                    } else {
                        "It could not be cross-checked. Compare it with the printed total."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (notFound && state.suggestions.isNotEmpty()) {
                Text(
                    "Amounts that may be the total. Tap one only if it matches the bill:",
                    style = MaterialTheme.typography.bodySmall,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    state.suggestions.forEach { value ->
                        AssistChip(onClick = { viewModel.useSuggestion(value) }, label = { Text(Money.format(value)) })
                    }
                }
            }
        }
    }
}

@Composable
private fun StagedPhoto(viewModel: ScanReviewViewModel, images: ImageStore) {
    val file = viewModel.photo ?: return
    var large by rememberSaveable { mutableStateOf(false) }
    val bitmap by produceState<Bitmap?>(null, file, large) {
        value = images.loadFile(file, if (large) 2400 else 800)
    }
    val image = bitmap ?: return
    Image(
        image.asImageBitmap(),
        contentDescription = "Scanned bill, tap to enlarge",
        modifier = Modifier.fillMaxWidth().height(180.dp).clickable { large = true },
        contentScale = ContentScale.Fit,
    )
    if (large) {
        Dialog(onDismissRequest = { large = false }) {
            Image(
                image.asImageBitmap(),
                contentDescription = "Scanned bill",
                modifier = Modifier.fillMaxSize().clickable { large = false },
                contentScale = ContentScale.Fit,
            )
        }
    }
}

@Composable
private fun RecognisedText(text: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) { Text(if (open) "Hide recognised text" else "Show recognised text") }
    if (open) {
        TextCard(text.ifBlank { "(nothing)" })
    }
}

@Composable
private fun TextCard(text: String) {
    SoftCard(Modifier.fillMaxWidth()) {
        Text(text, Modifier.padding(Spacing.md), style = MaterialTheme.typography.bodySmall)
    }
}
