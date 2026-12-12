package com.talhaluxury.talhakhata.data.local

import com.talhaluxury.talhakhata.domain.model.CashKind
import com.talhaluxury.talhakhata.domain.model.CategoryType

data class SeedCategory(val id: String, val name: String, val type: CategoryType)

/** Inserted once, when the database is first created. IDs are stable; never change them. */
object DefaultCategories {
    const val SALE_RECEIPT = "cash-sys-sale"
    const val BILL_PAYMENT = "cash-sys-bill"
    const val EXPENSE_PAYMENT = "cash-sys-expense"

    /** Categories used only by automatic payments; hidden from manual cash entry. */
    val systemIds = setOf(SALE_RECEIPT, BILL_PAYMENT, EXPENSE_PAYMENT)

    val all = listOf(
        SeedCategory("sale-counter", "Counter sale", CategoryType.SALE),
        SeedCategory("sale-wholesale", "Wholesale", CategoryType.SALE),
        SeedCategory("sale-other", "Other sale", CategoryType.SALE),
        SeedCategory("bill-stock", "Stock purchase", CategoryType.MARKET_BILL),
        SeedCategory("bill-packing", "Packing material", CategoryType.MARKET_BILL),
        SeedCategory("bill-other", "Other purchase", CategoryType.MARKET_BILL),
        SeedCategory("exp-rent", "Rent", CategoryType.EXPENSE),
        SeedCategory("exp-utilities", "Electricity and gas", CategoryType.EXPENSE),
        SeedCategory("exp-salaries", "Salaries", CategoryType.EXPENSE),
        SeedCategory("exp-transport", "Transport", CategoryType.EXPENSE),
        SeedCategory("exp-delivery", "Delivery", CategoryType.EXPENSE),
        SeedCategory("exp-food", "Tea and food", CategoryType.EXPENSE),
        SeedCategory("exp-other", "Other expense", CategoryType.EXPENSE),
        SeedCategory(SALE_RECEIPT, "Sale receipts", CategoryType.CASH),
        SeedCategory(BILL_PAYMENT, "Supplier payments", CategoryType.CASH),
        SeedCategory(EXPENSE_PAYMENT, "Expense payments", CategoryType.CASH),
        SeedCategory("cash-owner", "Owner money", CategoryType.CASH),
        SeedCategory("cash-other", "General cash", CategoryType.CASH),
    )

    fun categoryFor(kind: CashKind): String? = when (kind) {
        CashKind.SALE_RECEIPT -> SALE_RECEIPT
        CashKind.BILL_PAYMENT -> BILL_PAYMENT
        CashKind.EXPENSE_PAYMENT -> EXPENSE_PAYMENT
        else -> null
    }
}
