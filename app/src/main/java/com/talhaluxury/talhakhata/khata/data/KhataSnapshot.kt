package com.talhaluxury.talhakhata.khata.data

import com.talhaluxury.talhakhata.data.local.dao.CashRow
import com.talhaluxury.talhakhata.data.local.dao.TradeRow
import com.talhaluxury.talhakhata.domain.model.CashDirection
import com.talhaluxury.talhakhata.domain.model.CashKind
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.domain.report.DateRange
import com.talhaluxury.talhakhata.khata.domain.CashBook
import com.talhaluxury.talhakhata.khata.domain.CashBookBuilder
import com.talhaluxury.talhakhata.khata.domain.CashCategory
import com.talhaluxury.talhakhata.khata.domain.CashEvent
import com.talhaluxury.talhakhata.khata.domain.ItemRules
import com.talhaluxury.talhakhata.khata.domain.Ledger
import com.talhaluxury.talhakhata.khata.domain.LedgerBuilder
import com.talhaluxury.talhakhata.khata.domain.LedgerEntry
import com.talhaluxury.talhakhata.khata.domain.LedgerKind
import com.talhaluxury.talhakhata.khata.domain.PayMethod
import com.talhaluxury.talhakhata.khata.domain.ProfitLoss
import com.talhaluxury.talhakhata.khata.domain.SaleType
import com.talhaluxury.talhakhata.khata.domain.StockEngine
import com.talhaluxury.talhakhata.khata.domain.StockEvent
import com.talhaluxury.talhakhata.khata.domain.StockEventKind
import com.talhaluxury.talhakhata.khata.domain.StockResult
import com.talhaluxury.talhakhata.khata.domain.includes
import java.time.LocalDate

/** Everything the Khata screens need, read from the database in one go. All figures are derived from it. */
data class KhataSnapshot(
    val businessName: String = "",
    val suppliers: List<SupplierEntity> = emptyList(),
    val bills: List<PurchaseBillEntity> = emptyList(),
    val billItems: List<PurchaseItemEntity> = emptyList(),
    val supplierPayments: List<SupplierPaymentEntity> = emptyList(),
    val customers: List<CustomerEntity> = emptyList(),
    val sales: List<SaleEntity> = emptyList(),
    val saleItems: List<SaleItemEntity> = emptyList(),
    val customerPayments: List<CustomerPaymentEntity> = emptyList(),
    val adjustments: List<StockAdjustmentEntity> = emptyList(),
    /** The expenses already kept by the app (Settings > Expenses). */
    val expenses: List<TradeRow> = emptyList(),
    val cashMovements: List<CashRow> = emptyList(),
) {
    fun supplier(id: String?): SupplierEntity? = suppliers.firstOrNull { it.id == id }
    fun customer(id: String?): CustomerEntity? = customers.firstOrNull { it.id == id }
    fun itemsOfBill(billId: String): List<PurchaseItemEntity> = billItems.filter { it.billId == billId }.sortedBy { it.position }
    fun itemsOfSale(saleId: String): List<SaleItemEntity> = saleItems.filter { it.saleId == saleId }.sortedBy { it.position }

    // ---- ledgers ----

    fun supplierLedger(supplierId: String): Ledger {
        val supplier = supplier(supplierId)
        val entries = ArrayList<LedgerEntry>()
        for (b in bills.filter { it.supplierId == supplierId }) {
            val ref = b.billNumber.ifBlank { "Bill" }
            entries.add(
                LedgerEntry(b.date, b.createdAt * 2, ref, "New purchase bill", b.totalPaisa, 0, LedgerKind.BILL, b.id),
            )
            if (b.paidPaisa > 0) {
                entries.add(
                    LedgerEntry(
                        b.date, b.createdAt * 2 + 1, ref, "Paid with bill (${b.payMethod.title})",
                        0, b.paidPaisa, LedgerKind.PAID_WITH_BILL, b.id,
                    ),
                )
            }
        }
        for (p in supplierPayments.filter { it.supplierId == supplierId }) {
            val details = "Payment (${p.method.title})" + if (p.note.isBlank()) "" else " - ${p.note}"
            entries.add(LedgerEntry(p.date, p.createdAt * 2, "Payment", details, 0, p.amountPaisa, LedgerKind.PAYMENT, p.id))
        }
        return LedgerBuilder.build(supplier?.openingPaisa ?: 0, entries)
    }

    fun customerLedger(customerId: String): Ledger {
        val customer = customer(customerId)
        val entries = ArrayList<LedgerEntry>()
        // Cash sales never touch a customer's credit; only credit sales and payments do.
        for (s in sales.filter { it.customerId == customerId && it.saleType == SaleType.CREDIT }) {
            entries.add(LedgerEntry(s.date, s.createdAt * 2, "Sale", "Credit sale", s.totalPaisa, 0, LedgerKind.SALE, s.id))
            if (s.receivedPaisa > 0) {
                entries.add(
                    LedgerEntry(
                        s.date, s.createdAt * 2 + 1, "Sale", "Received at sale (${s.receivedMethod.title})",
                        0, s.receivedPaisa, LedgerKind.RECEIVED_WITH_SALE, s.id,
                    ),
                )
            }
        }
        for (p in customerPayments.filter { it.customerId == customerId }) {
            val details = "Payment received (${p.method.title})" + if (p.note.isBlank()) "" else " - ${p.note}"
            entries.add(LedgerEntry(p.date, p.createdAt * 2, "Payment", details, 0, p.amountPaisa, LedgerKind.CUSTOMER_PAYMENT, p.id))
        }
        return LedgerBuilder.build(customer?.openingPaisa ?: 0, entries)
    }

    fun supplierBalance(id: String): Long = supplierLedger(id).closingPaisa
    fun customerBalance(id: String): Long = customerLedger(id).closingPaisa
    fun totalSupplierBalance(): Long = suppliers.sumOf { supplierBalance(it.id) }
    fun totalCustomerBalance(): Long = customers.sumOf { customerBalance(it.id) }

    // ---- stock ----

    fun stockEvents(excludeSaleId: String? = null, excludeBillId: String? = null): List<StockEvent> {
        val billById = bills.associateBy { it.id }
        val saleById = sales.associateBy { it.id }
        val events = ArrayList<StockEvent>()
        for (item in billItems) {
            if (item.billId == excludeBillId) continue
            val bill = billById[item.billId] ?: continue
            events.add(
                StockEvent(
                    item.id, ItemRules.itemKey(item.name), item.name, StockEventKind.PURCHASE,
                    bill.date, bill.createdAt, item.position, item.quantity, item.ratePaisa,
                ),
            )
        }
        for (item in saleItems) {
            if (item.saleId == excludeSaleId) continue
            val sale = saleById[item.saleId] ?: continue
            events.add(
                StockEvent(
                    item.id, ItemRules.itemKey(item.name), item.name, StockEventKind.SALE,
                    sale.date, sale.createdAt, item.position, item.quantity,
                ),
            )
        }
        for (a in adjustments) {
            events.add(
                StockEvent(
                    a.id, ItemRules.itemKey(a.itemName), a.itemName, StockEventKind.ADJUSTMENT,
                    a.date, a.createdAt, 0, a.quantityDelta,
                ),
            )
        }
        return events
    }

    fun stock(excludeSaleId: String? = null, excludeBillId: String? = null): StockResult =
        StockEngine.compute(stockEvents(excludeSaleId, excludeBillId))

    /** Every item name used so far, for suggestions. */
    fun knownItemNames(): List<String> =
        (billItems.map { it.name } + saleItems.map { it.name } + adjustments.map { it.itemName })
            .map { it.trim() }.filter { it.isNotEmpty() }
            .distinctBy { ItemRules.itemKey(it) }.sortedBy { it.lowercase() }

    // ---- cash ----

    fun cashEvents(): List<CashEvent> {
        val events = ArrayList<CashEvent>()
        for (s in sales) {
            val who = s.customerName.ifBlank { customer(s.customerId)?.name.orEmpty() }
            val suffix = if (who.isBlank()) "" else " - $who"
            if (s.saleType == SaleType.CASH) {
                events.add(CashEvent(s.date, s.createdAt, CashCategory.SALES, "Cash sale$suffix", s.totalPaisa, 0))
            } else if (s.receivedPaisa > 0 && s.receivedMethod == PayMethod.CASH) {
                events.add(CashEvent(s.date, s.createdAt, CashCategory.SALES, "Received at credit sale$suffix", s.receivedPaisa, 0))
            }
        }
        for (p in customerPayments.filter { it.method == PayMethod.CASH }) {
            events.add(
                CashEvent(p.date, p.createdAt, CashCategory.CUSTOMER_PAYMENT, "Payment from ${customer(p.customerId)?.name.orEmpty()}", p.amountPaisa, 0),
            )
        }
        for (b in bills.filter { it.paidPaisa > 0 && it.payMethod == PayMethod.CASH }) {
            events.add(
                CashEvent(b.date, b.createdAt, CashCategory.SUPPLIER_PAYMENT, "Paid with bill - ${supplier(b.supplierId)?.name.orEmpty()}", 0, b.paidPaisa),
            )
        }
        for (p in supplierPayments.filter { it.method == PayMethod.CASH }) {
            events.add(
                CashEvent(p.date, p.createdAt, CashCategory.SUPPLIER_PAYMENT, "Payment to ${supplier(p.supplierId)?.name.orEmpty()}", 0, p.amountPaisa),
            )
        }
        // Money records kept by the older screens; only the CASH account belongs in the cash book.
        for (row in cashMovements) {
            val m = row.movement
            if (m.account != PaymentAccount.CASH) continue
            val category = when (m.kind) {
                CashKind.SALE_RECEIPT -> CashCategory.SALES
                CashKind.BILL_PAYMENT -> CashCategory.SUPPLIER_PAYMENT
                CashKind.EXPENSE_PAYMENT -> CashCategory.EXPENSE
                CashKind.OPENING_BALANCE -> CashCategory.OPENING
                CashKind.OWNER_DEPOSIT, CashKind.OTHER_IN -> CashCategory.OTHER_IN
                CashKind.OWNER_WITHDRAWAL, CashKind.OTHER_OUT -> CashCategory.OTHER_OUT
            }
            val text = m.core.description.ifBlank { m.kind.title }
            val amount = m.core.amountPaisa
            events.add(
                CashEvent(
                    m.core.date, m.core.createdAt, category, text,
                    if (m.direction == CashDirection.IN) amount else 0,
                    if (m.direction == CashDirection.OUT) amount else 0,
                ),
            )
        }
        return events
    }

    fun cashBook(range: DateRange?): CashBook = CashBookBuilder.build(cashEvents(), range)

    // ---- totals ----

    fun salesIn(range: DateRange?): List<SaleEntity> = sales.filter { range.includes(it.date) }
    fun expensesIn(range: DateRange?): List<TradeRow> = expenses.filter { range.includes(it.core.date) }

    fun profitLoss(range: DateRange?, stock: StockResult = stock()): ProfitLoss {
        val inRange = salesIn(range)
        val ids = inRange.map { it.id }.toSet()
        var cost = 0L
        var uncosted = 0L
        for (item in saleItems.filter { it.saleId in ids }) {
            val c = stock.saleCosts[item.id] ?: continue
            cost += c.costPaisa
            uncosted += c.uncostedUnits
        }
        val adjLoss = adjustments.filter { range.includes(it.date) }.sumOf { stock.adjustmentLoss[it.id] ?: 0L }
        return ProfitLoss(
            salesPaisa = inRange.sumOf { it.totalPaisa },
            costOfGoodsPaisa = cost,
            adjustmentLossPaisa = adjLoss,
            expensesPaisa = expensesIn(range).sumOf { it.core.amountPaisa },
            uncostedUnits = uncosted,
        )
    }

    /** Profit typed by the owner: suits sold x profit per suit, for the sales in the range. */
    fun enteredProfitIn(range: DateRange?): Long {
        val ids = salesIn(range).map { it.id }.toSet()
        return saleItems.filter { it.saleId in ids }.sumOf { it.quantity * it.profitPaisa }
    }

    fun soldQuantityIn(range: DateRange?): Long {
        val ids = salesIn(range).map { it.id }.toSet()
        return saleItems.filter { it.saleId in ids }.sumOf { it.quantity }
    }

    fun dashboard(range: DateRange?, today: LocalDate): DashboardNumbers {
        val inRange = salesIn(range)
        val book = cashBook(range)
        val stock = stock()
        val month = DateRange(today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth()))
        return DashboardNumbers(
            salesPaisa = inRange.sumOf { it.totalPaisa },
            cashSalesPaisa = inRange.filter { it.saleType == SaleType.CASH }.sumOf { it.totalPaisa },
            creditSalesPaisa = inRange.filter { it.saleType == SaleType.CREDIT }.sumOf { it.totalPaisa },
            expensesPaisa = expensesIn(range).sumOf { it.core.amountPaisa },
            cashInPaisa = book.totalInPaisa,
            cashOutPaisa = book.totalOutPaisa,
            supplierOutstandingPaisa = totalSupplierBalance(),
            customerOutstandingPaisa = totalCustomerBalance(),
            stockQuantity = stock.totalQuantity,
            monthSalesPaisa = salesIn(month).sumOf { it.totalPaisa },
            monthExpensesPaisa = expensesIn(month).sumOf { it.core.amountPaisa },
            profit = profitLoss(range, stock),
            soldQuantity = soldQuantityIn(range),
            enteredProfitPaisa = enteredProfitIn(range),
        )
    }
}

data class DashboardNumbers(
    val salesPaisa: Long,
    val cashSalesPaisa: Long,
    val creditSalesPaisa: Long,
    val expensesPaisa: Long,
    val cashInPaisa: Long,
    val cashOutPaisa: Long,
    val supplierOutstandingPaisa: Long,
    val customerOutstandingPaisa: Long,
    val stockQuantity: Long,
    val monthSalesPaisa: Long,
    val monthExpensesPaisa: Long,
    val profit: ProfitLoss,
    val soldQuantity: Long,
    /** Sum of the profit the owner typed on the sold suits (before expenses). */
    val enteredProfitPaisa: Long = 0,
)
