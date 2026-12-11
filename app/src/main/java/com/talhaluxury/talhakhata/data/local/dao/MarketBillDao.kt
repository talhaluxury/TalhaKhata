package com.talhaluxury.talhakhata.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RewriteQueriesToDropUnusedColumns
import androidx.room.Update
import com.talhaluxury.talhakhata.data.local.entity.MarketBillEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
@RewriteQueriesToDropUnusedColumns
interface MarketBillDao {
    @Insert
    suspend fun insert(entity: MarketBillEntity)

    @Update
    suspend fun update(entity: MarketBillEntity)

    @Query("DELETE FROM market_bills WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM market_bills WHERE id = :id")
    suspend fun findById(id: String): MarketBillEntity?

    /** The description of the bill already saved from this photo, if any. */
    @Query("SELECT description FROM market_bills WHERE scanFingerprint = :fingerprint AND scanFingerprint != '' LIMIT 1")
    suspend fun descriptionOfScan(fingerprint: String): String?

    @Query(
        """
        SELECT t.*, c.name AS categoryName,
            (SELECT COALESCE(SUM(m.amountPaisa), 0) FROM cash_movements m WHERE m.marketBillId = t.id) AS paidPaisa
        FROM market_bills t INNER JOIN categories c ON c.id = t.categoryId
        ORDER BY t.date DESC, t.time DESC, t.createdAt DESC
        """,
    )
    fun observeAll(): Flow<List<TradeRow>>

    @Query(
        """
        SELECT t.*, c.name AS categoryName,
            (SELECT COALESCE(SUM(m.amountPaisa), 0) FROM cash_movements m WHERE m.marketBillId = t.id) AS paidPaisa
        FROM market_bills t INNER JOIN categories c ON c.id = t.categoryId
        ORDER BY t.date DESC, t.time DESC, t.createdAt DESC
        """,
    )
    suspend fun getAll(): List<TradeRow>

    @Query("SELECT COALESCE(SUM(amountPaisa), 0) FROM market_bills WHERE date = :date")
    fun observeTotalOn(date: LocalDate): Flow<Long>

    @Query(
        """
        SELECT (SELECT COALESCE(SUM(amountPaisa), 0) FROM market_bills)
             - (SELECT COALESCE(SUM(amountPaisa), 0) FROM cash_movements WHERE marketBillId IS NOT NULL)
        """,
    )
    fun observeOutstanding(): Flow<Long>
}
