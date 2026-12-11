package com.talhaluxury.talhakhata

import com.talhaluxury.talhakhata.data.backup.BackupRow
import com.talhaluxury.talhakhata.data.backup.BackupValidator
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BackupValidatorTest {
    private fun category(id: String, type: String): BackupRow =
        mapOf("id" to id, "name" to id, "type" to type, "isDefault" to 1L, "isArchived" to 0L)

    private fun trade(id: String, amount: Long, category: String): BackupRow = mapOf(
        "id" to id, "amountPaisa" to amount, "date" to 20_800L, "time" to 43_200L, "description" to "Rice",
        "categoryId" to category, "notes" to "", "createdAt" to 1L, "updatedAt" to 1L, "partyName" to "Ali",
    )

    private fun sale(id: String = "s1", amount: Long = 5_000L, category: String = "sale-counter") =
        trade(id, amount, category)

    private fun payment(
        id: String = "p1",
        kind: String = "SALE_RECEIPT",
        direction: String = "IN",
        saleId: String? = "s1",
        billId: String? = null,
    ): BackupRow = mapOf(
        "id" to id, "amountPaisa" to 5_000L, "date" to 20_800L, "time" to 43_200L, "description" to "Rice",
        "categoryId" to "cash-sys-sale", "notes" to "", "createdAt" to 1L, "updatedAt" to 1L,
        "direction" to direction, "kind" to kind, "account" to "CASH",
        "saleId" to saleId, "marketBillId" to billId, "expenseId" to null,
    )

    private fun backup(
        sales: List<BackupRow> = emptyList(),
        bills: List<BackupRow> = emptyList(),
        cash: List<BackupRow> = emptyList(),
        categories: List<BackupRow> = listOf(
            category("sale-counter", "SALE"),
            category("bill-stock", "MARKET_BILL"),
            category("exp-rent", "EXPENSE"),
            category("cash-owner", "CASH"),
            category("cash-sys-sale", "CASH"),
            category("cash-sys-bill", "CASH"),
        ),
    ): Map<String, List<BackupRow>> = mapOf(
        "categories" to categories,
        "business_settings" to listOf(
            mapOf("id" to 1L, "businessName" to "", "ownerName" to "", "phone" to "", "address" to "", "currencyCode" to "PKR"),
        ),
        "daily_sales" to sales,
        "market_bills" to bills,
        "business_expenses" to emptyList<BackupRow>(),
        "cash_movements" to cash,
    )

    @Test fun anEmptyBackupIsAccepted() {
        assertNull(BackupValidator.validate(backup()))
    }

    @Test fun aSaleWithItsPaymentIsAccepted() {
        assertNull(BackupValidator.validate(backup(sales = listOf(sale()), cash = listOf(payment()))))
    }

    @Test fun anOlderBackupWithoutPhotoColumnsIsAccepted() {
        val old = trade("b1", 9_000L, "bill-stock") + ("billNumber" to "45")
        assertNull(BackupValidator.validate(backup(bills = listOf(old))))
    }

    @Test fun builtInPaymentCategoriesMayBeMissingFromTheFile() {
        val few = listOf(category("sale-counter", "SALE"))
        assertNull(BackupValidator.validate(backup(sales = listOf(sale()), cash = listOf(payment()), categories = few)))
    }

    @Test fun refusesAmountsThatAreNotPositive() {
        assertNotNull(BackupValidator.validate(backup(sales = listOf(sale(amount = 0L)))))
        assertNotNull(BackupValidator.validate(backup(sales = listOf(sale(amount = -5L)))))
    }

    @Test fun refusesNumbersThatAreWrittenAsText() {
        val wrong = sale() + ("amountPaisa" to "5000")
        assertNotNull(BackupValidator.validate(backup(sales = listOf(wrong))))
    }

    @Test fun refusesDatesAndTimesOutOfRange() {
        assertNotNull(BackupValidator.validate(backup(sales = listOf(sale() + ("date" to 99_999_999L)))))
        assertNotNull(BackupValidator.validate(backup(sales = listOf(sale() + ("time" to 90_000L)))))
    }

    @Test fun refusesAnUnknownCategoryType() {
        assertNotNull(BackupValidator.validate(backup(categories = listOf(category("x", "BOGUS")))))
    }

    @Test fun refusesARecordWithTheWrongKindOfCategory() {
        assertNotNull(BackupValidator.validate(backup(sales = listOf(sale(category = "exp-rent")))))
        assertNotNull(BackupValidator.validate(backup(sales = listOf(sale(category = "nowhere")))))
    }

    @Test fun refusesUnknownMoneyMovementValues() {
        assertNotNull(BackupValidator.validate(backup(sales = listOf(sale()), cash = listOf(payment(kind = "BOGUS")))))
        assertNotNull(BackupValidator.validate(backup(sales = listOf(sale()), cash = listOf(payment() + ("account" to "BOGUS")))))
    }

    @Test fun refusesAPaymentThatGoesTheWrongWay() {
        assertNotNull(BackupValidator.validate(backup(sales = listOf(sale()), cash = listOf(payment(direction = "OUT")))))
    }

    @Test fun refusesAPaymentWhoseRecordIsMissing() {
        assertNotNull(BackupValidator.validate(backup(cash = listOf(payment(saleId = "gone")))))
        assertNotNull(BackupValidator.validate(backup(sales = listOf(sale()), cash = listOf(payment(saleId = null)))))
    }

    @Test fun refusesAPaymentOfTheWrongKindForItsRecord() {
        // A bill payment pointing at a sale.
        val wrong = payment(kind = "BILL_PAYMENT", direction = "OUT", saleId = "s1")
        assertNotNull(BackupValidator.validate(backup(sales = listOf(sale()), cash = listOf(wrong))))
    }

    @Test fun refusesAManualMovementThatIsLinkedToARecord() {
        val manual = payment(kind = "OWNER_DEPOSIT", direction = "IN", saleId = "s1") + ("categoryId" to "cash-owner")
        assertNotNull(BackupValidator.validate(backup(sales = listOf(sale()), cash = listOf(manual))))
    }
}
