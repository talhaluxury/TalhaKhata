package com.talhaluxury.talhakhata.data.repository

import com.talhaluxury.talhakhata.data.local.dao.CashMovementDao
import com.talhaluxury.talhakhata.domain.model.DashboardSummary
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class DashboardRepository(
    private val sales: SalesRepository,
    private val bills: MarketBillRepository,
    private val expenses: ExpenseRepository,
    private val cash: CashMovementDao,
) {
    fun observe(date: LocalDate): Flow<DashboardSummary> {
        val activity = combine(
            sales.observeTotalOn(date),
            bills.observeTotalOn(date),
            expenses.observeTotalOn(date),
        ) { s, p, e -> DashboardSummary(salesPaisa = s, purchasesPaisa = p, expensesPaisa = e) }

        val money = combine(
            cash.observeMoneyInOn(date),
            cash.observeMoneyOutOn(date),
            cash.observeBalances(),
        ) { moneyIn, moneyOut, balances ->
            DashboardSummary(
                cashInPaisa = moneyIn,
                cashOutPaisa = moneyOut,
                balances = balances.associate { it.account to it.balancePaisa },
            )
        }

        val outstanding = combine(
            sales.observeOutstanding(),
            bills.observeOutstanding(),
            expenses.observeOutstanding(),
        ) { receivable, billsDue, expensesDue -> Triple(receivable, billsDue, expensesDue) }

        return combine(activity, money, outstanding) { a, m, o ->
            a.copy(
                cashInPaisa = m.cashInPaisa,
                cashOutPaisa = m.cashOutPaisa,
                balances = m.balances,
                receivablePaisa = o.first,
                billsPayablePaisa = o.second,
                expensesPayablePaisa = o.third,
            )
        }
    }
}
