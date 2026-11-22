package br.com.contasalfa.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

internal data class TransactionTotals(
    val dateEpochDay: Long,
    val spentCents: Long,
    val incomeCents: Long,
)

internal data class BudgetTotals(
    val spentCents: Long,
    val incomeCents: Long,
    val limitCents: Long?,
)

@Dao
internal interface FinanceDao {
    @Query("""
        SELECT * FROM transactions
        WHERE dateEpochDay >= :startDay AND dateEpochDay < :endDay
        ORDER BY dateEpochDay DESC, id DESC
    """)
    fun observeTransactions(startDay: Long, endDay: Long): Flow<List<TransactionEntity>>

    @Query("SELECT DISTINCT category FROM transactions ORDER BY category COLLATE NOCASE")
    fun observeCategories(): Flow<List<String>>

    @Query("""
        SELECT * FROM transactions
        WHERE id = :id OR creditGroup = (SELECT creditGroup FROM transactions WHERE id = :id)
        ORDER BY dateEpochDay, id
    """)
    fun observeTransactionGroup(id: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun findTransaction(id: Long): TransactionEntity?

    @Query("DELETE FROM transactions WHERE creditGroup = :groupId")
    suspend fun deleteCreditGroup(groupId: String): Int

    @Insert
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Query("SELECT * FROM monthly_budgets WHERE month = :month")
    fun observeBudget(month: String): Flow<MonthlyBudgetEntity?>

    @Query("SELECT * FROM monthly_budgets")
    fun observeBudgets(): Flow<List<MonthlyBudgetEntity>>

    @Query("""
        SELECT dateEpochDay,
            SUM(CASE WHEN type = 'EXPENSE' THEN amountCents ELSE 0 END) AS spentCents,
            SUM(CASE WHEN type = 'INCOME' THEN amountCents ELSE 0 END) AS incomeCents
        FROM transactions
        GROUP BY dateEpochDay
    """)
    fun observeDailyTotals(): Flow<List<TransactionTotals>>

    @Query("""
        SELECT
            COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amountCents ELSE 0 END), 0) AS spentCents,
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountCents ELSE 0 END), 0) AS incomeCents,
            (SELECT limitCents FROM monthly_budgets WHERE month = :month) AS limitCents
        FROM transactions
        WHERE dateEpochDay >= :startDay AND dateEpochDay < :endDay
    """)
    fun observeSummary(month: String, startDay: Long, endDay: Long): Flow<BudgetTotals>

    @Insert
    suspend fun insertTransaction(transaction: TransactionEntity)

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity): Int

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransaction(id: Long): Int

    @Upsert
    suspend fun saveBudget(budget: MonthlyBudgetEntity)

    @Query("DELETE FROM monthly_budgets WHERE month = :month")
    suspend fun deleteBudget(month: String)
}
