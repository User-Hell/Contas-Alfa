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
    val creditCents: Long,
)

internal data class BudgetTotals(
    val spentCents: Long,
    val incomeCents: Long,
    val limitCents: Long?,
    val creditCents: Long,
    val expectedCents: Long,
    val paid: Boolean,
    val savingsTargetCents: Long?,
    val savedCents: Long,
    val recurringStatement: Boolean,
    val fixedSpentCents: Long,
    val statementPaidEpochDay: Long?,
)

@Dao
internal interface FinanceDao {
    @Query("""
        SELECT * FROM ledger_transactions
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

    @Query("SELECT id FROM transactions WHERE creditGroup = :groupId ORDER BY dateEpochDay, id LIMIT 1")
    suspend fun firstInstallmentId(groupId: String): Long?

    @Query("DELETE FROM transactions WHERE creditGroup = :groupId")
    suspend fun deleteCreditGroup(groupId: String): Int

    @Insert
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Query("SELECT * FROM monthly_budgets WHERE month = :month")
    fun observeBudget(month: String): Flow<MonthlyBudgetEntity?>

    @Query("SELECT * FROM credit_statements")
    fun observeStatements(): Flow<List<CreditStatement>>

    @Query("SELECT * FROM credit_statements WHERE month = :month")
    suspend fun findStatement(month: String): CreditStatement?

    @Upsert
    suspend fun saveStatement(statement: CreditStatement)

    @Query("SELECT * FROM monthly_budgets")
    fun observeBudgets(): Flow<List<MonthlyBudgetEntity>>

    @Query("""
        SELECT dateEpochDay,
            SUM(CASE WHEN type = 'EXPENSE' THEN amountCents ELSE 0 END) AS spentCents,
            SUM(CASE WHEN type = 'INCOME' THEN amountCents ELSE 0 END) AS incomeCents,
            SUM(CASE WHEN creditGroup IS NOT NULL THEN amountCents ELSE 0 END) AS creditCents
        FROM ledger_transactions
        GROUP BY dateEpochDay
    """)
    fun observeDailyTotals(): Flow<List<TransactionTotals>>

    @Query("""
        SELECT
            COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amountCents ELSE 0 END), 0) AS spentCents,
            COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountCents ELSE 0 END), 0) AS incomeCents,
            (SELECT limitCents FROM monthly_budgets WHERE month = :month) AS limitCents,
            COALESCE(SUM(CASE WHEN creditGroup IS NOT NULL THEN amountCents ELSE 0 END), 0) AS creditCents,
            COALESCE((SELECT expectedCents FROM credit_statements WHERE month = :month),
                (SELECT cents FROM recurring_statements WHERE month <= :month ORDER BY month DESC LIMIT 1), 0) AS expectedCents,
            COALESCE((SELECT paid FROM monthly_payments WHERE month = :month AND id = 'statement'),
                (SELECT paid FROM credit_statements WHERE month = :month), 0) AS paid,
            COALESCE((SELECT cents FROM recurring_statements WHERE month <= :month ORDER BY month DESC LIMIT 1), 0) > 0 AS recurringStatement,
            (SELECT targetCents FROM monthly_savings WHERE month = :month) AS savingsTargetCents,
            COALESCE((SELECT savedCents FROM monthly_savings WHERE month = :month), 0) AS savedCents,
            COALESCE(SUM(CASE WHEN id < 0 AND type = 'EXPENSE' THEN amountCents ELSE 0 END), 0) AS fixedSpentCents,
            (SELECT paidEpochDay FROM monthly_payments WHERE month = :month AND id = 'statement') AS statementPaidEpochDay
        FROM ledger_transactions
        WHERE dateEpochDay >= :startDay AND dateEpochDay < :endDay
    """)
    fun observeSummary(month: String, startDay: Long, endDay: Long): Flow<BudgetTotals>

    @Insert
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity): Int

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransaction(id: Long): Int

    @Upsert
    suspend fun saveSavings(savings: MonthlySavings)

    @Upsert
    suspend fun saveBudget(budget: MonthlyBudgetEntity)

    @Query("DELETE FROM monthly_budgets WHERE month = :month")
    suspend fun deleteBudget(month: String)
}
