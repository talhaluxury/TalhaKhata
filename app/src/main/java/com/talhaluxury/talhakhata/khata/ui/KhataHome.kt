package com.talhaluxury.talhakhata.khata.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.khata.domain.RangePreset
import com.talhaluxury.talhakhata.khata.domain.describe
import com.talhaluxury.talhakhata.ui.components.AmountCard
import com.talhaluxury.talhakhata.ui.components.CenteredContent
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.components.SectionTitle
import com.talhaluxury.talhakhata.ui.components.SoftCard
import com.talhaluxury.talhakhata.ui.navigation.Routes
import com.talhaluxury.talhakhata.ui.components.BackupReminder
import com.talhaluxury.talhakhata.ui.theme.Emerald
import com.talhaluxury.talhakhata.ui.theme.Spacing
import com.talhaluxury.talhakhata.ui.theme.TileBlue
import com.talhaluxury.talhakhata.ui.theme.TileGreen
import com.talhaluxury.talhakhata.ui.theme.TileNavy
import com.talhaluxury.talhakhata.ui.theme.TileOrange
import com.talhaluxury.talhakhata.ui.theme.TilePurple
import com.talhaluxury.talhakhata.ui.theme.TileTeal
import java.time.LocalDate

/** The business dashboard: today's figures, quick buttons, and the way into every Khata screen. */
@Composable
fun KhataHomeScreen(vm: KhataViewModel, go: (String) -> Unit) {
    val filter = rememberFilterState(RangePreset.TODAY)
    ScreenScaffold(title = "Business dashboard") { padding ->
        CenteredContent(Modifier.fillMaxSize().padding(padding)) {
            SnapshotGate(vm) { s ->
                val today = LocalDate.now()
                val range = filter.range(today)
                val n = s.dashboard(range, today)
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.sm, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            DateRangeChooser(
                                filter,
                                listOf(RangePreset.TODAY, RangePreset.YESTERDAY, RangePreset.WEEK, RangePreset.MONTH, RangePreset.CUSTOM),
                            )
                            Text(range.describe(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    item { BackupReminder(onClick = { go(Routes.SETTINGS) }) }
                    item {
                        SoftCard(Modifier.fillMaxWidth(), onClick = { go(KhataRoutes.SUPPLIERS) }, color = Emerald) {
                            Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Total outstanding (suppliers)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White.copy(alpha = 0.85f),
                                    )
                                    Text(
                                        Money.format(n.supplierOutstandingPaisa),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = Color.White,
                                    )
                                    if (n.supplierOutstandingPaisa > 0L) {
                                        Text(
                                            com.talhaluxury.talhakhata.core.NumberWords.ofPaisa(n.supplierOutstandingPaisa),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.85f),
                                        )
                                    }
                                }
                                Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
                            }
                        }
                    }
                    item { QuickActions(go) }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AmountCard("Total sales", Money.format(n.salesPaisa), Modifier.weight(1f), icon = Icons.Rounded.ShoppingCart, tint = TileGreen)
                            AmountCard("Cash sales", Money.format(n.cashSalesPaisa), Modifier.weight(1f), icon = Icons.Rounded.Payments, tint = TileBlue)
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AmountCard("Credit sales", Money.format(n.creditSalesPaisa), Modifier.weight(1f), icon = Icons.Rounded.Sell, tint = TilePurple)
                            AmountCard("Expenses", Money.format(n.expensesPaisa), Modifier.weight(1f), icon = Icons.Rounded.AccountBalanceWallet, tint = TileOrange)
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AmountCard("Cash received", Money.format(n.cashInPaisa), Modifier.weight(1f))
                            AmountCard("Cash paid", Money.format(n.cashOutPaisa), Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AmountCard("You owe suppliers", Money.format(n.supplierOutstandingPaisa), Modifier.weight(1f), onClick = { go(KhataRoutes.SUPPLIERS) })
                            AmountCard("Customers owe you", Money.format(n.customerOutstandingPaisa), Modifier.weight(1f), onClick = { go(KhataRoutes.CUSTOMERS) })
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AmountCard("Suits in stock", n.stockQuantity.toString(), Modifier.weight(1f), onClick = { go(KhataRoutes.STOCK) })
                            AmountCard("Suits sold", n.soldQuantity.toString(), Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AmountCard("This month's sales", Money.format(n.monthSalesPaisa), Modifier.weight(1f))
                            AmountCard("This month's expenses", Money.format(n.monthExpensesPaisa), Modifier.weight(1f))
                        }
                    }
                    item {
                        SoftCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Text("Your profit", style = MaterialTheme.typography.titleSmall)
                                if (n.salesPaisa == 0L) {
                                    Text("No sales in this period.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    Text(Money.format(n.enteredProfitPaisa - n.expensesPaisa), style = MaterialTheme.typography.headlineSmall)
                                    Text(
                                        "Profit you typed on the sales (" + Money.format(n.enteredProfitPaisa) + ") minus expenses (" + Money.format(n.expensesPaisa) + ").",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    item { SectionTitle("Open") }
                    item {
                        ButtonGrid(
                            listOf(
                                "Suppliers" to { go(KhataRoutes.SUPPLIERS) },
                                "Customers" to { go(KhataRoutes.CUSTOMERS) },
                                "Purchase bills" to { go(KhataRoutes.PURCHASES) },
                                "Sales history" to { go(KhataRoutes.SALES) },
                                "Supplier payments" to { go(KhataRoutes.SUPPLIER_PAYMENTS) },
                                "Customer payments" to { go(KhataRoutes.CUSTOMER_PAYMENTS) },
                                "Stock" to { go(KhataRoutes.STOCK) },
                                "Cash book" to { go(KhataRoutes.CASHBOOK) },
                                "Expenses" to { go(Routes.list(TradeType.EXPENSE)) },
                                "Search everything" to { go(KhataRoutes.SEARCH) },
                                "Quick sales (simple)" to { go(Routes.list(TradeType.SALE)) },
                                "Market bills (simple)" to { go(Routes.list(TradeType.MARKET_BILL)) },
                            ),
                        )
                    }
                }
            }
        }
    }
}

private data class QuickAction(val label: String, val icon: ImageVector, val tint: Color, val onClick: () -> Unit)

@Composable
private fun QuickActions(go: (String) -> Unit) {
    val actions = listOf(
        QuickAction("Add purchase", Icons.Rounded.ShoppingBag, TileGreen) { go(KhataRoutes.purchaseNew()) },
        QuickAction("Add sale", Icons.Rounded.ShoppingCart, TileBlue) { go(KhataRoutes.saleNew()) },
        QuickAction("Add expense", Icons.Rounded.AccountBalanceWallet, TileOrange) { go(Routes.form(TradeType.EXPENSE)) },
        QuickAction("Supplier payment", Icons.Rounded.Payments, TilePurple) { go(KhataRoutes.spayNew()) },
        QuickAction("Customer payment", Icons.Rounded.Groups, TileTeal) { go(KhataRoutes.cpayNew()) },
        QuickAction("Reports", Icons.Rounded.BarChart, TileNavy) { go(KhataRoutes.REPORTS) },
    )
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text("Quick actions", style = MaterialTheme.typography.titleMedium)
        actions.chunked(3).forEach { rowActions ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                rowActions.forEach { action ->
                    SoftCard(
                        Modifier.weight(1f),
                        onClick = action.onClick,
                        color = action.tint.copy(alpha = 0.12f).compositeOver(MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = Spacing.md, horizontal = Spacing.xs),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(action.icon, contentDescription = null, tint = action.tint, modifier = Modifier.size(28.dp))
                            Text(action.label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}
