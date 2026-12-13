package com.talhaluxury.talhakhata.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.core.DateTimeFormats
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.domain.report.Activity
import com.talhaluxury.talhakhata.ui.components.AmountCard
import com.talhaluxury.talhakhata.ui.components.BackupReminder
import com.talhaluxury.talhakhata.ui.components.CenteredContent
import com.talhaluxury.talhakhata.ui.components.EmptyState
import com.talhaluxury.talhakhata.ui.components.IconBadge
import com.talhaluxury.talhakhata.ui.components.Legend
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.components.SectionTitle
import com.talhaluxury.talhakhata.ui.components.Slice
import com.talhaluxury.talhakhata.ui.components.SoftCard
import com.talhaluxury.talhakhata.ui.components.icon
import com.talhaluxury.talhakhata.ui.components.tint
import com.talhaluxury.talhakhata.ui.theme.EmeraldBright
import com.talhaluxury.talhakhata.ui.theme.LocalAccents
import com.talhaluxury.talhakhata.ui.theme.Navy
import com.talhaluxury.talhakhata.ui.theme.Spacing

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpen: (TradeType) -> Unit,
    onAdd: (TradeType) -> Unit,
    onCash: () -> Unit,
    onReports: () -> Unit,
    onHistory: () -> Unit,
    onDetails: (TradeType, String) -> Unit,
    onBackup: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDate()
        onPauseOrDispose { }
    }
    var hideBalance by rememberSaveable { mutableStateOf(false) }
    val summary = state.summary
    val accents = LocalAccents.current
    fun secret(paisa: Long) = if (hideBalance) "Rs ••••" else Money.format(paisa)

    ScreenScaffold(title = state.businessName.ifBlank { "Talha Khata" }) { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BackupReminder(onClick = onBackup)
                // Today's sales
                SoftCard(Modifier.fillMaxWidth(), onClick = { onOpen(TradeType.SALE) }, color = Navy) {
                    Column(
                        Modifier
                            .background(Brush.linearGradient(listOf(Navy, Color(0xFF065F46))))
                            .fillMaxWidth()
                            .padding(Spacing.lg),
                    ) {
                        Text(
                            "Today's sales · ${DateTimeFormats.date(state.date)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.75f),
                        )
                        Text(
                            Money.format(summary.salesPaisa),
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White,
                        )
                        state.salesChangePercent?.let { percent ->
                            Text(
                                "${if (percent >= 0) "▲" else "▼"} ${kotlin.math.abs(percent)}% vs yesterday",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (percent >= 0) EmeraldBright else Color(0xFFFDBA74),
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AmountCard(
                        "Market purchases", Money.format(summary.purchasesPaisa), Modifier.weight(1f),
                        TradeType.MARKET_BILL.icon, TradeType.MARKET_BILL.tint(),
                    ) { onOpen(TradeType.MARKET_BILL) }
                    AmountCard(
                        "Other expenses", Money.format(summary.expensesPaisa), Modifier.weight(1f),
                        TradeType.EXPENSE.icon, TradeType.EXPENSE.tint(),
                    ) { onOpen(TradeType.EXPENSE) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AmountCard(
                        "Cash received", Money.format(summary.cashInPaisa), Modifier.weight(1f),
                        Icons.Rounded.SouthWest, accents.moneyIn, onCash,
                    )
                    AmountCard(
                        "Cash paid", Money.format(summary.cashOutPaisa), Modifier.weight(1f),
                        Icons.Rounded.NorthEast, accents.moneyOut, onCash,
                    )
                }

                AmountCard(
                    "Net cash movement today (not profit)",
                    Money.format(summary.cashInPaisa - summary.cashOutPaisa),
                    Modifier.fillMaxWidth(),
                    onClick = onCash,
                )

                // Balance and accounts
                SoftCard(Modifier.fillMaxWidth(), onClick = onCash, color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            IconBadge(Icons.Rounded.AccountBalanceWallet, MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f)) {
                                Text("Money balance", style = MaterialTheme.typography.labelLarge)
                                Text(secret(summary.totalBalancePaisa), style = MaterialTheme.typography.titleLarge)
                            }
                            IconButton(onClick = { hideBalance = !hideBalance }) {
                                Icon(
                                    if (hideBalance) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (hideBalance) "Show balance" else "Hide balance",
                                )
                            }
                        }
                        PaymentAccount.entries.forEach { account ->
                            LabelValue(account.title, secret(summary.balances[account] ?: 0))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    TradeType.entries.forEach { type ->
                        SoftCard(Modifier.weight(1f), onClick = { onAdd(type) }) {
                            Column(
                                Modifier.fillMaxWidth().padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                            ) {
                                IconBadge(type.icon, type.tint())
                                Text(
                                    when (type) {
                                        TradeType.SALE -> "+ Sale"
                                        TradeType.MARKET_BILL -> "+ Bill"
                                        TradeType.EXPENSE -> "+ Expense"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                SectionTitle("This month", action = "Reports", onAction = onReports)
                SoftCard(Modifier.fillMaxWidth()) {
                    Legend(
                        listOf(
                            Slice("Sales", state.month.salesPaisa, accents.sales),
                            Slice("Market purchases", state.month.purchasesPaisa, accents.purchases),
                            Slice("Expenses", state.month.expensesPaisa, accents.expenses),
                        ),
                        Modifier.fillMaxWidth().padding(Spacing.md),
                    )
                }

                SectionTitle("Udhaar")
                SoftCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        LabelValue("To receive from customers", Money.format(summary.receivablePaisa))
                        LabelValue("To pay suppliers", Money.format(summary.billsPayablePaisa))
                        LabelValue("Unpaid expenses", Money.format(summary.expensesPayablePaisa))
                    }
                }

                SectionTitle("Recent transactions", action = "View all", onAction = onHistory)
                if (state.recent.isEmpty()) {
                    EmptyState("No transactions yet. Add your first sale, bill or expense.")
                } else {
                    SoftCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = Spacing.sm)) {
                            state.recent.forEach { RecentRow(it) { onDetails(it.type, it.entry.id) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabelValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun RecentRow(activity: Activity, onClick: () -> Unit) {
    val details = activity.entry.details
    SoftRow(onClick) {
        IconBadge(activity.type.icon, activity.type.tint())
        Column(Modifier.weight(1f)) {
            Text(details.description, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(
                "${activity.type.singular.replaceFirstChar { it.uppercase() }} · " +
                    "${DateTimeFormats.date(details.date)} · ${DateTimeFormats.time(details.time)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Text(Money.format(details.amountPaisa), style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun SoftRow(onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    androidx.compose.material3.Surface(onClick = onClick, color = Color.Transparent) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}
