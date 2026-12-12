package com.talhaluxury.talhakhata.domain.model

/** The three kinds of business transaction. Each one has its own table and repository. */
enum class TradeType(
    val title: String,
    val singular: String,
    val partyLabel: String,
    val outstandingLabel: String,
    val categoryType: CategoryType,
) {
    SALE("Daily sales", "sale", "Customer (optional)", "To receive", CategoryType.SALE),
    MARKET_BILL("Market bills", "market bill", "Supplier", "To pay", CategoryType.MARKET_BILL),
    EXPENSE("Expenses", "expense", "Paid to (optional)", "To pay", CategoryType.EXPENSE),
}

enum class CategoryType(val title: String) {
    SALE("Sales"),
    MARKET_BILL("Market bills"),
    EXPENSE("Expenses"),
    CASH("Cash"),
}

enum class PaymentAccount(val title: String) {
    CASH("Cash"),
    BANK("Bank"),
    MOBILE_WALLET("JazzCash / Easypaisa"),
}

enum class CashDirection { IN, OUT }

enum class CashKind(val title: String, val direction: CashDirection, val isManual: Boolean) {
    SALE_RECEIPT("Sale receipt", CashDirection.IN, false),
    BILL_PAYMENT("Market bill payment", CashDirection.OUT, false),
    EXPENSE_PAYMENT("Expense payment", CashDirection.OUT, false),
    OPENING_BALANCE("Opening balance", CashDirection.IN, true),
    OWNER_DEPOSIT("Owner put money in", CashDirection.IN, true),
    OWNER_WITHDRAWAL("Owner took money out", CashDirection.OUT, true),
    OTHER_IN("Other money in", CashDirection.IN, true),
    OTHER_OUT("Other money out", CashDirection.OUT, true),
}
