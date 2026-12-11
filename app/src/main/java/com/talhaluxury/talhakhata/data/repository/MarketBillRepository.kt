package com.talhaluxury.talhakhata.data.repository

import com.talhaluxury.talhakhata.data.images.ImageStore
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

class MarketBillRepository(
    private val database: TalhaKhataDatabase,
    private val images: ImageStore,
) :
    TradeRepository(database, TradeType.MARKET_BILL, CashKind.BILL_PAYMENT) {

    private val dao = database.marketBillDao()

    override fun observeAll(): Flow<List<TradeEntry>> =
        dao.observeAll().map { rows -> rows.map { it.toEntry() } }

    override fun observeTotalOn(date: LocalDate): Flow<Long> = dao.observeTotalOn(date)

    override fun observeOutstanding(): Flow<Long> = dao.observeOutstanding()

    override suspend fun getAll(): List<TradeEntry> = dao.getAll().map { it.toEntry() }

    override suspend fun movementsFor(id: String) = database.cashMovementDao().paymentsForMarketBill(id)

    override suspend fun updateRow(id: String, draft: TradeDraft) {
        val existing = requireNotNull(dao.findById(id)) { "This entry no longer exists" }
        dao.update(
            existing.copy(
                core = draft.details.toCore().copy(createdAt = existing.core.createdAt),
                partyName = draft.partyName.trim(),
                billNumber = draft.billNumber.trim(),
                imagePath = draft.imagePath,
                // A photo's fingerprint never changes when the bill is edited.
            ),
        )
    }

    override suspend fun insert(id: String, draft: TradeDraft) {
        dao.insert(
            MarketBillEntity(
                id = id,
                core = draft.details.toCore(),
                partyName = draft.partyName.trim(),
                billNumber = draft.billNumber.trim(),
                imagePath = draft.imagePath,
                scanFingerprint = draft.scanFingerprint,
            ),
        )
    }

    override suspend fun extraDuplicateMessage(draft: TradeDraft): String? {
        if (draft.scanFingerprint.isEmpty()) return null
        val existing = dao.descriptionOfScan(draft.scanFingerprint) ?: return null
        return "This bill photo is already saved (\"$existing\"). The same bill cannot be added twice."
    }

    override suspend fun detailsOf(id: String): EntryDetails? = dao.findById(id)?.core?.toDetails()

    override suspend fun paidFor(id: String): Long = database.cashMovementDao().paidForMarketBill(id)

    override fun link(movement: CashMovementEntity, id: String) = movement.copy(marketBillId = id)

    override suspend fun deleteRow(id: String) = dao.delete(id)

    override suspend fun update(id: String, draft: TradeDraft) {
        val oldImage = dao.findById(id)?.imagePath.orEmpty()
        super.update(id, draft)
        // Only after the change is saved, so a failed save keeps the old photo.
        if (oldImage != draft.imagePath) images.delete(oldImage)
    }

    override suspend fun delete(id: String) {
        val image = dao.findById(id)?.imagePath.orEmpty()
        super.delete(id)
        images.delete(image)
    }
}
