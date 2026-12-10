package com.talhaluxury.talhakhata.data.repository

import androidx.room.withTransaction
import com.talhaluxury.talhakhata.data.local.DefaultCategories
import com.talhaluxury.talhakhata.data.local.TalhaKhataDatabase
import com.talhaluxury.talhakhata.data.local.entity.CashMovementEntity
import com.talhaluxury.talhakhata.domain.model.CashKind
import com.talhaluxury.talhakhata.domain.model.EntryDetails
import com.talhaluxury.talhakhata.domain.model.PaymentAccount
import com.talhaluxury.talhakhata.domain.model.TradeDraft
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import com.talhaluxury.talhakhata.domain.model.TradeType
import com.talhaluxury.talhakhata.domain.validation.EntryValidator
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.flow.Flow

/**
 * Common behaviour of sales, market bills and expenses. Each subclass writes only to its own
 * table, so the three can never be mixed.
 */
abstract class TradeRepository(
    private val db: TalhaKhataDatabase,
    val type: TradeType,
    private val paymentKind: CashKind,
) {
    abstract fun observeAll(): Flow<List<TradeEntry>>
    abstract fun observeTotalOn(date: LocalDate): Flow<Long>
    abstract fun observeOutstanding(): Flow<Long>

    protected abstract suspend fun insert(id: String, draft: TradeDraft)
    protected abstract suspend fun detailsOf(id: String): EntryDetails?
    protected abstract suspend fun paidFor(id: String): Long
    protected abstract fun link(movement: CashMovementEntity, id: String): CashMovementEntity
    protected abstract suspend fun deleteRow(id: String)

    /** Saves the transaction and its immediate payment together, or neither. */
    suspend fun add(draft: TradeDraft): String {
        EntryValidator.validate(type, draft)?.let { throw IllegalArgumentException(it) }
        return db.withTransaction {
            val category = db.categoryDao().findById(draft.details.categoryId)
            require(category?.type == type.categoryType) { "Category does not belong to ${type.title}" }
            val id = UUID.randomUUID().toString()
            insert(id, draft)
            if (draft.paidNowPaisa > 0) {
                addMovement(
                    id = id,
                    amountPaisa = draft.paidNowPaisa,
                    date = draft.details.date,
                    time = draft.details.time,
                    description = draft.details.description,
                    account = draft.account,
                )
            }
            id
        }
    }

    /** A later payment against an unpaid or part-paid transaction. */
    suspend fun recordPayment(
        id: String,
        amountPaisa: Long,
        account: PaymentAccount,
        date: LocalDate,
        time: LocalTime,
    ) {
        db.withTransaction {
            val details = requireNotNull(detailsOf(id)) { "This entry no longer exists" }
            val outstanding = details.amountPaisa - paidFor(id)
            EntryValidator.validatePayment(amountPaisa, outstanding)?.let { throw IllegalArgumentException(it) }
            addMovement(id, amountPaisa, date, time, details.description, account)
        }
    }

    /** Linked cash movements are removed by the database (ON DELETE CASCADE). */
    suspend fun delete(id: String) = deleteRow(id)

    private suspend fun addMovement(
        id: String,
        amountPaisa: Long,
        date: LocalDate,
        time: LocalTime,
        description: String,
        account: PaymentAccount,
    ) {
        val categoryId = checkNotNull(DefaultCategories.categoryFor(paymentKind))
        val movement = CashMovementEntity(
            id = UUID.randomUUID().toString(),
            core = EntryDetails(amountPaisa, date, time, description, categoryId).toCore(),
            direction = paymentKind.direction,
            kind = paymentKind,
            account = account,
        )
        db.cashMovementDao().insert(link(movement, id))
    }
}
