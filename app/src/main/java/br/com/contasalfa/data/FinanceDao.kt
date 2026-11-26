package br.com.contasalfa.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

private const val budgetTotalsQuery = """
    , first_credit AS (
        SELECT amountCents,
            strftime('%Y-%m', purchaseDay * 86400, 'unixepoch') AS bought,
            strftime('%Y-%m', dateEpochDay * 86400, 'unixepoch') AS billed
        FROM transactions p
        WHERE purchaseDay IS NOT NULL AND creditGroup IS NOT NULL
          AND NOT EXISTS (
              SELECT 1 FROM transactions earlier
              WHERE earlier.creditGroup = p.creditGroup AND
                (earlier.dateEpochDay < p.dateEpochDay OR (earlier.dateEpochDay = p.dateEpochDay AND earlier.id < p.id))
          )
    )
    SELECT periods.month AS month,
        COALESCE(
            (SELECT SUM(cents) FROM category_limits
             WHERE month = periods.month AND TRIM(name) <> '' AND name <> 'Sem categoria' COLLATE NOCASE),
            (SELECT limitCents FROM monthly_budgets WHERE month = periods.month)
        ) AS limitCents,
        COALESCE((SELECT expectedCents FROM credit_statements WHERE month = periods.month),
            (SELECT cents FROM recurring_statements WHERE month <= periods.month ORDER BY month DESC LIMIT 1), 0) AS expectedCents,
        COALESCE((SELECT cents FROM recurring_statements WHERE month <= periods.month ORDER BY month DESC LIMIT 1), 0) > 0 AS recurringStatement,
        (SELECT targetCents FROM monthly_savings WHERE month = periods.month) AS savingsTargetCents,
        COALESCE((SELECT savedCents FROM monthly_savings WHERE month = periods.month), 0) AS savedCents,
        COALESCE((SELECT SUM(amountCents) FROM first_credit WHERE bought = periods.month), 0) AS manualFirstCents,
        COALESCE((SELECT SUM(amountCents) FROM first_credit WHERE bought = periods.month AND billed > bought), 0)
            - COALESCE((SELECT SUM(amountCents) FROM first_credit WHERE billed = periods.month AND bought < billed), 0)
            AS manualScheduleAdjustment,
        EXISTS(SELECT 1 FROM credit_statements WHERE month = periods.month) AS hasExplicitStatement,
        (EXISTS(SELECT 1 FROM monthly_budgets WHERE month = periods.month)
            OR EXISTS(SELECT 1 FROM category_limits WHERE month = periods.month)
            OR EXISTS(SELECT 1 FROM monthly_savings WHERE month = periods.month
                AND (targetCents IS NOT NULL OR savedCents <> 0))) AS hasExplicitPlan
    FROM periods
    WHERE periods.month IS NOT NULL
    ORDER BY periods.month DESC
"""

internal data class BudgetTotals(
    val month: String,
    val limitCents: Long?,
    val expectedCents: Long,
    val savingsTargetCents: Long?,
    val savedCents: Long,
    val recurringStatement: Boolean,
    val manualFirstCents: Long,
    val manualScheduleAdjustment: Long,
    val hasExplicitStatement: Boolean,
    val hasExplicitPlan: Boolean,
)

@Dao
internal interface FinanceDao {
    @Query("SELECT * FROM transactions WHERE creditGroup IS NOT NULL ORDER BY dateEpochDay, id")
    suspend fun allCreditTransactions(): List<TransactionEntity>

    @Query("SELECT * FROM credit_statements")
    suspend fun allStatements(): List<CreditStatement>

    @Query("SELECT * FROM transactions WHERE creditGroup IS NULL AND TRIM(description) <> '' ORDER BY dateEpochDay DESC, id DESC LIMIT 2000")
    fun observeSuggestionHistory(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE creditGroup IS NULL AND dateEpochDay >= :start AND dateEpochDay < :end")
    suspend fun cashTransactions(start: Long, end: Long): List<TransactionEntity>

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

    @Query("SELECT * FROM credit_statements WHERE month = :month")
    suspend fun findStatement(month: String): CreditStatement?

    @Upsert
    suspend fun saveStatement(statement: CreditStatement)

    @Query("WITH periods(month) AS (SELECT :month) " + budgetTotalsQuery)
    fun observeSummary(month: String): Flow<BudgetTotals>

    @Query("""
        WITH RECURSIVE periods(month) AS (
            SELECT :start
            UNION ALL
            SELECT strftime('%Y-%m', month || '-01', '+1 month') FROM periods WHERE month < :end
        )
    """ + budgetTotalsQuery)
    suspend fun projectionTotals(start: String, end: String): List<BudgetTotals>

    @Query("WITH periods(month) AS (SELECT :month) " + budgetTotalsQuery)
    suspend fun monthTotals(month: String): BudgetTotals

    @Query("""
        WITH recent(n) AS (VALUES (0), (1), (2), (3), (4), (5)),
        periods(month) AS (
            SELECT strftime('%Y-%m', :currentMonth || '-01', '-' || n || ' months') FROM recent
            UNION SELECT strftime('%Y-%m', dateEpochDay * 86400, 'unixepoch') FROM ledger_transactions
            UNION SELECT strftime('%Y-%m', purchaseDay * 86400, 'unixepoch') FROM transactions WHERE purchaseDay IS NOT NULL
            UNION SELECT month FROM credit_statements
            UNION SELECT month FROM monthly_budgets
            UNION SELECT month FROM category_limits
            UNION SELECT month FROM monthly_savings
            UNION SELECT starts FROM fixed_items
            UNION SELECT month FROM recurring_statements
            UNION SELECT month FROM obligation_payments
            UNION SELECT strftime('%Y-%m', paidEpochDay * 86400, 'unixepoch') FROM obligation_payments
            UNION SELECT month FROM card_invoices
            UNION SELECT strftime('%Y-%m', paidEpochDay * 86400, 'unixepoch') FROM card_invoices
            UNION SELECT firstInvoice FROM card_purchases
        )
    """ + budgetTotalsQuery)
    suspend fun historyTotals(currentMonth: String): List<BudgetTotals>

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
