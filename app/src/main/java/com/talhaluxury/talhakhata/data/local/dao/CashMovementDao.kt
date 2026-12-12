package com.talhaluxury.talhakhata.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.talhaluxury.talhakhata.data.local.entity.CashMovementEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface CashMovementDao {
    @Insert
    suspend fun insert(entity: CashMovementEntity)

    @Update
    suspend fun update(entity: CashMovementEntity)

    @Query("SELECT * FROM cash_movements WHERE id = :id")
    suspend fun findById(id: String): CashMovementEntity?

    @Query("SELECT * FROM cash_movements WHERE saleId = :id ORDER BY date, time")
    suspend fun paymentsForSale(id: String): List<CashMovementEntity>

    @Query("SELECT * FROM cash_movements WHERE marketBillId = :id ORDER BY date, time")
    suspend fun paymentsForMarketBill(id: String): List<CashMovementEntity>

    @Query("SELECT * FROM cash_movements WHERE expenseId = :id ORDER BY date, time")
    suspend fun paymentsForExpense(id: String): List<CashMovementEntity>

    @Query("DELETE FROM cash_movements WHERE id = :id")
    suspend fun delete(id: String)

    @Query(
        """
        SELECT m.*, c.name AS categoryName
        FROM cash_movements m INNER JOIN categories c ON c.id = m.categoryId
        ORDER BY m.date DESC, m.time DESC, m.createdAt DESC
        """,
    )
    fun observeAll(): Flow<List<CashRow>>

    @Query("SELECT COALESCE(SUM(amountPaisa), 0) FROM cash_movements WHERE saleId = :id")
    suspend fun paidForSale(id: String): Long

    @Query("SELECT COALESCE(SUM(amountPaisa), 0) FROM cash_movements WHERE marketBillId = :id")
    suspend fun paidForMarketBill(id: String): Long

    @Query("SELECT COALESCE(SUM(amountPaisa), 0) FROM cash_movements WHERE expenseId = :id")
    suspend fun paidForExpense(id: String): Long

    /** An opening balance is a starting position, not money received that day. */
    @Query(
        """
        SELECT COALESCE(SUM(amountPaisa), 0) FROM cash_movements
        WHERE date = :date AND direction = 'IN' AND kind != 'OPENING_BALANCE'
        """,
    )
    fun observeMoneyInOn(date: LocalDate): Flow<Long>

    @Query("SELECT COALESCE(SUM(amountPaisa), 0) FROM cash_movements WHERE date = :date AND direction = 'OUT'")
    fun observeMoneyOutOn(date: LocalDate): Flow<Long>

    @Query(
        """
        SELECT account, SUM(CASE WHEN direction = 'IN' THEN amountPaisa ELSE -amountPaisa END) AS balancePaisa
        FROM cash_movements GROUP BY account
        """,
    )
    fun observeBalances(): Flow<List<AccountBalanceRow>>
}
