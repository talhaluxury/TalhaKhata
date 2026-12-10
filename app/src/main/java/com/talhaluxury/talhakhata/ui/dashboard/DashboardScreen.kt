package com.talhaluxury.talhakhata.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.core.DateTimeFormats
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.ui.components.AmountCard
import com.talhaluxury.talhakhata.ui.components.ScreenScaffold
import com.talhaluxury.talhakhata.ui.theme.Spacing

@Composable
fun DashboardScreen(viewModel: DashboardViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDate()
        onPauseOrDispose { }
    }
    val summary = state.summary

    ScreenScaffold(title = state.businessName.ifBlank { "Talha Khata" }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            SectionTitle("Today, ${DateTimeFormats.date(state.date)}")
            AmountCard("Sales", Money.format(summary.salesPaisa))
            AmountCard("Market purchases", Money.format(summary.purchasesPaisa))
            AmountCard("Business expenses", Money.format(summary.expensesPaisa))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AmountCard("Money in", Money.format(summary.cashInPaisa), Modifier.weight(1f))
                AmountCard("Money out", Money.format(summary.cashOutPaisa), Modifier.weight(1f))
            }

            SectionTitle("Money you have")
            AmountCard("Total balance", Money.format(summary.totalBalancePaisa))
            PaymentAccount.entries.forEach { account ->
                AmountCard(account.title, Money.format(summary.balances[account] ?: 0))
            }

            SectionTitle("Udhaar")
            AmountCard("To receive from customers", Money.format(summary.receivablePaisa))
            AmountCard("To pay suppliers", Money.format(summary.billsPayablePaisa))
            AmountCard("Unpaid expenses", Money.format(summary.expensesPayablePaisa))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        Modifier.padding(top = Spacing.sm),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}
