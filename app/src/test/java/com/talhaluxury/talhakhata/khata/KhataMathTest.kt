package com.talhaluxury.talhakhata.khata

import com.talhaluxury.talhakhata.domain.report.DateRange
import com.talhaluxury.talhakhata.khata.data.CustomerEntity
import com.talhaluxury.talhakhata.khata.data.CustomerPaymentEntity
import com.talhaluxury.talhakhata.khata.data.KhataSnapshot
import com.talhaluxury.talhakhata.khata.data.PurchaseBillEntity
import com.talhaluxury.talhakhata.khata.data.PurchaseItemEntity
import com.talhaluxury.talhakhata.khata.data.SaleEntity
import com.talhaluxury.talhakhata.khata.data.SaleItemEntity
import com.talhaluxury.talhakhata.khata.data.SupplierEntity
import com.talhaluxury.talhakhata.khata.data.SupplierPaymentEntity
import com.talhaluxury.talhakhata.khata.domain.CashBookBuilder
import com.talhaluxury.talhakhata.khata.domain.CashCategory
import com.talhaluxury.talhakhata.khata.domain.CashEvent
import com.talhaluxury.talhakhata.khata.domain.ItemRowInput
import com.talhaluxury.talhakhata.khata.domain.ItemRules
import com.talhaluxury.talhakhata.khata.domain.LedgerBuilder
import com.talhaluxury.talhakhata.khata.domain.LedgerEntry
import com.talhaluxury.talhakhata.khata.domain.LedgerKind
import com.talhaluxury.talhakhata.khata.domain.PayMethod
import com.talhaluxury.talhakhata.khata.domain.RangePreset
import com.talhaluxury.talhakhata.khata.domain.SaleCost
import com.talhaluxury.talhakhata.khata.domain.SaleType
import com.talhaluxury.talhakhata.khata.domain.StockEngine
import com.talhaluxury.talhakhata.khata.domain.StockEvent
import com.talhaluxury.talhakhata.khata.domain.StockEventKind
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun d(day: Int): LocalDate = LocalDate.of(2026, 12, day)

/** Rupees to paisa. */
private fun rs(rupees: Long): Long = rupees * 100

class KhataMathTest {
    // ---- item rows ----

    @Test fun itemTotalIsQuantityTimesRate() {
        assertEquals(375_150L, ItemRules.rowTotal(ItemRowInput("Suit", "3", "1,250.50")))
    }

    @Test fun incompleteOrInvalidRowsHaveNoTotal() {
        assertNull(ItemRules.rowTotal(ItemRowInput("Suit", "", "100")))
        assertNull(ItemRules.rowTotal(ItemRowInput("Suit", "2.5", "100")))
        assertNull(ItemRules.rowTotal(ItemRowInput("Suit", "0", "100")))
        assertNull(ItemRules.rowTotal(ItemRowInput("Suit", "2", "0")))
        assertNull(ItemRules.rowTotal(ItemRowInput("Suit", "3", "50000000000")))
    }

    @Test fun parseRowsIgnoresEmptyRowsAndSumsTheBill() {
        val result = ItemRules.parseRows(
            listOf(ItemRowInput("A", "2", "100"), ItemRowInput(), ItemRowInput("B", "1", "50.50")),
        )
        val items = result.getOrThrow()
        assertEquals(2, items.size)
        assertEquals(rs(200) + 5_050L, items.sumOf { it.totalPaisa })
    }

    @Test fun parseRowsReportsProblems() {
        assertTrue(ItemRules.parseRows(emptyList()).isFailure)
        assertTrue(ItemRules.parseRows(listOf(ItemRowInput())).isFailure)
        assertTrue(ItemRules.parseRows(listOf(ItemRowInput("", "2", "100"))).isFailure)
        assertTrue(ItemRules.parseRows(listOf(ItemRowInput("A", "2", ""))).isFailure)
    }

    @Test fun sameItemWithDifferentCapitalsIsOneItem() {
        assertEquals(ItemRules.itemKey("Lawn  Suit "), ItemRules.itemKey("lawn suit"))
    }

    // ---- ledger ----

    private fun entry(date: LocalDate, order: Long, increase: Long, decrease: Long, id: String = "x$order") =
        LedgerEntry(date, order, "ref", "details", increase, decrease, LedgerKind.BILL, id)

    private val example = listOf(
        entry(d(1), 1, rs(300_000), 0),
        entry(d(7), 2, 0, rs(30_000)),
        entry(d(14), 3, 0, rs(30_000)),
        entry(d(15), 4, rs(50_000), 0),
    )

    @Test fun supplierLedgerMatchesTheWorkedExample() {
        val ledger = LedgerBuilder.build(0, example.shuffled())
        assertEquals(listOf(rs(300_000), rs(270_000), rs(240_000), rs(290_000)), ledger.lines.map { it.balancePaisa })
        assertEquals(rs(290_000), ledger.closingPaisa)
        assertEquals(rs(350_000), ledger.totalIncreasePaisa)
        assertEquals(rs(60_000), ledger.totalDecreasePaisa)
    }

    @Test fun oldDatedEntryIsPlacedInDateOrderAndBalancesFollow() {
        val ledger = LedgerBuilder.build(0, example + entry(d(3), 5, rs(10_000), 0))
        assertEquals(
            listOf(rs(300_000), rs(310_000), rs(280_000), rs(250_000), rs(300_000)),
            ledger.lines.map { it.balancePaisa },
        )
    }

    @Test fun sameDateUsesSavedOrder() {
        val ledger = LedgerBuilder.build(0, listOf(entry(d(1), 2, 0, rs(5_000)), entry(d(1), 1, rs(20_000), 0)))
        assertEquals(listOf(rs(20_000), rs(15_000)), ledger.lines.map { it.balancePaisa })
    }

    @Test fun openingBalanceIsIncluded() {
        val ledger = LedgerBuilder.build(rs(5_000), listOf(entry(d(1), 1, rs(1_000), 0)))
        assertEquals(rs(6_000), ledger.closingPaisa)
        assertEquals(rs(5_000), LedgerBuilder.build(rs(5_000), emptyList()).closingPaisa)
    }

    @Test fun deletingAnEntryRecalculatesLaterBalances() {
        val without = example.filter { it.order != 2L }
        val ledger = LedgerBuilder.build(0, without)
        assertEquals(listOf(rs(300_000), rs(270_000), rs(320_000)), ledger.lines.map { it.balancePaisa })
    }

    @Test fun sliceStartsFromTheBalanceBeforeTheRange() {
        val full = LedgerBuilder.build(0, example)
        val part = LedgerBuilder.slice(full, DateRange(d(7), d(14)))
        assertEquals(rs(300_000), part.openingPaisa)
        assertEquals(2, part.lines.size)
        assertEquals(rs(240_000), part.closingPaisa)
    }

    // ---- stock (weighted average cost) ----

    private fun ev(id: String, kind: StockEventKind, day: Int, qty: Long, rate: Long = 0, order: Long = 0) =
        StockEvent(id, "a", "A", kind, d(day), order, 0, qty, rate)

    @Test fun saleTakesStockOutAtTheAverageCost() {
        val result = StockEngine.compute(
            listOf(
                ev("p1", StockEventKind.PURCHASE, 1, 10, rs(100)),
                ev("p2", StockEventKind.PURCHASE, 2, 10, rs(200)),
                ev("s1", StockEventKind.SALE, 3, 5),
            ),
        )
        val level = result.level("a")!!
        assertEquals(15L, level.quantity)
        assertEquals(rs(2_250), level.valuePaisa)
        assertEquals(rs(150), level.averageCostPaisa)
        assertEquals(SaleCost(rs(750), 0), result.saleCosts["s1"])
    }

    @Test fun purchaseIsProcessedBeforeASaleOnTheSameDay() {
        val result = StockEngine.compute(
            listOf(
                ev("s1", StockEventKind.SALE, 1, 3, order = 1),
                ev("p1", StockEventKind.PURCHASE, 1, 5, rs(10), order = 2),
            ),
        )
        assertEquals(SaleCost(rs(30), 0), result.saleCosts["s1"])
    }

    @Test fun sellingMoreThanStockMarksTheMissingUnitsAsUncosted() {
        val result = StockEngine.compute(
            listOf(ev("p1", StockEventKind.PURCHASE, 1, 2, rs(100)), ev("s1", StockEventKind.SALE, 2, 5)),
        )
        assertEquals(SaleCost(rs(200), 3), result.saleCosts["s1"])
        val level = result.level("a")!!
        assertEquals(-3L, level.quantity)
        assertEquals(0L, level.valuePaisa)
    }

    @Test fun laterPurchaseCoversUnitsThatWereSoldEarly() {
        val result = StockEngine.compute(
            listOf(
                ev("p1", StockEventKind.PURCHASE, 1, 2, rs(100)),
                ev("s1", StockEventKind.SALE, 2, 5),
                ev("p2", StockEventKind.PURCHASE, 3, 10, rs(100)),
            ),
        )
        val level = result.level("a")!!
        assertEquals(7L, level.quantity)
        assertEquals(rs(700), level.valuePaisa)
    }

    @Test fun adjustmentsChangeStockAndRecordTheLoss() {
        val result = StockEngine.compute(
            listOf(
                ev("p1", StockEventKind.PURCHASE, 1, 10, rs(100)),
                ev("a1", StockEventKind.ADJUSTMENT, 2, -4),
                ev("a2", StockEventKind.ADJUSTMENT, 3, 2),
            ),
        )
        assertEquals(rs(400), result.adjustmentLoss["a1"])
        val level = result.level("a")!!
        assertEquals(8L, level.quantity)
        assertEquals(rs(800), level.valuePaisa)
    }

    @Test fun differentItemsAreKeptApart() {
        val result = StockEngine.compute(
            listOf(
                StockEvent("p1", "a", "A", StockEventKind.PURCHASE, d(1), 0, 0, 5, rs(10)),
                StockEvent("p2", "b", "B", StockEventKind.PURCHASE, d(1), 0, 0, 7, rs(20)),
            ),
        )
        assertEquals(12L, result.totalQuantity)
        assertEquals(rs(190), result.totalValuePaisa)
    }

    // ---- cash book ----

    @Test fun closingCashIsOpeningPlusInMinusOut() {
        val events = listOf(
            CashEvent(d(1), 1, CashCategory.SALES, "sale", rs(1_000), 0),
            CashEvent(d(5), 1, CashCategory.SUPPLIER_PAYMENT, "paid", 0, rs(300)),
            CashEvent(d(10), 1, CashCategory.SALES, "sale", rs(500), 0),
            CashEvent(d(11), 1, CashCategory.EXPENSE, "tea", 0, rs(100)),
        )
        val book = CashBookBuilder.build(events, DateRange(d(10), d(12)))
        assertEquals(rs(700), book.openingPaisa)
        assertEquals(rs(500), book.totalInPaisa)
        assertEquals(rs(100), book.totalOutPaisa)
        assertEquals(rs(1_100), book.closingPaisa)
        assertEquals(listOf(rs(1_200), rs(1_100)), book.lines.map { it.balancePaisa })
        assertEquals(rs(1_100), CashBookBuilder.build(events, null).closingPaisa)
    }

    // ---- snapshot-based figures ----

    private fun supplier(opening: Long = 0) = SupplierEntity("s1", "Ali Traders", "", "", opening, "", 1)
    private fun customer() = CustomerEntity("c1", "Bilal", "", 0, "", 1)

    private fun bill(id: String, day: Int, total: Long, paid: Long, method: PayMethod = PayMethod.CASH, created: Long = 1) =
        PurchaseBillEntity(id, "s1", d(day), "", "", "", total, paid, method, created)

    private fun billItem(id: String, billId: String, name: String, qty: Long, rate: Long) =
        PurchaseItemEntity(id, billId, 0, name, qty, rate, qty * rate)

    private fun sale(
        id: String, day: Int, total: Long, type: SaleType, received: Long,
        customerId: String? = null, method: PayMethod = PayMethod.CASH, created: Long = 2,
    ) = SaleEntity(id, customerId, "", d(day), type, "", total, received, method, created)

    private fun saleItem(id: String, saleId: String, name: String, qty: Long, rate: Long) =
        SaleItemEntity(id, saleId, 0, name, qty, rate, qty * rate)

    @Test fun supplierBalanceCountsBillsPaymentsAndOpeningBalance() {
        val snap = KhataSnapshot(
            suppliers = listOf(supplier(opening = rs(100))),
            bills = listOf(bill("b1", 1, rs(1_000), rs(400))),
            billItems = listOf(billItem("i1", "b1", "Suit", 10, rs(100))),
            supplierPayments = listOf(SupplierPaymentEntity("p1", "s1", d(3), rs(200), PayMethod.BANK, "", "", 3)),
        )
        // 100 opening + 1000 bill - 400 paid with the bill - 200 later payment
        assertEquals(rs(500), snap.supplierBalance("s1"))
        assertEquals(rs(500), snap.totalSupplierBalance())
    }

    @Test fun cashSalesNeverChangeACustomersBalance() {
        val snap = KhataSnapshot(
            customers = listOf(customer()),
            sales = listOf(
                sale("x1", 1, rs(10_000), SaleType.CREDIT, rs(2_000), "c1"),
                sale("x2", 2, rs(999), SaleType.CASH, rs(999), "c1"),
            ),
            customerPayments = listOf(CustomerPaymentEntity("cp1", "c1", d(5), rs(3_000), PayMethod.CASH, "", 5)),
        )
        assertEquals(rs(5_000), snap.customerBalance("c1"))
    }

    @Test fun onlyRealCashIsInTheCashBook() {
        val snap = KhataSnapshot(
            suppliers = listOf(supplier()),
            customers = listOf(customer()),
            bills = listOf(bill("b1", 1, rs(400), rs(400), PayMethod.CASH), bill("b2", 1, rs(900), rs(900), PayMethod.BANK, created = 2)),
            sales = listOf(
                sale("x1", 2, rs(1_000), SaleType.CASH, rs(1_000)),
                sale("x2", 2, rs(2_000), SaleType.CREDIT, rs(500), "c1"),
                sale("x3", 2, rs(3_000), SaleType.CREDIT, rs(300), "c1", PayMethod.BANK),
                sale("x4", 2, rs(4_000), SaleType.CREDIT, 0, "c1"),
            ),
            customerPayments = listOf(
                CustomerPaymentEntity("cp1", "c1", d(3), rs(100), PayMethod.CASH, "", 1),
                CustomerPaymentEntity("cp2", "c1", d(3), rs(50), PayMethod.BANK, "", 2),
            ),
            supplierPayments = listOf(
                SupplierPaymentEntity("sp1", "s1", d(4), rs(200), PayMethod.CASH, "", "", 1),
                SupplierPaymentEntity("sp2", "s1", d(4), rs(70), PayMethod.OTHER, "", "", 2),
            ),
        )
        val book = snap.cashBook(null)
        assertEquals(rs(1_600), book.totalInPaisa)
        assertEquals(rs(600), book.totalOutPaisa)
        assertEquals(rs(1_000), book.closingPaisa)
    }

    @Test fun profitUsesTheCostOfTheSuitsSoldNotTotalPurchases() {
        val snap = KhataSnapshot(
            suppliers = listOf(supplier()),
            bills = listOf(bill("b1", 1, rs(10_000), 0)),
            billItems = listOf(billItem("i1", "b1", "Suit A", 10, rs(1_000))),
            sales = listOf(sale("x1", 5, rs(6_000), SaleType.CASH, rs(6_000))),
            saleItems = listOf(saleItem("si1", "x1", "suit a", 4, rs(1_500))),
        )
        val profit = snap.profitLoss(null)
        assertEquals(rs(6_000), profit.salesPaisa)
        assertEquals(rs(4_000), profit.costOfGoodsPaisa)
        assertEquals(rs(2_000), profit.netProfitPaisa)
        assertTrue(profit.isComplete)
        assertEquals(6L, snap.stock().totalQuantity)
    }

    @Test fun profitIsMarkedAsAnEstimateWhenCostIsMissing() {
        val snap = KhataSnapshot(
            suppliers = listOf(supplier()),
            bills = listOf(bill("b1", 1, rs(10_000), 0)),
            billItems = listOf(billItem("i1", "b1", "Suit A", 10, rs(1_000))),
            sales = listOf(sale("x1", 5, rs(18_000), SaleType.CASH, rs(18_000))),
            saleItems = listOf(saleItem("si1", "x1", "Suit A", 12, rs(1_500))),
        )
        val profit = snap.profitLoss(null)
        assertFalse(profit.isComplete)
        assertEquals(2L, profit.uncostedUnits)
        assertEquals(rs(8_000), profit.netProfitPaisa)
    }

    @Test fun salesInADateRangeAreCountedByTheirOwnDate() {
        val snap = KhataSnapshot(
            sales = listOf(
                sale("x1", 1, rs(100), SaleType.CASH, rs(100)),
                sale("x2", 10, rs(200), SaleType.CASH, rs(200)),
                sale("x3", 11, rs(300), SaleType.CREDIT, 0, "c1"),
            ),
        )
        val numbers = snap.dashboard(DateRange(d(10), d(11)), d(11))
        assertEquals(rs(500), numbers.salesPaisa)
        assertEquals(rs(200), numbers.cashSalesPaisa)
        assertEquals(rs(300), numbers.creditSalesPaisa)
        assertEquals(rs(600), numbers.monthSalesPaisa)
    }

    // ---- date presets ----

    @Test fun datePresetsCoverTheRightDays() {
        val today = d(16) // a Wednesday
        val custom = DateRange(d(1), d(2))
        assertEquals(DateRange(d(16), d(16)), RangePreset.TODAY.range(today, custom))
        assertEquals(DateRange(d(15), d(15)), RangePreset.YESTERDAY.range(today, custom))
        assertEquals(DateRange(d(14), d(20)), RangePreset.WEEK.range(today, custom))
        assertEquals(DateRange(d(1), d(31)), RangePreset.MONTH.range(today, custom))
        assertEquals(custom, RangePreset.CUSTOM.range(today, custom))
        assertNull(RangePreset.ALL.range(today, custom))
    }
}
