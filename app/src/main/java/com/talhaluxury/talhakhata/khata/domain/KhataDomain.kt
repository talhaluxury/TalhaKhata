package com.talhaluxury.talhakhata.khata.domain

import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.domain.report.DateRange
import java.math.BigInteger
import java.time.LocalDate

/** How money was paid. Only CASH counts in the cash book; BANK and OTHER stay separate. */
enum class PayMethod(val title: String) {
    CASH("Cash"),
    BANK("Bank"),
    OTHER("Other"),
}

enum class SaleType(val title: String) {
    CASH("Cash"),
    CREDIT("Credit"),
}

/** Date choices used on the dashboard, in lists and in reports. */
enum class RangePreset(val title: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    WEEK("This week"),
    MONTH("This month"),
    CUSTOM("Custom"),
    ALL("All time"),
    ;

    /** null means no date limit. */
    fun range(today: LocalDate, custom: DateRange): DateRange? = when (this) {
        TODAY -> DateRange(today, today)
        YESTERDAY -> DateRange(today.minusDays(1), today.minusDays(1))
        WEEK -> {
            val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
            DateRange(monday, monday.plusDays(6))
        }
        MONTH -> DateRange(today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth()))
        CUSTOM -> if (custom.start.isAfter(custom.end)) DateRange(custom.end, custom.start) else custom
        ALL -> null
    }
}

fun DateRange?.includes(date: LocalDate): Boolean = this == null || date in this

fun DateRange?.describe(): String = if (this == null) {
    "All dates"
} else if (start == end) {
    com.talhaluxury.talhakhata.core.DateTimeFormats.date(start)
} else {
    com.talhaluxury.talhakhata.core.DateTimeFormats.date(start) + " to " +
        com.talhaluxury.talhakhata.core.DateTimeFormats.date(end)
}

/** One typed item row, exactly as the user entered it (text), before it is checked. */
data class ItemRowInput(val name: String = "", val quantity: String = "", val rate: String = "", val profit: String = "")

data class ParsedItem(val name: String, val quantity: Long, val ratePaisa: Long, val profitPaisa: Long = 0) {
    val totalPaisa: Long get() = quantity * ratePaisa
}

object ItemRules {
    const val MAX_QUANTITY = 1_000_000L

    /** Whole number of suits, 1 or more. Null if the text is not valid. */
    fun parseQuantity(text: String): Long? {
        val clean = text.trim().replace(",", "")
        if (clean.isEmpty() || clean.length > 7 || !clean.all { it.isDigit() }) return null
        val value = clean.toLong()
        return if (value in 1..MAX_QUANTITY) value else null
    }

    /** Price of one suit; must be above zero. */
    fun parseRate(text: String): Long? = Money.parseToPaisa(text)?.takeIf { it > 0 }

    /** Profit typed for ONE suit: empty means 0. Null if the text is not a valid amount. */
    fun parseProfit(text: String): Long? = if (text.isBlank()) 0L else Money.parseToPaisa(text)

    /** Profit of the whole row (suits x profit per suit), or null if it cannot be worked out. */
    fun rowProfit(row: ItemRowInput): Long? {
        val q = parseQuantity(row.quantity) ?: return null
        val p = parseProfit(row.profit) ?: return null
        return try {
            Math.multiplyExact(q, p).takeIf { it <= Money.MAX_PAISA }
        } catch (e: ArithmeticException) {
            null
        }
    }

    /** Row total in paisa, or null if the row is not complete or too large. */
    fun rowTotal(row: ItemRowInput): Long? {
        val q = parseQuantity(row.quantity) ?: return null
        val r = parseRate(row.rate) ?: return null
        return try {
            Math.multiplyExact(q, r).takeIf { it <= Money.MAX_PAISA }
        } catch (e: ArithmeticException) {
            null
        }
    }

    /** Rows that are completely empty are ignored; any other incomplete row is an error. */
    fun parseRows(rows: List<ItemRowInput>): Result<List<ParsedItem>> {
        val items = ArrayList<ParsedItem>()
        var number = 0
        for (row in rows) {
            number++
            if (row.name.isBlank() && row.quantity.isBlank() && row.rate.isBlank() && row.profit.isBlank()) continue
            if (row.name.isBlank()) return Result.failure(IllegalArgumentException("Item $number needs a name"))
            val q = parseQuantity(row.quantity)
                ?: return Result.failure(IllegalArgumentException("Item $number: quantity must be a whole number from 1 to $MAX_QUANTITY"))
            val r = parseRate(row.rate)
                ?: return Result.failure(IllegalArgumentException("Item $number: rate must be more than 0"))
            val total = rowTotal(row)
                ?: return Result.failure(IllegalArgumentException("Item $number: the amount is too large"))
            val profit = parseProfit(row.profit)
                ?: return Result.failure(IllegalArgumentException("Item $number: the profit is not a valid amount"))
            if (rowProfit(row) == null) return Result.failure(IllegalArgumentException("Item $number: the profit is too large"))
            items.add(ParsedItem(row.name.trim(), q, r, profit))
            if (total <= 0) return Result.failure(IllegalArgumentException("Item $number: the amount is wrong"))
        }
        if (items.isEmpty()) return Result.failure(IllegalArgumentException("Add at least one item"))
        val sum = items.fold(0L) { acc, item ->
            val next = acc + item.totalPaisa
            if (next > Money.MAX_PAISA) return Result.failure(IllegalArgumentException("The bill total is too large"))
            next
        }
        if (sum <= 0) return Result.failure(IllegalArgumentException("The total must be more than 0"))
        return Result.success(items)
    }

    /** Same item typed with different capitals or extra spaces is one item. */
    fun itemKey(name: String): String = name.trim().lowercase().replace(Regex("\\s+"), " ")
}

// ---- ledgers ---------------------------------------------------------------------------------

enum class LedgerKind { BILL, PAID_WITH_BILL, PAYMENT, SALE, RECEIVED_WITH_SALE, CUSTOMER_PAYMENT }

/**
 * One line in a supplier or customer account. "Increase" is what the person owes more (a bill or a
 * credit sale); "decrease" is a payment.
 */
data class LedgerEntry(
    val date: LocalDate,
    /** Saved order, used when two entries have the same date. */
    val order: Long,
    val reference: String,
    val details: String,
    val increasePaisa: Long,
    val decreasePaisa: Long,
    val kind: LedgerKind,
    val sourceId: String,
)

data class LedgerLine(val entry: LedgerEntry, val balancePaisa: Long)

data class Ledger(val openingPaisa: Long, val lines: List<LedgerLine>) {
    val closingPaisa: Long get() = lines.lastOrNull()?.balancePaisa ?: openingPaisa
    val totalIncreasePaisa: Long get() = lines.sumOf { it.entry.increasePaisa }
    val totalDecreasePaisa: Long get() = lines.sumOf { it.entry.decreasePaisa }
}

object LedgerBuilder {
    /** Balances are always recomputed from scratch in date order, so edits and deletes can never leave a wrong balance. */
    fun build(opening: Long, entries: List<LedgerEntry>): Ledger {
        val sorted = entries.sortedWith(compareBy({ it.date }, { it.order }))
        var balance = opening
        val lines = sorted.map {
            balance += it.increasePaisa - it.decreasePaisa
            LedgerLine(it, balance)
        }
        return Ledger(opening, lines)
    }

    /** The part of a ledger inside [range]; the opening balance becomes the balance just before it. */
    fun slice(ledger: Ledger, range: DateRange?): Ledger {
        if (range == null) return ledger
        val before = ledger.lines.filter { it.entry.date.isBefore(range.start) }
        val opening = before.lastOrNull()?.balancePaisa ?: ledger.openingPaisa
        return Ledger(opening, ledger.lines.filter { it.entry.date in range })
    }
}

// ---- stock -----------------------------------------------------------------------------------

enum class StockEventKind(val order: Int) { PURCHASE(0), ADJUSTMENT(1), SALE(2) }

data class StockEvent(
    val id: String,
    val itemKey: String,
    val itemName: String,
    val kind: StockEventKind,
    val date: LocalDate,
    val order: Long,
    val position: Int,
    /** Purchases and sales: positive. Adjustments: positive adds stock, negative removes it. */
    val quantity: Long,
    /** Purchases only. */
    val ratePaisa: Long = 0,
)

data class StockLevel(val itemKey: String, val itemName: String, val quantity: Long, val valuePaisa: Long) {
    /** Weighted average cost of one suit, rounded to the nearest paisa. */
    val averageCostPaisa: Long get() = if (quantity > 0) StockEngine.prorate(valuePaisa, 1, quantity) else 0
}

/** Cost of the stock that one sale row used. [uncostedUnits] were sold when the app had no stock for them. */
data class SaleCost(val costPaisa: Long, val uncostedUnits: Long)

data class StockResult(
    val levels: List<StockLevel>,
    val saleCosts: Map<String, SaleCost>,
    /** Cost of stock removed by negative adjustments, by adjustment id. */
    val adjustmentLoss: Map<String, Long>,
) {
    fun level(itemKey: String): StockLevel? = levels.firstOrNull { it.itemKey == itemKey }
    val totalQuantity: Long get() = levels.sumOf { it.quantity }
    val totalValuePaisa: Long get() = levels.sumOf { it.valuePaisa }
}

/**
 * Stock uses the WEIGHTED AVERAGE COST method:
 *  - a purchase adds its quantity and its cost (quantity x rate);
 *  - a sale takes stock out at the current average cost (stock value / stock quantity);
 *  - events are processed in date order; on the same date purchases come first, then adjustments,
 *    then sales, and then the order in which they were saved.
 * Selling more than the stock the app knows about is allowed only after a warning. The missing units
 * have no known cost and are reported as "uncosted", so profit is then shown as an estimate.
 */
object StockEngine {
    fun prorate(value: Long, part: Long, total: Long): Long {
        if (total == 0L) return 0
        val numerator = BigInteger.valueOf(value).multiply(BigInteger.valueOf(part))
            .add(BigInteger.valueOf(total / 2))
        return numerator.divide(BigInteger.valueOf(total)).toLong()
    }

    private class State(var name: String) {
        var quantity = 0L
        var value = 0L
    }

    fun compute(events: List<StockEvent>): StockResult {
        val sorted = events.sortedWith(compareBy({ it.date }, { it.kind.order }, { it.order }, { it.position }))
        val states = LinkedHashMap<String, State>()
        val saleCosts = HashMap<String, SaleCost>()
        val losses = HashMap<String, Long>()

        for (e in sorted) {
            val st = states.getOrPut(e.itemKey) { State(e.itemName) }
            when (e.kind) {
                StockEventKind.PURCHASE -> {
                    st.name = e.itemName
                    var q = e.quantity
                    if (st.quantity < 0) {
                        // These units were already sold before they were bought.
                        val cover = minOf(-st.quantity, q)
                        st.quantity += cover
                        q -= cover
                    }
                    if (q > 0) {
                        st.value += q * e.ratePaisa
                        st.quantity += q
                    }
                }
                StockEventKind.SALE -> {
                    val (cost, uncosted) = take(st, e.quantity)
                    saleCosts[e.id] = SaleCost(cost, uncosted)
                }
                StockEventKind.ADJUSTMENT -> {
                    if (e.quantity > 0) {
                        val add = e.quantity
                        if (st.quantity > 0) st.value += prorate(st.value, add, st.quantity)
                        st.quantity += add
                        if (st.quantity <= 0) st.value = 0
                    } else if (e.quantity < 0) {
                        val (cost, _) = take(st, -e.quantity)
                        losses[e.id] = cost
                    }
                }
            }
        }
        val levels = states.map { (key, st) -> StockLevel(key, st.name, st.quantity, st.value) }
            .sortedBy { it.itemName.lowercase() }
        return StockResult(levels, saleCosts, losses)
    }

    /** Removes [units] at the average cost. Returns the cost and how many units had no stock. */
    private fun take(st: State, units: Long): Pair<Long, Long> {
        val available = maxOf(st.quantity, 0L)
        val costed = minOf(available, units)
        val cost = when {
            costed == 0L -> 0L
            costed == st.quantity -> st.value
            else -> prorate(st.value, costed, st.quantity)
        }
        st.value -= cost
        st.quantity -= units
        if (st.quantity == 0L) st.value = 0
        return cost to (units - costed)
    }
}

// ---- cash book -------------------------------------------------------------------------------

enum class CashCategory(val title: String) {
    OPENING("Opening balance"),
    SALES("Cash sales received"),
    CUSTOMER_PAYMENT("Customer payments received"),
    SUPPLIER_PAYMENT("Supplier payments made"),
    EXPENSE("Cash expenses"),
    OTHER_IN("Other cash received"),
    OTHER_OUT("Other cash paid"),
}

data class CashEvent(
    val date: LocalDate,
    val order: Long,
    val category: CashCategory,
    val description: String,
    val inPaisa: Long,
    val outPaisa: Long,
)

data class CashLine(val event: CashEvent, val balancePaisa: Long)

data class CashBook(
    val openingPaisa: Long,
    val lines: List<CashLine>,
    val totalInPaisa: Long,
    val totalOutPaisa: Long,
    val byCategory: Map<CashCategory, Pair<Long, Long>>,
) {
    /** Closing Cash = Opening Cash + Cash In - Cash Out */
    val closingPaisa: Long get() = openingPaisa + totalInPaisa - totalOutPaisa
}

object CashBookBuilder {
    fun build(events: List<CashEvent>, range: DateRange?): CashBook {
        val sorted = events.sortedWith(compareBy({ it.date }, { it.order }))
        val opening = if (range == null) {
            0L
        } else {
            sorted.filter { it.date.isBefore(range.start) }.sumOf { it.inPaisa - it.outPaisa }
        }
        val inside = sorted.filter { range.includes(it.date) }
        var balance = opening
        val lines = inside.map {
            balance += it.inPaisa - it.outPaisa
            CashLine(it, balance)
        }
        val byCategory = LinkedHashMap<CashCategory, Pair<Long, Long>>()
        for (category in CashCategory.entries) {
            val mine = inside.filter { it.category == category }
            if (mine.isNotEmpty()) byCategory[category] = mine.sumOf { it.inPaisa } to mine.sumOf { it.outPaisa }
        }
        return CashBook(opening, lines, inside.sumOf { it.inPaisa }, inside.sumOf { it.outPaisa }, byCategory)
    }
}

// ---- profit ----------------------------------------------------------------------------------

/**
 * Profit = sales - cost of the stock actually sold - stock lost by adjustments - expenses.
 * It is NOT sales minus purchases. If some sold units had no known cost, [isComplete] is false and
 * the profit is only an estimate.
 */
data class ProfitLoss(
    val salesPaisa: Long,
    val costOfGoodsPaisa: Long,
    val adjustmentLossPaisa: Long,
    val expensesPaisa: Long,
    val uncostedUnits: Long,
) {
    val grossProfitPaisa: Long get() = salesPaisa - costOfGoodsPaisa
    val netProfitPaisa: Long get() = grossProfitPaisa - adjustmentLossPaisa - expensesPaisa
    val isComplete: Boolean get() = uncostedUnits == 0L
}
