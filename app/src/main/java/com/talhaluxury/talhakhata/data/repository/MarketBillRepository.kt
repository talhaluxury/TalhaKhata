package com.talhaluxury.talhakhata.data.repository

import com.talhaluxury.talhakhata.data.local.TalhaKhataDatabase
import com.talhaluxury.talhakhata.data.local.entity.CashMovementEntity
import com.talhaluxury.talhakhata.data.local.entity.MarketBillEntity
import com.talhaluxury.talhakhata.domain.model.CashKind
import com.talhaluxury.talhakhata.domain.model.EntryDetails
import com.talhaluxury.talhakhata.domain.model.TradeDraft
import com.talhaluxury.talhakhata.domain.model.TradeEntry
import com.talhaluxury.talhakhata.domain.model.TradeType
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MarketBillRepository(private val database: TalhaKhataDatabase) :
    TradeRepository(database, TradeType.MARKET_BILL, CashKind.BILL_PAYMENT) {

    private val dao = database.marketBillDao()

    override fun observeAll(): Flow<List<TradeEntry>> =
        dao.observeAll().map { rows -> rows.map { it.toEntry() } }

    override fun observeTotalOn(date: LocalDate): Flow<Long> = dao.observeTotalOn(date)

    override fun observeOutstanding(): Flow<Long> = dao.observeOutstanding()

    override suspend fun insert(id: String, draft: TradeDraft) {
        dao.insert(
            MarketBillEntity(
                id = id,
                core = draft.details.toCore(),
                partyName = draft.partyName.trim(),
                billNumber = draft.billNumber.trim(),
            ),
        )
    }

    override suspend fun detailsOf(id: String): EntryDetails? = dao.findById(id)?.core?.toDetails()

    override suspend fun paidFor(id: String): Long = database.cashMovementDao().paidForMarketBill(id)

    override fun link(movement: CashMovementEntity, id: String) = movement.copy(marketBillId = id)

    override suspend fun deleteRow(id: String) = dao.delete(id)
}
