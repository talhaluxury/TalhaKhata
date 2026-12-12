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
import com.talhaluxury.talhakhata.domain.rules.DuplicateCheck
import com.talhaluxury.talhakhata.domain.rules.DuplicateDetector
import com.talhaluxury.talhakhata.domain.rules.Payment
import com.talhaluxury.talhakhata.domain.rules.PaymentChange
import com.talhaluxury.talhakhata.domain.rules.PaymentPlan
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

    protected abstract suspend fun getAll(): List<TradeEntry>
    protected abstract suspend fun insert(id: String, draft: TradeDraft)
    protected abstract suspend fun updateRow(id: String, draft: TradeDraft)
    protected abstract suspend fun movementsFor(id: String): List<CashMovementEntity>
    protected abstract suspend fun detailsOf(id: String): EntryDetails?
    protected abstract suspend fun paidFor(id: String): Long
    protected abstract fun link(movement: CashMovementEntity, id: String): CashMovementEntity
    protected abstract suspend fun deleteRow(id: String)

    /** One entry with its payments, for the edit form. */
    suspend fun load(id: String): Pair<TradeEntry, List<Payment>>? {
        val entry = getAll().firstOrNull { it.id == id } ?: return null
        return entry to movementsFor(id).map { it.toPayment() }
    }

    /** A reason to refuse that only this kind of entry knows about (for example, the same scanned photo). */
    protected open suspend fun extraDuplicateMessage(draft: TradeDraft): String? = null

    suspend fun duplicateCheck(draft: TradeDraft, editingId: String? = null): DuplicateCheck {
        extraDuplicateMessage(draft)?.let { return DuplicateCheck.Block(it) }
        return DuplicateDetector.check(type, draft, getAll(), editingId)
    }

    /** Saves the transaction and its immediate payment together, or neither. */
    suspend fun add(draft: TradeDraft): String {
        EntryValidator.validate(type, draft)?.let { throw IllegalArgumentException(it) }
        return db.withTransaction {
            val category = db.categoryDao().findById(draft.details.categoryId)
            require(category?.type == type.categoryType) { "Category does not belong to ${type.title}" }
            refuseCertainDuplicate(draft, null)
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

    /** Changes an entry and keeps its cash book records consistent, all or nothing. */
    open suspend fun update(id: String, draft: TradeDraft) {
        // With several payments the paid amount is not edited here, so do not validate it.
        val several = movementsFor(id).size > 1
        val checked = if (several) draft.copy(paidNowPaisa = 0) else draft
        EntryValidator.validate(type, checked)?.let { throw IllegalArgumentException(it) }
        db.withTransaction {
            val category = db.categoryDao().findById(draft.details.categoryId)
            require(category?.type == type.categoryType) { "Category does not belong to ${type.title}" }
            refuseCertainDuplicate(draft, id)
            val old = requireNotNull(detailsOf(id)) { "This entry no longer exists" }
            val movements = movementsFor(id)
            // Stored times have no seconds; compare like with like.
            val time = draft.details.time.withSecond(0).withNano(0)
            val newDraft = draft.copy(details = draft.details.copy(time = time))
            val change = PaymentPlan.forEdit(movements.map { it.toPayment() }, old, newDraft)

            updateRow(id, newDraft)

            val description = draft.details.description.trim()
            val now = System.currentTimeMillis()
            val dao = db.cashMovementDao()
            movements.forEach {
                dao.update(it.copy(core = it.core.copy(description = description, updatedAt = now)))
            }
            when (change) {
                PaymentChange.Keep -> Unit
                is PaymentChange.Delete -> dao.delete(change.id)
                is PaymentChange.Insert -> change.payment.let {
                    addMovement(id, it.amountPaisa, it.date, it.time, description, it.account)
                }
                is PaymentChange.Update -> {
                    val payment = change.payment
                    val current = movements.first { it.id == payment.id }
                    dao.update(
                        current.copy(
                            core = current.core.copy(
                                amountPaisa = payment.amountPaisa,
                                date = payment.date,
                                time = payment.time,
                                description = description,
                                updatedAt = now,
                            ),
                            account = payment.account,
                        ),
                    )
                }
            }
        }
    }

    private suspend fun refuseCertainDuplicate(draft: TradeDraft, editingId: String?) {
        val duplicate = duplicateCheck(draft, editingId)
        if (duplicate is DuplicateCheck.Block) throw IllegalArgumentException(duplicate.message)
    }

    private fun CashMovementEntity.toPayment() =
        Payment(id, core.amountPaisa, core.date, core.time, account)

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
    open suspend fun delete(id: String) = deleteRow(id)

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
