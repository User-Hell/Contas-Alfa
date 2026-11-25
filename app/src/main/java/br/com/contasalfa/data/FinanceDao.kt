package br.com.contasalfa.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

private const val budgetTotalsQuery = """
    , pending AS (
        SELECT periods.month,
            SUM(CASE WHEN f.income = 0 THEN f.cents ELSE 0 END) AS expenseCents,
            SUM(CASE WHEN f.income = 1 THEN f.cents ELSE 0 END) AS incomeCents,
            SUM(CASE WHEN f.income = 0 THEN 1 ELSE 0 END) AS expenseCount
        FROM periods
        JOIN fixed_items f ON f.starts <= periods.month AND (f.endsBefore IS NULL OR periods.month < f.endsBefore)
        LEFT JOIN monthly_payments p ON p.month = periods.month AND p.id = f.id
        WHERE p.paid IS NOT 1
        GROUP BY periods.month
    ), first_credit AS (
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
        COALESCE(SUM(CASE WHEN t.type = 'EXPENSE' THEN t.amountCents ELSE 0 END), 0) AS spentCents,
        COALESCE(SUM(CASE WHEN t.type = 'INCOME' THEN t.amountCents ELSE 0 END), 0) AS incomeCents,
        COALESCE(
            (SELECT SUM(cents) FROM category_limits
             WHERE month = periods.month AND TRIM(name) <> '' AND name <> 'Sem categoria' COLLATE NOCASE),
            (SELECT limitCents FROM monthly_budgets WHERE month = periods.month)
        ) AS limitCents,
        COALESCE(SUM(CASE WHEN t.creditGroup IS NOT NULL THEN t.amountCents ELSE 0 END), 0) AS creditCents,
        COALESCE((SELECT expectedCents FROM credit_statements WHERE month = periods.month),
            (SELECT cents FROM recurring_statements WHERE month <= periods.month ORDER BY month DESC LIMIT 1), 0) AS expectedCents,
        COALESCE((SELECT paid FROM monthly_payments WHERE month = periods.month AND id = 'statement'),
            (SELECT paid FROM credit_statements WHERE month = periods.month), 0) AS paid,
        COALESCE((SELECT cents FROM recurring_statements WHERE month <= periods.month ORDER BY month DESC LIMIT 1), 0) > 0 AS recurringStatement,
        (SELECT targetCents FROM monthly_savings WHERE month = periods.month) AS savingsTargetCents,
        COALESCE((SELECT savedCents FROM monthly_savings WHERE month = periods.month), 0) AS savedCents,
        COALESCE(SUM(CASE WHEN t.id < 0 AND t.type = 'EXPENSE' THEN t.amountCents ELSE 0 END), 0) AS fixedSpentCents,
        COALESCE(SUM(CASE WHEN t.id < 0 AND t.type = 'EXPENSE' THEN 1 ELSE 0 END), 0) AS fixedPaidCount,
        COALESCE(MAX(pending.expenseCents), 0) AS pendingFixedCents,
        COALESCE(MAX(pending.expenseCount), 0) AS pendingFixedCount,
        COALESCE(MAX(pending.incomeCents), 0) AS pendingIncomeCents,
        (SELECT paidEpochDay FROM monthly_payments WHERE month = periods.month AND id = 'statement') AS statementPaidEpochDay,
        COALESCE((SELECT SUM(amountCents) FROM first_credit WHERE bought = periods.month), 0) AS manualFirstCents,
        COALESCE((SELECT SUM(amountCents) FROM first_credit WHERE bought = periods.month AND billed > bought), 0)
            - COALESCE((SELECT SUM(amountCents) FROM first_credit WHERE billed = periods.month AND bought < billed), 0)
            AS manualScheduleAdjustment
    FROM periods
    LEFT JOIN pending ON pending.month = periods.month
    LEFT JOIN ledger_transactions t
        ON t.dateEpochDay >= CAST(strftime('%s', periods.month || '-01') AS INTEGER) / 86400
        AND t.dateEpochDay < CAST(strftime('%s', periods.month || '-01', '+1 month') AS INTEGER) / 86400
    WHERE periods.month IS NOT NULL
    GROUP BY periods.month
    ORDER BY periods.month DESC
"""

internal data class BudgetTotals(
    val month: String,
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
    val fixedPaidCount: Int,
    val pendingFixedCents: Long,
    val pendingFixedCount: Int,
    val pendingIncomeCents: Long,
    val statementPaidEpochDay: Long?,
    val manualFirstCents: Long,
    val manualScheduleAdjustment: Long,
)

internal data class LedgerEntry(
    @Embedded val transaction: TransactionEntity,
    val pendingFixedId: String?,
)

@Dao
internal interface FinanceDao {
    @Query("SELECT * FROM transactions WHERE creditGroup IS NULL AND TRIM(description) <> '' ORDER BY dateEpochDay DESC, id DESC LIMIT 2000")
    fun observeSuggestionHistory(): Flow<List<TransactionEntity>>

    @Query("""
        SELECT id, amountCents, description, type, dateEpochDay, category, purchaseDay, creditGroup,
            NULL AS pendingFixedId
        FROM ledger_transactions
        WHERE dateEpochDay >= :startDay AND dateEpochDay < :endDay
        UNION ALL
        SELECT 0, f.cents, f.name, 'EXPENSE', :startDay, 'Fixos', NULL, NULL, f.id
        FROM fixed_items f
        LEFT JOIN monthly_payments p ON p.month = :month AND p.id = f.id
        WHERE f.income = 0 AND f.starts <= :month AND (f.endsBefore IS NULL OR :month < f.endsBefore)
            AND p.paid IS NOT 1
        ORDER BY dateEpochDay DESC, id DESC, description COLLATE NOCASE
    """)
    suspend fun monthLedger(month: String, startDay: Long, endDay: Long): List<LedgerEntry>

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
    fun observeProjection(start: String, end: String): Flow<List<BudgetTotals>>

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
        )
    """ + budgetTotalsQuery)
    fun observeHistory(currentMonth: String): Flow<List<BudgetTotals>>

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
