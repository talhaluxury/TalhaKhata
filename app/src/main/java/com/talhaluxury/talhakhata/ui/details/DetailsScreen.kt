package com.talhaluxury.talhakhata.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.core.DateTimeFormats
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.data.images.ImageStore
import com.talhaluxury.talhakhata.domain.model.CashEntry
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.ui.components.CenteredContent
import com.talhaluxury.talhakhata.ui.components.ConfirmDialog
import com.talhaluxury.talhakhata.ui.components.EmptyState
import com.talhaluxury.talhakhata.ui.components.IconBadge
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.components.SectionTitle
import com.talhaluxury.talhakhata.ui.components.SoftCard
import com.talhaluxury.talhakhata.ui.components.icon
import com.talhaluxury.talhakhata.ui.components.tint
import com.talhaluxury.talhakhata.ui.theme.Spacing
import com.talhaluxury.talhakhata.ui.trade.BillImage
import com.talhaluxury.talhakhata.ui.trade.PaymentDialog

@Composable
fun DetailsScreen(
    viewModel: DetailsViewModel,
    images: ImageStore,
    onEdit: () -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf(false) }
    var paymentToDelete by remember { mutableStateOf<CashEntry?>(null) }
    val type = viewModel.type
    val entry = state.entry

    ScreenScaffold(title = "${type.singular.replaceFirstChar { it.uppercase() }} details", onBack = onBack) { padding ->
        if (entry == null) {
            if (!state.loading) EmptyState("This ${type.singular} has been deleted.", Modifier.padding(padding))
            return@ScreenScaffold
        }
        val details = entry.details
        CenteredContent(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SoftCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        IconBadge(type.icon, type.tint())
                        Text(Money.format(details.amountPaisa), style = MaterialTheme.typography.headlineMedium)
                        Field("Description", details.description)
                        Field("Date", "${DateTimeFormats.date(details.date)}, ${DateTimeFormats.time(details.time)}")
                        Field("Category", entry.categoryName)
                        val party = when (type) {
                            TradeType.SALE -> "Customer"
                            TradeType.MARKET_BILL -> "Supplier"
                            TradeType.EXPENSE -> "Paid to"
                        }
                        Field(party, entry.partyName)
                        Field("Invoice number", entry.billNumber)
                        Field("Notes", details.notes)
                        Field("Paid", Money.format(entry.paidPaisa))
                        Field(type.outstandingLabel, Money.format(entry.outstandingPaisa))
                    }
                }
                if (entry.imagePath.isNotEmpty()) BillImage(images, entry.imagePath)

                SectionTitle("Payments")
                if (state.payments.isEmpty()) EmptyState("No payment recorded.")
                state.payments.forEach { payment ->
                    SoftCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(Money.format(payment.details.amountPaisa), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${DateTimeFormats.date(payment.details.date)} · ${payment.account.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            TextButton(onClick = { paymentToDelete = payment }) { Text("Delete") }
                        }
                    }
                }
                if (entry.outstandingPaisa > 0) {
                    Button(onClick = { paying = true }, modifier = Modifier.fillMaxWidth()) { Text("Add payment") }
                }
                OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) { Text("Edit") }
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Delete ${type.singular}", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (confirmDelete && entry != null) {
        ConfirmDialog(
            title = "Delete this ${type.singular}?",
            message = "${entry.details.description}, ${Money.format(entry.details.amountPaisa)}. " +
                "Its payments are also removed from the cash book.",
            confirmLabel = "Delete",
            onConfirm = {
                confirmDelete = false
                viewModel.delete()
                onBack()
            },
            onDismiss = { confirmDelete = false },
        )
    }
    paymentToDelete?.let { payment ->
        ConfirmDialog(
            title = "Delete this payment?",
            message = "${Money.format(payment.details.amountPaisa)} becomes outstanding again.",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.deletePayment(payment.id)
                paymentToDelete = null
            },
            onDismiss = { paymentToDelete = null },
        )
    }
    if (paying && entry != null) {
        PaymentDialog(
            entry = entry,
            onConfirm = { amount, account ->
                viewModel.pay(amount, account)
                paying = false
            },
            onDismiss = { paying = false },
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
private fun Field(label: String, value: String) {
    if (value.isBlank()) return
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
