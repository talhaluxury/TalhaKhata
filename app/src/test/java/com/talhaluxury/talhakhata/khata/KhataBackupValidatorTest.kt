package com.talhaluxury.talhakhata.khata

import com.talhaluxury.talhakhata.data.backup.BackupRow
import com.talhaluxury.talhakhata.data.backup.BackupValidator
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class KhataBackupValidatorTest {
    private val base: Map<String, List<BackupRow>> = mapOf(
        "categories" to emptyList(),
        "business_settings" to listOf(
            mapOf("id" to 1L, "businessName" to "", "ownerName" to "", "phone" to "", "address" to "", "currencyCode" to "PKR"),
        ),
        "daily_sales" to emptyList(),
        "market_bills" to emptyList(),
        "business_expenses" to emptyList(),
        "cash_movements" to emptyList(),
    )

    private fun supplier(): BackupRow = mapOf(
        "id" to "s1", "name" to "Ali", "phone" to "", "address" to "", "openingPaisa" to 0L, "notes" to "", "createdAt" to 1L,
    )

    private fun bill(paid: Long = 100L, method: String = "CASH"): BackupRow = mapOf(
        "id" to "b1", "supplierId" to "s1", "date" to 20_800L, "billNumber" to "7", "notes" to "", "imagePath" to "",
        "totalPaisa" to 1_000L, "paidPaisa" to paid, "payMethod" to method, "createdAt" to 1L,
    )

    private fun item(quantity: Long = 2L): BackupRow = mapOf(
        "id" to "i1", "billId" to "b1", "position" to 0L, "name" to "Suit", "quantity" to quantity,
        "ratePaisa" to 500L, "totalPaisa" to 1_000L,
    )

    private fun withKhata(bill: BackupRow = bill(), item: BackupRow = item()) =
        base + mapOf("suppliers" to listOf(supplier()), "purchase_bills" to listOf(bill), "purchase_items" to listOf(item))

    @Test fun anOlderBackupWithoutTheNewTablesIsAccepted() {
        assertNull(BackupValidator.validate(base))
    }

    @Test fun aValidSupplierBillIsAccepted() {
        assertNull(BackupValidator.validate(withKhata()))
    }

    @Test fun refusesAnUnknownPaymentMethod() {
        assertNotNull(BackupValidator.validate(withKhata(bill = bill(method = "GOLD"))))
    }

    @Test fun refusesABillPaidForMoreThanItsTotal() {
        assertNotNull(BackupValidator.validate(withKhata(bill = bill(paid = 5_000L))))
    }

    @Test fun refusesAnItemWithAZeroQuantity() {
        assertNotNull(BackupValidator.validate(withKhata(item = item(quantity = 0L))))
    }
}
