package com.talhaluxury.talhakhata.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.talhaluxury.talhakhata.data.local.entity.BusinessExpenseEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface BusinessExpenseDao {
    @Insert
    suspend fun insert(entity: BusinessExpenseEntity)

    @Update
    suspend fun update(entity: BusinessExpenseEntity)

    @Query("DELETE FROM business_expenses WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM business_expenses WHERE id = :id")
    suspend fun findById(id: String): BusinessExpenseEntity?

    @Query(
        """
        SELECT t.*, '' AS billNumber, '' AS imagePath, c.name AS categoryName,
            (SELECT COALESCE(SUM(m.amountPaisa), 0) FROM cash_movements m WHERE m.expenseId = t.id) AS paidPaisa
        FROM business_expenses t INNER JOIN categories c ON c.id = t.categoryId
        ORDER BY t.date DESC, t.time DESC, t.createdAt DESC
        """,
    )
    fun observeAll(): Flow<List<TradeRow>>

    @Query(
        """
        SELECT t.*, '' AS billNumber, '' AS imagePath, c.name AS categoryName,
            (SELECT COALESCE(SUM(m.amountPaisa), 0) FROM cash_movements m WHERE m.expenseId = t.id) AS paidPaisa
        FROM business_expenses t INNER JOIN categories c ON c.id = t.categoryId
        ORDER BY t.date DESC, t.time DESC, t.createdAt DESC
        """,
    )
    suspend fun getAll(): List<TradeRow>

    @Query("SELECT COALESCE(SUM(amountPaisa), 0) FROM business_expenses WHERE date = :date")
    fun observeTotalOn(date: LocalDate): Flow<Long>

    @Query(
        """
        SELECT (SELECT COALESCE(SUM(amountPaisa), 0) FROM business_expenses)
             - (SELECT COALESCE(SUM(amountPaisa), 0) FROM cash_movements WHERE expenseId IS NOT NULL)
        """,
    )
    fun observeOutstanding(): Flow<Long>
}
