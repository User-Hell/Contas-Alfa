package br.com.contasalfa.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Embedded
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

private const val monthlyLimitsQuery =
    "SELECT * FROM category_limits WHERE month = :month AND TRIM(name) <> '' " +
        "AND name <> 'Sem categoria' COLLATE NOCASE ORDER BY name COLLATE NOCASE"

internal data class InstallmentDue(
    val id: Long,
    val creditGroup: String,
    val description: String,
    val category: String,
    val amountCents: Long,
    val number: Int,
    val count: Int,
)

internal data class RecordedMarker(val rowId: Long, @Embedded val data: MonthlyPayment)

internal data class RecordedPayment(val rowId: Long, @Embedded val data: ObligationPaymentRow)

@Dao
internal interface PlanningDao {
    @Query("SELECT * FROM fixed_items ORDER BY name COLLATE NOCASE")
    suspend fun allFixed(): List<FixedItem>

    @Query("SELECT rowid AS rowId, * FROM monthly_payments")
    suspend fun allPayments(): List<RecordedMarker>

    @Query("SELECT rowid AS rowId, * FROM obligation_payments ORDER BY paidEpochDay, rowid")
    suspend fun recordedPayments(): List<RecordedPayment>

    @Upsert
    suspend fun saveRecordedPayment(payment: ObligationPaymentRow)

    @Query("DELETE FROM obligation_payments WHERE month = :month AND id = :id AND paidEpochDay = :date")
    suspend fun deleteRecordedPayment(month: String, id: String, date: Long)

    @Query("DELETE FROM obligation_payments WHERE id LIKE :idPrefix")
    suspend fun deletePaymentsForCredit(idPrefix: String)

    @Query("DELETE FROM monthly_payments WHERE id LIKE :idPrefix")
    suspend fun deleteMarkersForCredit(idPrefix: String)

    @Query("SELECT * FROM recurring_statements ORDER BY month")
    suspend fun allRecurringStatements(): List<RecurringStatement>

    @Query("SELECT * FROM category_limit_rules WHERE month <= :month ORDER BY month")
    suspend fun limitRulesThrough(month: String): List<CategoryLimitRule>

    @Query("SELECT * FROM category_limit_rules WHERE month = :month")
    suspend fun limitRulesAt(month: String): List<CategoryLimitRule>

    @Query("SELECT * FROM category_limits WHERE month BETWEEN :start AND :end")
    suspend fun limitOverrides(start: String, end: String): List<CategoryLimit>

    @Upsert
    suspend fun saveLimitRule(rule: CategoryLimitRule)

    @Query("DELETE FROM category_limit_rules WHERE month = :month AND name = :name COLLATE NOCASE")
    suspend fun deleteLimitRule(month: String, name: String)

    @Query(monthlyLimitsQuery)
    suspend fun monthLimits(month: String): List<CategoryLimit>

    @Query("SELECT DISTINCT name FROM category_limits WHERE TRIM(name) <> '' AND name <> 'Sem categoria' COLLATE NOCASE ORDER BY name COLLATE NOCASE")
    fun categoryNames(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM category_limits WHERE month = :month AND name = :name COLLATE NOCASE)")
    suspend fun limitExists(month: String, name: String): Boolean

    @Upsert
    suspend fun saveLimit(limit: CategoryLimit)

    @Query("DELETE FROM category_limits WHERE month = :month AND name = :name")
    suspend fun deleteLimit(month: String, name: String)

    @Query("""
        UPDATE transactions SET category = :name
        WHERE dateEpochDay >= :start AND dateEpochDay < :end AND category = :previous COLLATE NOCASE
    """)
    suspend fun renameTransactionCategory(previous: String, name: String, start: Long, end: Long)

    @Query("""
        SELECT * FROM fixed_items WHERE starts <= :month AND (endsBefore IS NULL OR :month < endsBefore)
        ORDER BY name COLLATE NOCASE
    """)
    fun fixed(month: String): Flow<List<FixedItem>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun importFixed(items: List<FixedItem>)

    @Insert
    suspend fun addFixed(item: FixedItem)

    @Query("DELETE FROM fixed_items WHERE id = :id")
    suspend fun removeFixedRegistration(id: String): Int

    @Query("UPDATE fixed_items SET note = :note, symbol = :symbol, colorRgb = :colorRgb WHERE id = :id")
    suspend fun updateFixedAppearance(id: String, note: String?, symbol: String?, colorRgb: Int?): Int

    @Query("UPDATE fixed_items SET subscription = :enabled WHERE id = :id")
    suspend fun setSubscription(id: String, enabled: Boolean?)

    @Query("UPDATE fixed_items SET endsBefore = :month WHERE id = :id AND (endsBefore IS NULL OR endsBefore > :month)")
    suspend fun endFixed(month: String, id: String): Int

    @Query("SELECT * FROM fixed_items WHERE id = :id")
    suspend fun findFixed(id: String): FixedItem?

    @Query("SELECT * FROM fixed_amount_revisions ORDER BY month DESC")
    suspend fun allFixedAmountRevisions(): List<FixedAmountRevision>

    @Upsert
    suspend fun saveFixedAmountRevision(revision: FixedAmountRevision)

    @Query("UPDATE fixed_items SET endsBefore = :previous WHERE id = :id AND endsBefore = :month")
    suspend fun restoreFixed(id: String, month: String, previous: String?)

    @Query("SELECT * FROM monthly_payments WHERE month = :month AND paid = 1")
    fun paid(month: String): Flow<List<MonthlyPayment>>

    @Query("""
        SELECT * FROM monthly_payments WHERE month = :month AND id = :id
    """)
    suspend fun findPayment(month: String, id: String): MonthlyPayment?

    @Upsert
    suspend fun savePayment(payment: MonthlyPayment)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun importLimits(items: List<CategoryLimit>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun importPayments(items: List<MonthlyPayment>)

    @Query("""
        SELECT t.id, t.creditGroup, t.description, t.category, t.amountCents,
            (SELECT COUNT(*) FROM transactions p WHERE p.creditGroup = t.creditGroup
             AND (p.dateEpochDay < t.dateEpochDay OR (p.dateEpochDay = t.dateEpochDay AND p.id <= t.id))) AS number,
            g.count
        FROM transactions t
        JOIN (SELECT creditGroup, COUNT(*) AS count FROM transactions WHERE creditGroup IS NOT NULL
              GROUP BY creditGroup HAVING COUNT(*) > 1) g ON t.creditGroup = g.creditGroup
        WHERE t.creditGroup IS NOT NULL AND t.dateEpochDay >= :start AND t.dateEpochDay < :end
        ORDER BY t.dateEpochDay, t.id
    """)
    fun installments(start: Long, end: Long): Flow<List<InstallmentDue>>

    @Query("SELECT COALESCE((SELECT cents FROM recurring_statements WHERE month <= :month ORDER BY month DESC LIMIT 1), 0)")
    suspend fun recurringAmount(month: String): Long

    @Upsert
    suspend fun saveRecurring(statement: RecurringStatement)

    @Query("SELECT * FROM recurring_statements ORDER BY month")
    fun recurringStatements(): Flow<List<RecurringStatement>>
}
