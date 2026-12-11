package com.talhaluxury.talhakhata.data.repository

import com.talhaluxury.talhakhata.data.local.TalhaKhataDatabase
import com.talhaluxury.talhakhata.data.local.entity.CashMovementEntity
import com.talhaluxury.talhakhata.data.local.entity.BusinessExpenseEntity
import com.talhaluxury.talhakhata.domain.model.CashKind
import com.talhaluxury.talhakhata.domain.model.EntryDetails
import com.talhaluxury.talhakhata.domain.model.TradeDraft
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import com.talhaluxury.talhakhata.domain.model.TradeType
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ExpenseRepository(private val database: TalhaKhataDatabase) :
    TradeRepository(database, TradeType.EXPENSE, CashKind.EXPENSE_PAYMENT) {

    private val dao = database.businessExpenseDao()

    override fun observeAll(): Flow<List<TradeEntry>> =
        dao.observeAll().map { rows -> rows.map { it.toEntry() } }

    override fun observeTotalOn(date: LocalDate): Flow<Long> = dao.observeTotalOn(date)

    override fun observeOutstanding(): Flow<Long> = dao.observeOutstanding()

    override suspend fun getAll(): List<TradeEntry> = dao.getAll().map { it.toEntry() }

    override suspend fun movementsFor(id: String) = database.cashMovementDao().paymentsForExpense(id)

    override suspend fun updateRow(id: String, draft: TradeDraft) {
        val existing = requireNotNull(dao.findById(id)) { "This entry no longer exists" }
        dao.update(
            existing.copy(
                core = draft.details.toCore().copy(createdAt = existing.core.createdAt),
                partyName = draft.partyName.trim(),
            ),
        )
    }

    override suspend fun insert(id: String, draft: TradeDraft) {
        dao.insert(
            BusinessExpenseEntity(
                id = id,
                core = draft.details.toCore(),
                partyName = draft.partyName.trim(),
            ),
        )
    }

    override suspend fun detailsOf(id: String): EntryDetails? = dao.findById(id)?.core?.toDetails()

    override suspend fun paidFor(id: String): Long = database.cashMovementDao().paidForExpense(id)

    override fun link(movement: CashMovementEntity, id: String) = movement.copy(expenseId = id)

    override suspend fun deleteRow(id: String) = dao.delete(id)
}
