package com.talhaluxury.talhakhata.khata.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface KhataDao {
    // ---- suppliers ----
    @Insert suspend fun insertSupplier(entity: SupplierEntity)
    @Update suspend fun updateSupplier(entity: SupplierEntity)
    @Query("DELETE FROM suppliers WHERE id = :id") suspend fun deleteSupplier(id: String)
    @Query("SELECT * FROM suppliers ORDER BY name COLLATE NOCASE") fun observeSuppliers(): Flow<List<SupplierEntity>>
    @Query("SELECT * FROM suppliers") suspend fun observeSuppliersOnce(): List<SupplierEntity>
    @Query("SELECT * FROM suppliers WHERE id = :id") suspend fun findSupplier(id: String): SupplierEntity?
    @Query("SELECT COUNT(*) FROM purchase_bills WHERE supplierId = :id") suspend fun billCountFor(id: String): Int
    @Query("SELECT COUNT(*) FROM supplier_payments WHERE supplierId = :id") suspend fun supplierPaymentCountFor(id: String): Int

    // ---- purchase bills ----
    @Insert suspend fun insertBill(entity: PurchaseBillEntity)
    @Update suspend fun updateBill(entity: PurchaseBillEntity)
    @Query("DELETE FROM purchase_bills WHERE id = :id") suspend fun deleteBill(id: String)
    @Query("SELECT * FROM purchase_bills WHERE id = :id") suspend fun findBill(id: String): PurchaseBillEntity?
    @Query("SELECT * FROM purchase_bills ORDER BY date DESC, createdAt DESC") fun observeBills(): Flow<List<PurchaseBillEntity>>
    @Insert suspend fun insertBillItems(items: List<PurchaseItemEntity>)
    @Query("DELETE FROM purchase_items WHERE billId = :billId") suspend fun deleteBillItems(billId: String)
    @Query("SELECT * FROM purchase_items ORDER BY billId, position") fun observeBillItems(): Flow<List<PurchaseItemEntity>>

    // ---- supplier payments ----
    @Insert suspend fun insertSupplierPayment(entity: SupplierPaymentEntity)
    @Update suspend fun updateSupplierPayment(entity: SupplierPaymentEntity)
    @Query("DELETE FROM supplier_payments WHERE id = :id") suspend fun deleteSupplierPayment(id: String)
    @Query("SELECT * FROM supplier_payments WHERE id = :id") suspend fun findSupplierPayment(id: String): SupplierPaymentEntity?
    @Query("SELECT * FROM supplier_payments ORDER BY date DESC, createdAt DESC") fun observeSupplierPayments(): Flow<List<SupplierPaymentEntity>>

    // ---- customers ----
    @Insert suspend fun insertCustomer(entity: CustomerEntity)
    @Update suspend fun updateCustomer(entity: CustomerEntity)
    @Query("DELETE FROM customers WHERE id = :id") suspend fun deleteCustomer(id: String)
    @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE") fun observeCustomers(): Flow<List<CustomerEntity>>
    @Query("SELECT * FROM customers") suspend fun observeCustomersOnce(): List<CustomerEntity>
    @Query("SELECT * FROM customers WHERE id = :id") suspend fun findCustomer(id: String): CustomerEntity?
    @Query("SELECT COUNT(*) FROM khata_sales WHERE customerId = :id") suspend fun saleCountFor(id: String): Int
    @Query("SELECT COUNT(*) FROM customer_payments WHERE customerId = :id") suspend fun customerPaymentCountFor(id: String): Int

    // ---- sales ----
    @Insert suspend fun insertSale(entity: SaleEntity)
    @Update suspend fun updateSale(entity: SaleEntity)
    @Query("DELETE FROM khata_sales WHERE id = :id") suspend fun deleteSale(id: String)
    @Query("SELECT * FROM khata_sales WHERE id = :id") suspend fun findSale(id: String): SaleEntity?
    @Query("SELECT * FROM khata_sales ORDER BY date DESC, createdAt DESC") fun observeSales(): Flow<List<SaleEntity>>
    @Insert suspend fun insertSaleItems(items: List<SaleItemEntity>)
    @Query("DELETE FROM khata_sale_items WHERE saleId = :saleId") suspend fun deleteSaleItems(saleId: String)
    @Query("SELECT * FROM khata_sale_items ORDER BY saleId, position") fun observeSaleItems(): Flow<List<SaleItemEntity>>

    // ---- customer payments ----
    @Insert suspend fun insertCustomerPayment(entity: CustomerPaymentEntity)
    @Update suspend fun updateCustomerPayment(entity: CustomerPaymentEntity)
    @Query("DELETE FROM customer_payments WHERE id = :id") suspend fun deleteCustomerPayment(id: String)
    @Query("SELECT * FROM customer_payments WHERE id = :id") suspend fun findCustomerPayment(id: String): CustomerPaymentEntity?
    @Query("SELECT * FROM customer_payments ORDER BY date DESC, createdAt DESC") fun observeCustomerPayments(): Flow<List<CustomerPaymentEntity>>

    // ---- stock adjustments ----
    @Insert suspend fun insertAdjustment(entity: StockAdjustmentEntity)
    @Query("DELETE FROM stock_adjustments WHERE id = :id") suspend fun deleteAdjustment(id: String)
    @Query("SELECT * FROM stock_adjustments ORDER BY date DESC, createdAt DESC") fun observeAdjustments(): Flow<List<StockAdjustmentEntity>>
}
