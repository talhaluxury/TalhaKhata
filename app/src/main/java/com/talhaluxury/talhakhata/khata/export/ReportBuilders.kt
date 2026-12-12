package com.talhaluxury.talhakhata.khata.export

import com.talhaluxury.talhakhata.core.DateTimeFormats
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.domain.report.DateRange
import com.talhaluxury.talhakhata.khata.data.KhataSnapshot
import com.talhaluxury.talhakhata.khata.domain.CashCategory
import com.talhaluxury.talhakhata.khata.domain.Ledger
import com.talhaluxury.talhakhata.khata.domain.LedgerBuilder
import com.talhaluxury.talhakhata.khata.domain.SaleType
import com.talhaluxury.talhakhata.khata.domain.describe
import com.talhaluxury.talhakhata.khata.domain.includes
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class PartyKind { SUPPLIER, CUSTOMER }

enum class ReportKind(val title: String, val party: PartyKind? = null, val partyRequired: Boolean = false) {
    DAILY_SALES("Daily sales report", PartyKind.CUSTOMER),
    MONTHLY_SALES("Monthly sales report"),
    PURCHASES("Purchase report", PartyKind.SUPPLIER),
    SUPPLIER_LEDGER("Supplier ledger", PartyKind.SUPPLIER, partyRequired = true),
    SUPPLIER_PAYMENTS("Supplier payment report", PartyKind.SUPPLIER),
    CUSTOMER_LEDGER("Customer ledger", PartyKind.CUSTOMER, partyRequired = true),
    CUSTOMER_PAYMENTS("Customer payment report", PartyKind.CUSTOMER),
    DAILY_EXPENSES("Daily expense report"),
    MONTHLY_EXPENSES("Monthly expense report"),
    STOCK("Stock report"),
    CASH_BOOK("Cash book"),
    PROFIT_LOSS("Profit and loss"),
}

object ReportBuilders {
    private fun d(date: LocalDate) = DateTimeFormats.date(date)
    private val monthName = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    private val dayName = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)

    /** Used in file names: "December_2026", "11_December_2026" or "All_time". */
    fun periodLabel(range: DateRange?): String {
        if (range == null) return "All_time"
        if (range.start == range.end) return ExportText.safe(range.start.format(dayName))
        val first = range.start.withDayOfMonth(1)
        if (range.start == first && range.end == first.withDayOfMonth(first.lengthOfMonth())) {
            return ExportText.safe(range.start.format(monthName))
        }
        return ExportText.safe(d(range.start)) + "_to_" + ExportText.safe(d(range.end))
    }

    private fun table(
        title: String,
        range: DateRange?,
        sheet: String,
        fileBase: String,
        columns: List<String>,
        rows: List<List<Cell>>,
        totals: List<Cell>?,
        right: Set<Int>,
        header: List<String> = emptyList(),
        subtitle: String = range.describe(),
    ) = ReportTable(title, subtitle, header, columns, rows, totals, right, sheet, fileBase + "_" + periodLabel(range))

    fun build(kind: ReportKind, s: KhataSnapshot, range: DateRange?, partyId: String?): ReportTable = when (kind) {
        ReportKind.DAILY_SALES -> dailySales(s, range, partyId)
        ReportKind.MONTHLY_SALES -> monthlySales(s, range)
        ReportKind.PURCHASES -> purchases(s, range, partyId)
        ReportKind.SUPPLIER_LEDGER -> supplierLedger(s, range, requireNotNull(partyId) { "Choose a supplier" })
        ReportKind.SUPPLIER_PAYMENTS -> supplierPayments(s, range, partyId)
        ReportKind.CUSTOMER_LEDGER -> customerLedger(s, range, requireNotNull(partyId) { "Choose a customer" })
        ReportKind.CUSTOMER_PAYMENTS -> customerPayments(s, range, partyId)
        ReportKind.DAILY_EXPENSES -> dailyExpenses(s, range)
        ReportKind.MONTHLY_EXPENSES -> monthlyExpenses(s, range)
        ReportKind.STOCK -> stock(s)
        ReportKind.CASH_BOOK -> cashBook(s, range)
        ReportKind.PROFIT_LOSS -> profitLoss(s, range)
    }

    fun dailySales(s: KhataSnapshot, range: DateRange?, customerId: String?): ReportTable {
        val rows = ArrayList<List<Cell>>()
        var qty = 0L
        var total = 0L
        for (sale in s.sales.filter { range.includes(it.date) && (customerId == null || it.customerId == customerId) }
            .sortedWith(compareBy({ it.date }, { it.createdAt }))) {
            val who = sale.customerName.ifBlank { s.customer(sale.customerId)?.name.orEmpty() }
            for (item in s.itemsOfSale(sale.id)) {
                rows.add(
                    listOf(
                        Cell.text(d(sale.date)), Cell.text(who), Cell.text(item.name), Cell.count(item.quantity),
                        Cell.money(item.ratePaisa), Cell.money(item.totalPaisa), Cell.text(sale.saleType.title),
                    ),
                )
                qty += item.quantity
                total += item.totalPaisa
            }
        }
        val header = customerId?.let { listOf("Customer: " + s.customer(it)?.name.orEmpty()) }.orEmpty()
        return table(
            "Daily sales report", range, "Sales", "Daily_Sales",
            listOf("Date", "Customer", "Item", "Qty", "Rate", "Total", "Type"), rows,
            listOf(Cell.text("Total"), Cell.text(""), Cell.text(""), Cell.count(qty), Cell.text(""), Cell.money(total), Cell.text("")),
            setOf(3, 4, 5), header,
        )
    }

    fun monthlySales(s: KhataSnapshot, range: DateRange?): ReportTable {
        val sales = s.sales.filter { range.includes(it.date) }
        val itemsBySale = s.saleItems.groupBy { it.saleId }
        val rows = sales.groupBy { it.date }.toSortedMap().map { (date, list) ->
            val qty = list.sumOf { sale -> itemsBySale[sale.id].orEmpty().sumOf { it.quantity } }
            val cash = list.filter { it.saleType == SaleType.CASH }.sumOf { it.totalPaisa }
            val credit = list.filter { it.saleType == SaleType.CREDIT }.sumOf { it.totalPaisa }
            listOf(Cell.text(d(date)), Cell.count(list.size.toLong()), Cell.count(qty), Cell.money(cash), Cell.money(credit), Cell.money(cash + credit))
        }
        val totalQty = sales.sumOf { sale -> itemsBySale[sale.id].orEmpty().sumOf { it.quantity } }
        val cash = sales.filter { it.saleType == SaleType.CASH }.sumOf { it.totalPaisa }
        val credit = sales.filter { it.saleType == SaleType.CREDIT }.sumOf { it.totalPaisa }
        return table(
            "Monthly sales report", range, "Monthly Sales", "Monthly_Sales",
            listOf("Date", "Sales", "Suits sold", "Cash sales", "Credit sales", "Total"), rows,
            listOf(Cell.text("Total"), Cell.count(sales.size.toLong()), Cell.count(totalQty), Cell.money(cash), Cell.money(credit), Cell.money(cash + credit)),
            setOf(1, 2, 3, 4, 5),
        )
    }

    fun purchases(s: KhataSnapshot, range: DateRange?, supplierId: String?): ReportTable {
        val bills = s.bills.filter { range.includes(it.date) && (supplierId == null || it.supplierId == supplierId) }
            .sortedWith(compareBy({ it.date }, { it.createdAt }))
        val rows = bills.map { b ->
            val items = s.itemsOfBill(b.id)
            listOf(
                Cell.text(d(b.date)), Cell.text(b.billNumber), Cell.text(s.supplier(b.supplierId)?.name.orEmpty()),
                Cell.text(items.joinToString(", ") { it.name }), Cell.count(items.sumOf { it.quantity }),
                Cell.money(b.totalPaisa), Cell.money(b.paidPaisa), Cell.money(b.totalPaisa - b.paidPaisa),
            )
        }
        val header = supplierId?.let { listOf("Supplier: " + s.supplier(it)?.name.orEmpty()) }.orEmpty()
        return table(
            "Purchase report", range, "Purchases", "Purchases",
            listOf("Date", "Bill no.", "Supplier", "Items", "Qty", "Total", "Paid", "Due"), rows,
            listOf(
                Cell.text("Total"), Cell.text(""), Cell.text(""), Cell.text(""),
                Cell.count(rows.sumOf { it[4].number ?: 0L }), Cell.money(bills.sumOf { it.totalPaisa }),
                Cell.money(bills.sumOf { it.paidPaisa }), Cell.money(bills.sumOf { it.totalPaisa - it.paidPaisa }),
            ),
            setOf(4, 5, 6, 7), header,
        )
    }

    private fun ledgerRows(ledger: Ledger, first: String, increaseLabel: Boolean = true): List<List<Cell>> {
        val rows = ArrayList<List<Cell>>()
        rows.add(listOf(Cell.text(""), Cell.text(""), Cell.text("Opening balance"), Cell.text(""), Cell.text(""), Cell.money(ledger.openingPaisa)))
        for (line in ledger.lines) {
            val e = line.entry
            rows.add(
                listOf(
                    Cell.text(d(e.date)), Cell.text(e.reference), Cell.text(e.details),
                    if (e.increasePaisa > 0) Cell.money(e.increasePaisa) else Cell.text(""),
                    if (e.decreasePaisa > 0) Cell.money(e.decreasePaisa) else Cell.text(""),
                    Cell.money(line.balancePaisa),
                ),
            )
        }
        return rows
    }

    fun supplierLedger(s: KhataSnapshot, range: DateRange?, supplierId: String): ReportTable {
        val supplier = requireNotNull(s.supplier(supplierId)) { "This supplier no longer exists" }
        val ledger = LedgerBuilder.slice(s.supplierLedger(supplierId), range)
        val header = buildList {
            add("Supplier: ${supplier.name}")
            if (supplier.phone.isNotBlank()) add("Phone: ${supplier.phone}")
        }
        return table(
            "Supplier ledger", range, "Supplier Ledger", "Supplier_Ledger_" + ExportText.safe(supplier.name),
            listOf("Date", "Bill / ref", "Details", "Purchase", "Payment", "Balance"), ledgerRows(ledger, "Purchase"),
            listOf(Cell.text("Total"), Cell.text(""), Cell.text("Remaining balance"), Cell.money(ledger.totalIncreasePaisa), Cell.money(ledger.totalDecreasePaisa), Cell.money(ledger.closingPaisa)),
            setOf(3, 4, 5), header,
        )
    }

    fun customerLedger(s: KhataSnapshot, range: DateRange?, customerId: String): ReportTable {
        val customer = requireNotNull(s.customer(customerId)) { "This customer no longer exists" }
        val ledger = LedgerBuilder.slice(s.customerLedger(customerId), range)
        val header = buildList {
            add("Customer: ${customer.name}")
            if (customer.phone.isNotBlank()) add("Phone: ${customer.phone}")
        }
        return table(
            "Customer ledger", range, "Customer Ledger", "Customer_Ledger_" + ExportText.safe(customer.name),
            listOf("Date", "Ref", "Details", "Sale", "Payment received", "Balance"), ledgerRows(ledger, "Sale"),
            listOf(Cell.text("Total"), Cell.text(""), Cell.text("Remaining balance"), Cell.money(ledger.totalIncreasePaisa), Cell.money(ledger.totalDecreasePaisa), Cell.money(ledger.closingPaisa)),
            setOf(3, 4, 5), header,
        )
    }

    fun supplierPayments(s: KhataSnapshot, range: DateRange?, supplierId: String?): ReportTable {
        val list = s.supplierPayments.filter { range.includes(it.date) && (supplierId == null || it.supplierId == supplierId) }
            .sortedWith(compareBy({ it.date }, { it.createdAt }))
        val header = supplierId?.let { listOf("Supplier: " + s.supplier(it)?.name.orEmpty()) }.orEmpty()
        return table(
            "Supplier payment report", range, "Supplier Payments", "Supplier_Payments",
            listOf("Date", "Supplier", "Method", "Note", "Amount"),
            list.map { listOf(Cell.text(d(it.date)), Cell.text(s.supplier(it.supplierId)?.name.orEmpty()), Cell.text(it.method.title), Cell.text(it.note), Cell.money(it.amountPaisa)) },
            listOf(Cell.text("Total"), Cell.text(""), Cell.text(""), Cell.text(""), Cell.money(list.sumOf { it.amountPaisa })),
            setOf(4), header,
        )
    }

    fun customerPayments(s: KhataSnapshot, range: DateRange?, customerId: String?): ReportTable {
        val list = s.customerPayments.filter { range.includes(it.date) && (customerId == null || it.customerId == customerId) }
            .sortedWith(compareBy({ it.date }, { it.createdAt }))
        val header = customerId?.let { listOf("Customer: " + s.customer(it)?.name.orEmpty()) }.orEmpty()
        return table(
            "Customer payment report", range, "Customer Payments", "Customer_Payments",
            listOf("Date", "Customer", "Method", "Note", "Amount"),
            list.map { listOf(Cell.text(d(it.date)), Cell.text(s.customer(it.customerId)?.name.orEmpty()), Cell.text(it.method.title), Cell.text(it.note), Cell.money(it.amountPaisa)) },
            listOf(Cell.text("Total"), Cell.text(""), Cell.text(""), Cell.text(""), Cell.money(list.sumOf { it.amountPaisa })),
            setOf(4), header,
        )
    }

    fun dailyExpenses(s: KhataSnapshot, range: DateRange?): ReportTable {
        val list = s.expensesIn(range).sortedWith(compareBy({ it.core.date }, { it.core.createdAt }))
        return table(
            "Daily expense report", range, "Expenses", "Daily_Expenses",
            listOf("Date", "Category", "Description", "Paid to", "Amount", "Paid", "Due"),
            list.map {
                listOf(
                    Cell.text(d(it.core.date)), Cell.text(it.categoryName), Cell.text(it.core.description), Cell.text(it.partyName),
                    Cell.money(it.core.amountPaisa), Cell.money(it.paidPaisa), Cell.money(it.core.amountPaisa - it.paidPaisa),
                )
            },
            listOf(
                Cell.text("Total"), Cell.text(""), Cell.text(""), Cell.text(""),
                Cell.money(list.sumOf { it.core.amountPaisa }), Cell.money(list.sumOf { it.paidPaisa }),
                Cell.money(list.sumOf { it.core.amountPaisa - it.paidPaisa }),
            ),
            setOf(4, 5, 6),
        )
    }

    fun monthlyExpenses(s: KhataSnapshot, range: DateRange?): ReportTable {
        val list = s.expensesIn(range)
        val rows = list.groupBy { YearMonth.from(it.core.date) to it.categoryName }
            .toSortedMap(compareBy<Pair<YearMonth, String>>({ it.first }, { it.second }))
            .map { (key, items) ->
                listOf(Cell.text(key.first.format(monthName)), Cell.text(key.second), Cell.count(items.size.toLong()), Cell.money(items.sumOf { it.core.amountPaisa }))
            }
        return table(
            "Monthly expense report", range, "Monthly Expenses", "Monthly_Expenses",
            listOf("Month", "Category", "Entries", "Total"), rows,
            listOf(Cell.text("Total"), Cell.text(""), Cell.count(list.size.toLong()), Cell.money(list.sumOf { it.core.amountPaisa })),
            setOf(2, 3),
        )
    }

    fun stock(s: KhataSnapshot): ReportTable {
        val result = s.stock()
        val rows = result.levels.map {
            val status = when {
                it.quantity < 0 -> "Below zero - check records"
                it.quantity == 0L -> "Out of stock"
                else -> "In stock"
            }
            listOf(Cell.text(it.itemName), Cell.count(it.quantity), Cell.money(it.averageCostPaisa), Cell.money(it.valuePaisa), Cell.text(status))
        }
        return ReportTable(
            "Stock report", "As of " + d(LocalDate.now()),
            listOf("Cost method: weighted average cost"),
            listOf("Item", "Quantity", "Average cost", "Stock value", "Status"), rows,
            listOf(Cell.text("Total"), Cell.count(result.totalQuantity), Cell.text(""), Cell.money(result.totalValuePaisa), Cell.text("")),
            setOf(1, 2, 3), "Inventory", "Stock_" + periodLabel(DateRange(LocalDate.now(), LocalDate.now())),
        )
    }

    fun cashBook(s: KhataSnapshot, range: DateRange?): ReportTable {
        val book = s.cashBook(range)
        val rows = ArrayList<List<Cell>>()
        rows.add(listOf(Cell.text(""), Cell.text("Opening cash balance"), Cell.text(""), Cell.text(""), Cell.text(""), Cell.money(book.openingPaisa)))
        for (line in book.lines) {
            val e = line.event
            rows.add(
                listOf(
                    Cell.text(d(e.date)), Cell.text(e.description), Cell.text(e.category.title),
                    if (e.inPaisa > 0) Cell.money(e.inPaisa) else Cell.text(""),
                    if (e.outPaisa > 0) Cell.money(e.outPaisa) else Cell.text(""),
                    Cell.money(line.balancePaisa),
                ),
            )
        }
        val header = buildList {
            add("Only cash is counted. Bank and other payments are not included.")
            for ((category, pair) in book.byCategory) {
                if (category == CashCategory.OPENING) continue
                val amount = if (pair.first > 0) "in ${Money.format(pair.first)}" else "out ${Money.format(pair.second)}"
                add("${category.title}: $amount")
            }
        }
        return table(
            "Cash book", range, "Cash Book", "Cash_Book",
            listOf("Date", "Description", "Type", "Cash in", "Cash out", "Balance"), rows,
            listOf(Cell.text("Closing"), Cell.text("Closing cash balance"), Cell.text(""), Cell.money(book.totalInPaisa), Cell.money(book.totalOutPaisa), Cell.money(book.closingPaisa)),
            setOf(3, 4, 5), header,
        )
    }

    fun profitLoss(s: KhataSnapshot, range: DateRange?): ReportTable {
        val p = s.profitLoss(range)
        val header = buildList {
            add("Cost method: weighted average cost of the suits actually sold")
            if (!p.isComplete) {
                add("ESTIMATE: ${p.uncostedUnits} sold suit(s) have no purchase cost recorded, so profit is not exact.")
            }
        }
        val rows = listOf(
            listOf(Cell.text("Sales"), Cell.money(p.salesPaisa)),
            listOf(Cell.text("Cost of the suits sold"), Cell.money(p.costOfGoodsPaisa)),
            listOf(Cell.text("Gross profit"), Cell.money(p.grossProfitPaisa)),
            listOf(Cell.text("Stock lost or written off"), Cell.money(p.adjustmentLossPaisa)),
            listOf(Cell.text("Expenses"), Cell.money(p.expensesPaisa)),
        )
        return table(
            "Profit and loss", range, "Profit and Loss", "Profit_and_Loss",
            listOf("Item", "Amount"), rows,
            listOf(Cell.text(if (p.isComplete) "Net profit" else "Net profit (estimate)"), Cell.money(p.netProfitPaisa)),
            setOf(1), header,
        )
    }

    // ---- single documents ----

    fun purchaseBill(s: KhataSnapshot, billId: String): ReportTable {
        val bill = requireNotNull(s.bills.firstOrNull { it.id == billId }) { "This bill no longer exists" }
        val items = s.itemsOfBill(billId)
        val header = buildList {
            add("Supplier: " + s.supplier(bill.supplierId)?.name.orEmpty())
            add("Bill date: " + d(bill.date) + if (bill.billNumber.isBlank()) "" else "     Bill no.: ${bill.billNumber}")
            add("Paid: ${Money.format(bill.paidPaisa)} (${bill.payMethod.title})     Remaining on this bill: ${Money.format(bill.totalPaisa - bill.paidPaisa)}")
            add("Supplier balance now: ${Money.format(s.supplierBalance(bill.supplierId))}")
            if (bill.notes.isNotBlank()) add("Notes: ${bill.notes}")
        }
        return ReportTable(
            "Purchase bill", "", header, listOf("Item", "Quantity", "Rate", "Total"),
            items.map { listOf(Cell.text(it.name), Cell.count(it.quantity), Cell.money(it.ratePaisa), Cell.money(it.totalPaisa)) },
            listOf(Cell.text("Bill total"), Cell.count(items.sumOf { it.quantity }), Cell.text(""), Cell.money(bill.totalPaisa)),
            setOf(1, 2, 3), "Bill", "Purchase_Bill_" + ExportText.safe(bill.billNumber.ifBlank { d(bill.date) }),
        )
    }

    fun saleReceipt(s: KhataSnapshot, saleId: String): ReportTable {
        val sale = requireNotNull(s.sales.firstOrNull { it.id == saleId }) { "This sale no longer exists" }
        val items = s.itemsOfSale(saleId)
        val who = sale.customerName.ifBlank { s.customer(sale.customerId)?.name.orEmpty() }
        val header = buildList {
            add("Date: " + d(sale.date) + "     Payment: " + sale.saleType.title)
            if (who.isNotBlank()) add("Customer: $who")
            add("Received: ${Money.format(sale.receivedPaisa)}")
            if (sale.saleType == SaleType.CREDIT) add("Left to pay on this sale: ${Money.format(sale.totalPaisa - sale.receivedPaisa)}")
            if (sale.notes.isNotBlank()) add("Notes: ${sale.notes}")
        }
        return ReportTable(
            "Sale receipt", "", header, listOf("Item", "Quantity", "Rate", "Total"),
            items.map { listOf(Cell.text(it.name), Cell.count(it.quantity), Cell.money(it.ratePaisa), Cell.money(it.totalPaisa)) },
            listOf(Cell.text("Total"), Cell.count(items.sumOf { it.quantity }), Cell.text(""), Cell.money(sale.totalPaisa)),
            setOf(1, 2, 3), "Receipt", "Sale_Receipt_" + ExportText.safe(d(sale.date)),
        )
    }

    /** Every record as separate worksheets, for the "export everything" button. */
    fun everything(s: KhataSnapshot, range: DateRange?): List<ReportTable> {
        val billRows = ArrayList<List<Cell>>()
        for (b in s.bills.filter { range.includes(it.date) }.sortedBy { it.date }) {
            for (i in s.itemsOfBill(b.id)) {
                billRows.add(
                    listOf(
                        Cell.text(d(b.date)), Cell.text(b.billNumber), Cell.text(s.supplier(b.supplierId)?.name.orEmpty()),
                        Cell.text(i.name), Cell.count(i.quantity), Cell.money(i.ratePaisa), Cell.money(i.totalPaisa),
                    ),
                )
            }
        }
        val purchaseItems = table(
            "Purchase items", range, "Purchase Items", "Purchase_Items",
            listOf("Date", "Bill no.", "Supplier", "Item", "Qty", "Rate", "Total"), billRows, null, setOf(4, 5, 6),
        )
        val ledgerRows = ArrayList<List<Cell>>()
        for (supplier in s.suppliers) {
            val ledger = LedgerBuilder.slice(s.supplierLedger(supplier.id), range)
            ledgerRows.add(listOf(Cell.text(supplier.name), Cell.text(""), Cell.text("Opening balance"), Cell.text(""), Cell.text(""), Cell.money(ledger.openingPaisa)))
            for (line in ledger.lines) {
                val e = line.entry
                ledgerRows.add(
                    listOf(
                        Cell.text(supplier.name), Cell.text(d(e.date)), Cell.text(e.reference + " " + e.details),
                        Cell.money(e.increasePaisa), Cell.money(e.decreasePaisa), Cell.money(line.balancePaisa),
                    ),
                )
            }
        }
        val supplierLedgers = table(
            "Supplier ledger", range, "Supplier Ledger", "Supplier_Ledger",
            listOf("Supplier", "Date", "Details", "Purchase", "Payment", "Balance"), ledgerRows, null, setOf(3, 4, 5),
        )
        val customers = table(
            "Customers", range, "Customers", "Customers",
            listOf("Customer", "Phone", "Opening balance", "Balance now"),
            s.customers.map { listOf(Cell.text(it.name), Cell.text(it.phone), Cell.money(it.openingPaisa), Cell.money(s.customerBalance(it.id))) },
            null, setOf(2, 3), subtitle = "All customers",
        )
        return listOf(
            purchases(s, range, null),
            purchaseItems,
            supplierLedgers,
            supplierPayments(s, range, null),
            salesSheet(s, range),
            saleItemsSheet(s, range),
            customers,
            customerPayments(s, range, null),
            dailyExpenses(s, range),
            stock(s),
            cashBook(s, range),
        )
    }

    private fun salesSheet(s: KhataSnapshot, range: DateRange?): ReportTable {
        val list = s.salesIn(range).sortedWith(compareBy({ it.date }, { it.createdAt }))
        return table(
            "Sales", range, "Sales", "Sales",
            listOf("Date", "Customer", "Type", "Total", "Received", "Due"),
            list.map {
                listOf(
                    Cell.text(d(it.date)), Cell.text(it.customerName.ifBlank { s.customer(it.customerId)?.name.orEmpty() }),
                    Cell.text(it.saleType.title), Cell.money(it.totalPaisa), Cell.money(it.receivedPaisa),
                    Cell.money(it.totalPaisa - it.receivedPaisa),
                )
            },
            listOf(
                Cell.text("Total"), Cell.text(""), Cell.text(""), Cell.money(list.sumOf { it.totalPaisa }),
                Cell.money(list.sumOf { it.receivedPaisa }), Cell.money(list.sumOf { it.totalPaisa - it.receivedPaisa }),
            ),
            setOf(3, 4, 5),
        )
    }

    private fun saleItemsSheet(s: KhataSnapshot, range: DateRange?): ReportTable {
        val sheet = dailySales(s, range, null)
        return sheet.copy(title = "Sale items", sheetName = "Sale Items", fileName = "Sale_Items_" + periodLabel(range), totals = null)
    }
}
