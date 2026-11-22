package br.com.contasalfa.data

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {
    @Query("""
        SELECT * FROM transactions
        WHERE dateEpochDay >= :startDay AND dateEpochDay < :endDay
        ORDER BY dateEpochDay DESC, id DESC
    """)
    fun observeTransactions(startDay: Long, endDay: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM monthly_budgets WHERE month = :month")
    fun observeBudget(month: String): Flow<MonthlyBudgetEntity?>
}
