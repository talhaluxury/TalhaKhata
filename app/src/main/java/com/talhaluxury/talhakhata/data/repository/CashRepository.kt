package com.talhaluxury.talhakhata.data.repository

import androidx.room.withTransaction
import com.talhaluxury.talhakhata.data.local.DefaultCategories
import com.talhaluxury.talhakhata.data.local.TalhaKhataDatabase
import com.talhaluxury.talhakhata.data.local.entity.CashMovementEntity
import com.talhaluxury.talhakhata.domain.model.CashDraft
import com.talhaluxury.talhakhata.domain.model.CashEntry
import com.talhaluxury.talhakhata.domain.model.CategoryType
import com.talhaluxury.talhakhata.domain.validation.EntryValidator
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CashRepository(private val db: TalhaKhataDatabase) {
    private val dao = db.cashMovementDao()

    fun observeAll(): Flow<List<CashEntry>> = dao.observeAll().map { rows ->
        rows.map {
            CashEntry(
                id = it.movement.id,
                details = it.movement.core.toDetails(),
                categoryName = it.categoryName,
                kind = it.movement.kind,
                account = it.movement.account,
                linkedId = it.movement.saleId ?: it.movement.marketBillId ?: it.movement.expenseId,
            )
        }
    }

    /** Money that is not a payment of a sale, bill or expense (owner money, opening balance). */
    suspend fun addManual(draft: CashDraft) {
        EntryValidator.validate(draft.details)?.let { throw IllegalArgumentException(it) }
        require(draft.kind.isManual) { "Payments are recorded from the sale, bill or expense" }
        db.withTransaction {
            val category = db.categoryDao().findById(draft.details.categoryId)
            require(
                category?.type == CategoryType.CASH && category.id !in DefaultCategories.systemIds,
            ) { "Choose a cash category" }
            dao.insert(
                CashMovementEntity(
                    id = UUID.randomUUID().toString(),
                    core = draft.details.toCore(),
                    direction = draft.kind.direction,
                    kind = draft.kind,
                    account = draft.account,
                ),
            )
        }
    }

    /** Only manual movements are edited here; payments are edited through their transaction. */
    suspend fun updateManual(id: String, draft: CashDraft) {
        EntryValidator.validate(draft.details)?.let { throw IllegalArgumentException(it) }
        require(draft.kind.isManual) { "Payments are recorded from the sale, bill or expense" }
        db.withTransaction {
            val existing = requireNotNull(dao.findById(id)) { "This entry no longer exists" }
            require(existing.kind.isManual) { "Payments are edited from the sale, bill or expense" }
            val category = db.categoryDao().findById(draft.details.categoryId)
            require(
                category?.type == CategoryType.CASH && category.id !in DefaultCategories.systemIds,
            ) { "Choose a cash category" }
            dao.update(
                existing.copy(
                    core = draft.details.toCore().copy(createdAt = existing.core.createdAt),
                    direction = draft.kind.direction,
                    kind = draft.kind,
                    account = draft.account,
                ),
            )
        }
    }

    suspend fun delete(id: String) = dao.delete(id)
}
