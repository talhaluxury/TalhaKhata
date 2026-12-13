package com.talhaluxury.talhakhata.khata.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.talhaluxury.talhakhata.khata.domain.PayMethod
import com.talhaluxury.talhakhata.khata.domain.SaleType
import java.time.LocalDate

@Entity(tableName = "suppliers")
data class SupplierEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String,
    val address: String,
    val openingPaisa: Long,
    val notes: String,
    val createdAt: Long,
)

@Entity(
    tableName = "purchase_bills",
    foreignKeys = [
        ForeignKey(
            entity = SupplierEntity::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("supplierId"), Index("date")],
)
data class PurchaseBillEntity(
    @PrimaryKey val id: String,
    val supplierId: String,
    val date: LocalDate,
    val billNumber: String,
    val notes: String,
    val imagePath: String,
    val totalPaisa: Long,
    /** Paid when the bill was made. 0 means the whole bill is on credit. */
    val paidPaisa: Long,
    val payMethod: PayMethod,
    val createdAt: Long,
)

@Entity(
    tableName = "purchase_items",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseBillEntity::class,
            parentColumns = ["id"],
            childColumns = ["billId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("billId")],
)
data class PurchaseItemEntity(
    @PrimaryKey val id: String,
    val billId: String,
    val position: Int,
    val name: String,
    val quantity: Long,
    val ratePaisa: Long,
    val totalPaisa: Long,
)

@Entity(
    tableName = "supplier_payments",
    foreignKeys = [
        ForeignKey(
            entity = SupplierEntity::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("supplierId"), Index("date")],
)
data class SupplierPaymentEntity(
    @PrimaryKey val id: String,
    val supplierId: String,
    val date: LocalDate,
    val amountPaisa: Long,
    val method: PayMethod,
    val note: String,
    val imagePath: String,
    val createdAt: Long,
)

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String,
    val openingPaisa: Long,
    val notes: String,
    val createdAt: Long,
)

@Entity(
    tableName = "khata_sales",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("customerId"), Index("date")],
)
data class SaleEntity(
    @PrimaryKey val id: String,
    val customerId: String?,
    /** A name typed for a cash sale when there is no customer account. */
    val customerName: String,
    val date: LocalDate,
    val saleType: SaleType,
    val notes: String,
    val totalPaisa: Long,
    /** Cash sale: the whole total. Credit sale: what was paid at the time of sale (can be 0). */
    val receivedPaisa: Long,
    val receivedMethod: PayMethod,
    val createdAt: Long,
)

@Entity(
    tableName = "khata_sale_items",
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("saleId")],
)
data class SaleItemEntity(
    @PrimaryKey val id: String,
    val saleId: String,
    val position: Int,
    val name: String,
    val quantity: Long,
    val ratePaisa: Long,
    val totalPaisa: Long,
    /** The profit the owner typed for ONE suit of this item. The app never works profit out by itself. */
    @ColumnInfo(defaultValue = "0") val profitPaisa: Long = 0,
)

@Entity(
    tableName = "customer_payments",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("customerId"), Index("date")],
)
data class CustomerPaymentEntity(
    @PrimaryKey val id: String,
    val customerId: String,
    val date: LocalDate,
    val amountPaisa: Long,
    val method: PayMethod,
    val note: String,
    val createdAt: Long,
)

@Entity(tableName = "stock_adjustments", indices = [Index("date")])
data class StockAdjustmentEntity(
    @PrimaryKey val id: String,
    val itemName: String,
    val date: LocalDate,
    /** Positive adds stock, negative removes it. */
    val quantityDelta: Long,
    val reason: String,
    val createdAt: Long,
)
