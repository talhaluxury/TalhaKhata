package com.talhaluxury.talhakhata.data.backup

import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.data.local.DefaultCategories
import com.talhaluxury.talhakhata.domain.model.CashDirection
import com.talhaluxury.talhakhata.domain.model.CashKind
import com.talhaluxury.talhakhata.domain.model.CategoryType
import com.talhaluxury.talhakhata.domain.model.PaymentAccount

/** One row of a backup table: column name to value (Long, String or null). */
typealias BackupRow = Map<String, Any?>

private class BackupInvalid(message: String) : Exception(message)

private fun bad(message: String): Nothing = throw BackupInvalid(message)

/**
 * Checks the rows of a backup BEFORE anything in the database is touched, so a damaged or
 * hand-edited file is refused instead of leaving the app with records it cannot read.
 * Plain Kotlin on purpose: it is covered by unit tests.
 *
 * It checks what the database itself cannot: allowed values, ranges, and that payments belong to
 * the right kind of record. Duplicate ids and missing parents are also caught by the database
 * when the rows are written, inside one transaction that is rolled back.
 */
object BackupValidator {
    private const val MAX_EPOCH_DAY = 73_000L // about the year 2169
    private const val SECONDS_PER_DAY = 86_400L

    /** Returns null when the backup is acceptable, otherwise a short reason. */
    fun validate(tables: Map<String, List<BackupRow>>): String? = try {
        check(tables)
        null
    } catch (e: BackupInvalid) {
        e.message
    }

    private fun check(tables: Map<String, List<BackupRow>>) {
        val known = HashMap<String, CategoryType>()
        for (row in tables["categories"].orEmpty()) {
            val id = text(row, "id", "categories")
            if (id.isBlank()) bad("a category has no id")
            if (text(row, "name", "categories").isBlank()) bad("a category has no name")
            val type = enumOf<CategoryType>(text(row, "type", "categories")) ?: bad("a category has an unknown type")
            flag(row, "isDefault", "categories")
            flag(row, "isArchived", "categories")
            known[id] = type
        }
        // The app puts its three built-in payment categories back if a file lacks them.
        DefaultCategories.systemIds.forEach { known.putIfAbsent(it, CategoryType.CASH) }

        val settings = tables["business_settings"].orEmpty()
        if (settings.size > 1) bad("there is more than one business settings record")
        for (row in settings) {
            if (whole(row, "id", "business_settings") != 1L) bad("the business settings record is wrong")
            listOf("businessName", "ownerName", "phone", "address", "currencyCode").forEach {
                text(row, it, "business_settings")
            }
        }

        val sales = tradeRows(tables, "daily_sales", CategoryType.SALE, known)
        val bills = tradeRows(tables, "market_bills", CategoryType.MARKET_BILL, known)
        val expenses = tradeRows(tables, "business_expenses", CategoryType.EXPENSE, known)

        for (row in tables["cash_movements"].orEmpty()) {
            val table = "cash_movements"
            text(row, "id", table)
            amountOf(row, table)
            common(row, table, known, CategoryType.CASH)
            val direction = enumOf<CashDirection>(text(row, "direction", table)) ?: bad("a money movement has an unknown direction")
            val kind = enumOf<CashKind>(text(row, "kind", table)) ?: bad("a money movement has an unknown type")
            enumOf<PaymentAccount>(text(row, "account", table)) ?: bad("a money movement has an unknown account")
            if (kind.direction != direction) bad("a money movement goes the wrong way")

            val saleId = link(row, "saleId", table)
            val billId = link(row, "marketBillId", table)
            val expenseId = link(row, "expenseId", table)
            val links = listOfNotNull(saleId, billId, expenseId)
            if (kind.isManual) {
                if (links.isNotEmpty()) bad("a manual money movement is linked to a record")
            } else {
                if (links.size != 1) bad("a payment is not linked to exactly one record")
                val found = when (kind) {
                    CashKind.SALE_RECEIPT -> saleId != null && saleId in sales
                    CashKind.BILL_PAYMENT -> billId != null && billId in bills
                    CashKind.EXPENSE_PAYMENT -> expenseId != null && expenseId in expenses
                    else -> false
                }
                if (!found) bad("a payment belongs to a record that is not in the file")
            }
        }
    }

    /** Checks the rows of one transaction table and returns its ids. */
    private fun tradeRows(
        tables: Map<String, List<BackupRow>>,
        table: String,
        type: CategoryType,
        known: Map<String, CategoryType>,
    ): Set<String> {
        val ids = HashSet<String>()
        for (row in tables[table].orEmpty()) {
            val id = text(row, "id", table)
            if (id.isBlank()) bad("$table: a record has no id")
            amountOf(row, table)
            common(row, table, known, type)
            text(row, "partyName", table)
            if (table == "market_bills") {
                text(row, "billNumber", table)
                // Backups from older versions have no photo columns; the database fills them in.
                text(row, "imagePath", table, optional = true)
                text(row, "scanFingerprint", table, optional = true)
            }
            ids.add(id)
        }
        return ids
    }

    private fun amountOf(row: BackupRow, table: String) {
        val amount = whole(row, "amountPaisa", table)
        if (amount <= 0 || amount > Money.MAX_PAISA) bad("$table: an amount is out of range")
    }

    private fun common(row: BackupRow, table: String, known: Map<String, CategoryType>, expected: CategoryType) {
        val date = whole(row, "date", table)
        if (date < 0 || date > MAX_EPOCH_DAY) bad("$table: a date is out of range")
        val time = whole(row, "time", table)
        if (time < 0 || time >= SECONDS_PER_DAY) bad("$table: a time is out of range")
        text(row, "description", table)
        text(row, "notes", table)
        whole(row, "createdAt", table)
        whole(row, "updatedAt", table)
        val category = text(row, "categoryId", table)
        if (known[category] != expected) bad("$table: a record uses a category that is missing or of the wrong kind")
    }

    private inline fun <reified T : Enum<T>> enumOf(name: String): T? = enumValues<T>().firstOrNull { it.name == name }

    private fun text(row: BackupRow, key: String, table: String, optional: Boolean = false): String {
        if (optional && !row.containsKey(key)) return ""
        val value = row[key]
        if (value is String) return value
        bad("$table: \"$key\" is missing or is not text")
    }

    private fun whole(row: BackupRow, key: String, table: String): Long {
        val value = row[key]
        if (value is Long) return value
        bad("$table: \"$key\" is missing or is not a whole number")
    }

    private fun flag(row: BackupRow, key: String, table: String) {
        val value = whole(row, key, table)
        if (value != 0L && value != 1L) bad("$table: \"$key\" must be 0 or 1")
    }

    private fun link(row: BackupRow, key: String, table: String): String? {
        if (!row.containsKey(key)) return null
        return when (val value = row[key]) {
            null -> null
            is String -> value
            else -> bad("$table: \"$key\" is not text")
        }
    }
}
