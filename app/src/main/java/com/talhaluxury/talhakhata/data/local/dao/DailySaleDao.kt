package com.talhaluxury.talhakhata.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.talhaluxury.talhakhata.data.local.entity.DailySaleEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface DailySaleDao {
    @Insert
    suspend fun insert(entity: DailySaleEntity)

    @Update
    suspend fun update(entity: DailySaleEntity)

    @Query("DELETE FROM daily_sales WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM daily_sales WHERE id = :id")
    suspend fun findById(id: String): DailySaleEntity?

    @Query(
        """
        SELECT t.*, '' AS billNumber, '' AS imagePath, c.name AS categoryName,
            (SELECT COALESCE(SUM(m.amountPaisa), 0) FROM cash_movements m WHERE m.saleId = t.id) AS paidPaisa
        FROM daily_sales t INNER JOIN categories c ON c.id = t.categoryId
        ORDER BY t.date DESC, t.time DESC, t.createdAt DESC
        """,
    )
    fun observeAll(): Flow<List<TradeRow>>

    @Query(
        """
        SELECT t.*, '' AS billNumber, '' AS imagePath, c.name AS categoryName,
            (SELECT COALESCE(SUM(m.amountPaisa), 0) FROM cash_movements m WHERE m.saleId = t.id) AS paidPaisa
        FROM daily_sales t INNER JOIN categories c ON c.id = t.categoryId
        ORDER BY t.date DESC, t.time DESC, t.createdAt DESC
        """,
    )
    suspend fun getAll(): List<TradeRow>

    @Query("SELECT COALESCE(SUM(amountPaisa), 0) FROM daily_sales WHERE date = :date")
    fun observeTotalOn(date: LocalDate): Flow<Long>

    @Query(
        """
        SELECT (SELECT COALESCE(SUM(amountPaisa), 0) FROM daily_sales)
             - (SELECT COALESCE(SUM(amountPaisa), 0) FROM cash_movements WHERE saleId IS NOT NULL)
        """,
    )
    fun observeOutstanding(): Flow<Long>
}
