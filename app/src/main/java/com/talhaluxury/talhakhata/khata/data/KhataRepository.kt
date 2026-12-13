package com.talhaluxury.talhakhata.khata.data

import androidx.room.withTransaction
import com.talhaluxury.talhakhata.core.Money
import com.talhaluxury.talhakhata.data.images.ImageStore
import com.talhaluxury.talhakhata.data.local.TalhaKhataDatabase
import com.talhaluxury.talhakhata.data.repository.SettingsRepository
import com.talhaluxury.talhakhata.khata.domain.ParsedItem
import com.talhaluxury.talhakhata.khata.domain.PayMethod
import com.talhaluxury.talhakhata.khata.domain.SaleType
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class PartyInput(val name: String, val phone: String, val address: String, val openingPaisa: Long, val notes: String)

data class PurchaseInput(
    val supplierId: String,
    val date: LocalDate,
    val billNumber: String,
    val notes: String,
    val imagePath: String,
    val items: List<ParsedItem>,
    val paidPaisa: Long,
    val payMethod: PayMethod,
)

data class SaleInput(
    val customerId: String?,
    val customerName: String,
    val date: LocalDate,
    val saleType: SaleType,
    val notes: String,
    val items: List<ParsedItem>,
    val receivedPaisa: Long,
    val receivedMethod: PayMethod,
)

data class PaymentInput(
    val partyId: String,
    val date: LocalDate,
    val amountPaisa: Long,
    val method: PayMethod,
    val note: String,
    val imagePath: String,
)

data class AdjustmentInput(val itemName: String, val date: LocalDate, val quantityDelta: Long, val reason: String)

/**
 * Saves and deletes Khata records. Anything that touches several tables runs in one database
 * transaction, so an interrupted save leaves nothing half written. Problems the user can fix are
 * reported as IllegalArgumentException with a plain message.
 */
class KhataRepository(
    private val database: TalhaKhataDatabase,
    private val images: ImageStore,
    private val settings: SettingsRepository,
) {
    private val dao = database.khataDao()

    @Suppress("UNCHECKED_CAST")
    fun observeSnapshot(): Flow<KhataSnapshot> {
        val flows = listOf<Flow<List<Any>>>(
            dao.observeSuppliers(),
            dao.observeBills(),
            dao.observeBillItems(),
            dao.observeSupplierPayments(),
            dao.observeCustomers(),
            dao.observeSales(),
            dao.observeSaleItems(),
            dao.observeCustomerPayments(),
            dao.observeAdjustments(),
            database.businessExpenseDao().observeAll(),
            database.cashMovementDao().observeAll(),
        )
        val data = combine(flows) { a ->
            KhataSnapshot(
                suppliers = a[0] as List<SupplierEntity>,
                bills = a[1] as List<PurchaseBillEntity>,
                billItems = a[2] as List<PurchaseItemEntity>,
                supplierPayments = a[3] as List<SupplierPaymentEntity>,
                customers = a[4] as List<CustomerEntity>,
                sales = a[5] as List<SaleEntity>,
                saleItems = a[6] as List<SaleItemEntity>,
                customerPayments = a[7] as List<CustomerPaymentEntity>,
                adjustments = a[8] as List<StockAdjustmentEntity>,
                expenses = a[9] as List<com.talhaluxury.talhakhata.data.local.dao.TradeRow>,
                cashMovements = a[10] as List<com.talhaluxury.talhakhata.data.local.dao.CashRow>,
            )
        }
        return combine(data, settings.observe()) { snapshot, business ->
            snapshot.copy(businessName = business.businessName)
        }
    }

    private fun newId(): String = UUID.randomUUID().toString()

    private fun checkDate(date: LocalDate) {
        require(date.year in 1990..2100) { "Please choose a valid date" }
    }

    private fun checkAmount(paisa: Long, what: String) {
        require(paisa > 0) { "$what must be more than 0" }
        require(paisa <= Money.MAX_PAISA) { "$what is too large" }
    }

    // ---- suppliers and customers ----

    suspend fun saveSupplier(id: String?, input: PartyInput) {
        val name = input.name.trim()
        require(name.isNotEmpty()) { "Enter the supplier name" }
        require(name.length <= 100) { "The name is too long" }
        require(input.openingPaisa in 0..Money.MAX_PAISA) { "The opening balance is not valid" }
        database.withTransaction {
            val clash = dao.observeSuppliersOnce().any { it.id != id && it.name.equals(name, ignoreCase = true) }
            require(!clash) { "A supplier named \"$name\" already exists" }
            if (id == null) {
                dao.insertSupplier(
                    SupplierEntity(newId(), name, input.phone.trim(), input.address.trim(), input.openingPaisa, input.notes.trim(), System.currentTimeMillis()),
                )
            } else {
                val old = requireNotNull(dao.findSupplier(id)) { "This supplier no longer exists" }
                dao.updateSupplier(
                    old.copy(name = name, phone = input.phone.trim(), address = input.address.trim(), openingPaisa = input.openingPaisa, notes = input.notes.trim()),
                )
            }
        }
    }

    suspend fun deleteSupplier(id: String) {
        database.withTransaction {
            val records = dao.billCountFor(id) + dao.supplierPaymentCountFor(id)
            require(records == 0) { "This supplier has $records record(s). Delete those bills and payments first." }
            dao.deleteSupplier(id)
        }
    }

    suspend fun saveCustomer(id: String?, input: PartyInput) {
        val name = input.name.trim()
        require(name.isNotEmpty()) { "Enter the customer name" }
        require(name.length <= 100) { "The name is too long" }
        require(input.openingPaisa in 0..Money.MAX_PAISA) { "The opening balance is not valid" }
        database.withTransaction {
            val clash = dao.observeCustomersOnce().any { it.id != id && it.name.equals(name, ignoreCase = true) }
            require(!clash) { "A customer named \"$name\" already exists" }
            if (id == null) {
                dao.insertCustomer(
                    CustomerEntity(newId(), name, input.phone.trim(), input.openingPaisa, input.notes.trim(), System.currentTimeMillis()),
                )
            } else {
                val old = requireNotNull(dao.findCustomer(id)) { "This customer no longer exists" }
                dao.updateCustomer(old.copy(name = name, phone = input.phone.trim(), openingPaisa = input.openingPaisa, notes = input.notes.trim()))
            }
        }
    }

    suspend fun deleteCustomer(id: String) {
        database.withTransaction {
            val records = dao.saleCountFor(id) + dao.customerPaymentCountFor(id)
            require(records == 0) { "This customer has $records record(s). Delete those sales and payments first." }
            dao.deleteCustomer(id)
        }
    }

    // ---- purchase bills ----

    suspend fun savePurchase(id: String?, input: PurchaseInput, existingBillNumbers: List<Pair<String, String>>) {
        checkDate(input.date)
        require(input.items.isNotEmpty()) { "Add at least one item" }
        val total = input.items.sumOf { it.totalPaisa }
        checkAmount(total, "The bill total")
        require(input.paidPaisa in 0..total) { "The amount paid cannot be more than the bill total" }
        val number = input.billNumber.trim()
        if (number.isNotEmpty()) {
            val clash = existingBillNumbers.any { (billId, n) -> billId != id && n.equals(number, ignoreCase = true) }
            require(!clash) { "This supplier already has a bill with number $number" }
        }
        var oldImage = ""
        database.withTransaction {
            requireNotNull(dao.findSupplier(input.supplierId)) { "Choose a supplier" }
            val billId: String
            if (id == null) {
                billId = newId()
                dao.insertBill(
                    PurchaseBillEntity(
                        billId, input.supplierId, input.date, number, input.notes.trim(), input.imagePath,
                        total, input.paidPaisa, input.payMethod, System.currentTimeMillis(),
                    ),
                )
            } else {
                billId = id
                val old = requireNotNull(dao.findBill(id)) { "This bill no longer exists" }
                oldImage = old.imagePath
                dao.updateBill(
                    old.copy(
                        supplierId = input.supplierId, date = input.date, billNumber = number, notes = input.notes.trim(),
                        imagePath = input.imagePath, totalPaisa = total, paidPaisa = input.paidPaisa, payMethod = input.payMethod,
                    ),
                )
                dao.deleteBillItems(id)
            }
            dao.insertBillItems(
                input.items.mapIndexed { index, item ->
                    PurchaseItemEntity(newId(), billId, index, item.name, item.quantity, item.ratePaisa, item.totalPaisa)
                },
            )
        }
        if (oldImage.isNotEmpty() && oldImage != input.imagePath) images.delete(oldImage)
    }

    suspend fun deletePurchase(id: String) {
        var image = ""
        database.withTransaction {
            val old = dao.findBill(id) ?: return@withTransaction
            image = old.imagePath
            dao.deleteBill(id)
        }
        if (image.isNotEmpty()) images.delete(image)
    }

    // ---- supplier payments ----

    suspend fun saveSupplierPayment(id: String?, input: PaymentInput) {
        checkDate(input.date)
        checkAmount(input.amountPaisa, "The payment")
        var oldImage = ""
        database.withTransaction {
            requireNotNull(dao.findSupplier(input.partyId)) { "Choose a supplier" }
            if (id == null) {
                dao.insertSupplierPayment(
                    SupplierPaymentEntity(newId(), input.partyId, input.date, input.amountPaisa, input.method, input.note.trim(), input.imagePath, System.currentTimeMillis()),
                )
            } else {
                val old = requireNotNull(dao.findSupplierPayment(id)) { "This payment no longer exists" }
                oldImage = old.imagePath
                dao.updateSupplierPayment(
                    old.copy(supplierId = input.partyId, date = input.date, amountPaisa = input.amountPaisa, method = input.method, note = input.note.trim(), imagePath = input.imagePath),
                )
            }
        }
        if (oldImage.isNotEmpty() && oldImage != input.imagePath) images.delete(oldImage)
    }

    suspend fun deleteSupplierPayment(id: String) {
        var image = ""
        database.withTransaction {
            val old = dao.findSupplierPayment(id) ?: return@withTransaction
            image = old.imagePath
            dao.deleteSupplierPayment(id)
        }
        if (image.isNotEmpty()) images.delete(image)
    }

    // ---- sales ----

    suspend fun saveSale(id: String?, input: SaleInput) {
        checkDate(input.date)
        require(input.items.isNotEmpty()) { "Add at least one item" }
        val total = input.items.sumOf { it.totalPaisa }
        checkAmount(total, "The sale total")
        val received: Long
        val method: PayMethod
        if (input.saleType == SaleType.CASH) {
            received = total
            method = PayMethod.CASH
        } else {
            require(input.customerId != null) { "A credit sale needs a customer. Choose or add one." }
            require(input.receivedPaisa in 0..total) { "The amount received cannot be more than the sale total" }
            received = input.receivedPaisa
            method = input.receivedMethod
        }
        database.withTransaction {
            if (input.customerId != null) requireNotNull(dao.findCustomer(input.customerId)) { "Choose a customer" }
            val saleId: String
            if (id == null) {
                saleId = newId()
                dao.insertSale(
                    SaleEntity(
                        saleId, input.customerId, input.customerName.trim(), input.date, input.saleType,
                        input.notes.trim(), total, received, method, System.currentTimeMillis(),
                    ),
                )
            } else {
                saleId = id
                val old = requireNotNull(dao.findSale(id)) { "This sale no longer exists" }
                dao.updateSale(
                    old.copy(
                        customerId = input.customerId, customerName = input.customerName.trim(), date = input.date,
                        saleType = input.saleType, notes = input.notes.trim(), totalPaisa = total,
                        receivedPaisa = received, receivedMethod = method,
                    ),
                )
                dao.deleteSaleItems(id)
            }
            dao.insertSaleItems(
                input.items.mapIndexed { index, item ->
                    SaleItemEntity(newId(), saleId, index, item.name, item.quantity, item.ratePaisa, item.totalPaisa, item.profitPaisa)
                },
            )
        }
    }

    suspend fun deleteSale(id: String) {
        database.withTransaction { dao.deleteSale(id) }
    }

    // ---- customer payments ----

    suspend fun saveCustomerPayment(id: String?, input: PaymentInput) {
        checkDate(input.date)
        checkAmount(input.amountPaisa, "The payment")
        database.withTransaction {
            requireNotNull(dao.findCustomer(input.partyId)) { "Choose a customer" }
            if (id == null) {
                dao.insertCustomerPayment(
                    CustomerPaymentEntity(newId(), input.partyId, input.date, input.amountPaisa, input.method, input.note.trim(), System.currentTimeMillis()),
                )
            } else {
                val old = requireNotNull(dao.findCustomerPayment(id)) { "This payment no longer exists" }
                dao.updateCustomerPayment(
                    old.copy(customerId = input.partyId, date = input.date, amountPaisa = input.amountPaisa, method = input.method, note = input.note.trim()),
                )
            }
        }
    }

    suspend fun deleteCustomerPayment(id: String) {
        database.withTransaction { dao.deleteCustomerPayment(id) }
    }

    // ---- stock adjustments ----

    suspend fun addAdjustment(input: AdjustmentInput) {
        checkDate(input.date)
        require(input.itemName.isNotBlank()) { "Enter the item name" }
        require(input.quantityDelta != 0L) { "The change cannot be 0" }
        require(kotlin.math.abs(input.quantityDelta) <= 1_000_000L) { "The quantity is too large" }
        require(input.reason.isNotBlank()) { "Write the reason for this change" }
        dao.insertAdjustment(
            StockAdjustmentEntity(newId(), input.itemName.trim(), input.date, input.quantityDelta, input.reason.trim(), System.currentTimeMillis()),
        )
    }

    suspend fun deleteAdjustment(id: String) = dao.deleteAdjustment(id)
}
