package com.talhaluxury.talhakhata.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.talhaluxury.talhakhata.domain.model.CashDirection
import com.talhaluxury.talhakhata.domain.model.CashKind
import com.talhaluxury.talhakhata.domain.model.PaymentAccount

/**
 * Actual money moving in or out. A sale, bill or expense records what happened commercially;
 * this table records when it was paid. At most one of the three link columns is set.
 */
@Entity(
    tableName = "cash_movements",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = DailySaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = MarketBillEntity::class,
            parentColumns = ["id"],
            childColumns = ["marketBillId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = BusinessExpenseEntity::class,
            parentColumns = ["id"],
            childColumns = ["expenseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("date"),
        Index("categoryId"),
        Index("saleId"),
        Index("marketBillId"),
        Index("expenseId"),
    ],
)
data class CashMovementEntity(
    @PrimaryKey val id: String,
    @Embedded val core: TransactionCore,
    val direction: CashDirection,
    val kind: CashKind,
    val account: PaymentAccount,
    val saleId: String? = null,
    val marketBillId: String? = null,
    val expenseId: String? = null,
)
