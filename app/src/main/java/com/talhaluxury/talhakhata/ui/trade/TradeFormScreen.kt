package com.talhaluxury.talhakhata.ui.trade

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.data.images.ImageStore
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.ui.components.AmountField
import com.talhaluxury.talhakhata.ui.components.CenteredContent
import com.talhaluxury.talhakhata.ui.components.IconBadge
import com.talhaluxury.talhakhata.ui.components.icon
import com.talhaluxury.talhakhata.ui.components.tint
import com.talhaluxury.talhakhata.ui.components.ChoiceChips
import com.talhaluxury.talhakhata.ui.components.ConfirmDialog
import com.talhaluxury.talhakhata.ui.components.DateTimeFields
import com.talhaluxury.talhakhata.ui.components.DropdownField
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.components.TextEntryField
import com.talhaluxury.talhakhata.ui.theme.Spacing

@Composable
fun TradeFormScreen(viewModel: TradeFormViewModel, images: ImageStore, onDone: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val type = viewModel.type

    LaunchedEffect(state.saved) {
        if (state.saved) onDone()
    }

    ScreenScaffold(title = "${if (viewModel.isEditing) "Edit" else "New"} ${type.singular}", onBack = onDone) { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier.fillMaxSize().imePadding()
                    .verticalScroll(rememberScrollState()).padding(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    IconBadge(type.icon, type.tint())
                }
                AmountField("Total amount", state.amount, { v -> viewModel.edit { it.copy(amount = v) } })
                DateTimeFields(
                    date = state.date,
                    time = state.time,
                    onDate = { v -> viewModel.edit { it.copy(date = v) } },
                    onTime = { v -> viewModel.edit { it.copy(time = v) } },
                )
                TextEntryField("Description", state.description, { v -> viewModel.edit { it.copy(description = v) } })
                DropdownField(
                    label = "Category",
                    selectedText = categories.firstOrNull { it.id == state.categoryId }?.name ?: state.categoryName,
                    options = categories,
                    text = { it.name },
                    onSelect = { c -> viewModel.edit { it.copy(categoryId = c.id) } },
                )
                TextEntryField(type.partyLabel, state.partyName, { v -> viewModel.edit { it.copy(partyName = v) } })
                if (type == TradeType.MARKET_BILL) {
                    TextEntryField("Bill number (optional)", state.billNumber, { v -> viewModel.edit { it.copy(billNumber = v) } })
                }

                Text("Payment", style = MaterialTheme.typography.titleSmall)
                if (state.paymentCount > 1) {
                    Text(
                        "${Money.format(state.paidSoFarPaisa)} was paid in ${state.paymentCount} parts. " +
                            "To change a part, delete it on the details screen and add it again.",
                    )
                } else {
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
                    if (viewModel.isEditing) {
                        Text(
                            "Saving also updates the cash book to match this choice.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                if (type == TradeType.MARKET_BILL) {
                    BillPhotoField(images, state.imageName, viewModel::attachPhoto, viewModel::removePhoto)
                }

                TextEntryField("Notes (optional)", state.notes, { v -> viewModel.edit { it.copy(notes = v) } }, singleLine = false)
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = { viewModel.save() }, enabled = !state.saving && !state.loading, modifier = Modifier.fillMaxWidth()) {
                    Text("Save ${type.singular}")
                }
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
