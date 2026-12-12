package com.talhaluxury.talhakhata.khata.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
import com.talhaluxury.talhakhata.ui.theme.Spacing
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
                    item { QuickActions(go) }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AmountCard("Total sales", Money.format(n.salesPaisa), Modifier.weight(1f))
                            AmountCard("Cash sales", Money.format(n.cashSalesPaisa), Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AmountCard("Credit sales", Money.format(n.creditSalesPaisa), Modifier.weight(1f))
                            AmountCard("Expenses", Money.format(n.expensesPaisa), Modifier.weight(1f))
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
                                val p = n.profit
                                Text(
                                    if (p.isComplete) "Profit" else "Estimated profit",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                if (p.salesPaisa == 0L) {
                                    Text("No sales in this period.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    Text(Money.format(p.netProfitPaisa), style = MaterialTheme.typography.headlineSmall)
                                    Text(
                                        "Sales minus the cost of the suits sold, minus expenses.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (!p.isComplete) {
                                        Text(
                                            "${p.uncostedUnits} sold suit(s) have no purchase cost on record, so this is only an estimate. Add the purchase bills for them.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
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

@Composable
private fun QuickActions(go: (String) -> Unit) {
    val actions = listOf(
        "Add purchase bill" to { go(KhataRoutes.purchaseNew()) },
        "Add sale" to { go(KhataRoutes.saleNew()) },
        "Add expense" to { go(Routes.form(TradeType.EXPENSE)) },
        "Supplier payment" to { go(KhataRoutes.spayNew()) },
        "Customer payment" to { go(KhataRoutes.cpayNew()) },
        "View reports" to { go(KhataRoutes.REPORTS) },
    )
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        actions.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                pair.forEach { (label, action) ->
                    Button(onClick = action, modifier = Modifier.weight(1f)) { Text(label, maxLines = 2, textAlign = TextAlign.Center) }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
