package br.com.contasalfa.data

import android.database.sqlite.SQLiteDatabase
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.YearMonth
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlanningMigrationTest {
    @Test
    fun preservesExistingRecordsAndImportsPlanningOnlyOnce() = runBlocking {
        withTimeout(30_000) {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val directory = File(context.cacheDir, UUID.randomUUID().toString()).apply { mkdirs() }
            val legacy = File(directory, "legacy.db")
            val month = YearMonth.of(2025, 11)
            val day = month.atDay(5).toEpochDay()
            SQLiteDatabase.openOrCreateDatabase(legacy, null).use { db ->
                db.execSQL("CREATE TABLE transactions (amountCents INTEGER NOT NULL, description TEXT NOT NULL, type TEXT NOT NULL, dateEpochDay INTEGER NOT NULL, category TEXT NOT NULL, id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, purchaseDay INTEGER, creditGroup TEXT)")
                db.execSQL("CREATE INDEX index_transactions_dateEpochDay ON transactions (dateEpochDay)")
                db.execSQL("CREATE TABLE monthly_budgets (month TEXT NOT NULL PRIMARY KEY, limitCents INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE credit_statements (month TEXT NOT NULL PRIMARY KEY, expectedCents INTEGER NOT NULL, paid INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE monthly_savings (month TEXT NOT NULL PRIMARY KEY, targetCents INTEGER, savedCents INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE shopping_items (name TEXT NOT NULL, kind TEXT NOT NULL, price INTEGER, category TEXT NOT NULL, priority TEXT NOT NULL, platform TEXT NOT NULL, link TEXT NOT NULL, notes TEXT NOT NULL, status TEXT NOT NULL, expenseId INTEGER, id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL)")
                db.execSQL("INSERT INTO transactions VALUES (1200, 'Feira', 'EXPENSE', $day, 'Mercado', 1, NULL, NULL)")
                db.execSQL("INSERT INTO monthly_budgets VALUES ('$month', 90000)")
                db.execSQL("INSERT INTO credit_statements VALUES ('$month', 4000, 1)")
                db.execSQL("INSERT INTO monthly_savings VALUES ('$month', 10000, 5000)")
                db.execSQL("INSERT INTO shopping_items VALUES ('Fone', 'WISH', NULL, '', 'MEDIUM', '', '', '', 'WANTED', NULL, 1)")
                db.version = 4
            }
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            val dataStore = PreferenceDataStoreFactory.create(scope = scope) { File(directory, "old.preferences_pb") }
            val prefs = PreferencesRepository(dataStore)
            dataStore.edit {
                it[longPreferencesKey("category_limit_${month}_Mercado")] = 30000L
                it[stringPreferencesKey("fixed_item_aluguel")] =
                    """{"name":"Aluguel","cents":75000,"income":false,"month":"$month","endsBefore":"2026-01"}"""
                it[booleanPreferencesKey("fixed_paid_${month}_aluguel")] = true
            }

            val db = Room.databaseBuilder(context, ContasAlfaDatabase::class.java, legacy.absolutePath)
                .addMigrations(migrateFinance4To5, migrateFinance5To6, migrateFinance6To7, migrateFinance7To8, migrateFinance8To9, migrateFinance9To10, migrateFinance10To11, migrateFinance11To12, migrateFinance12To13, migrateFinance13To14, migrateFinance14To15, migrateFinance15To16, migrateFinance16To17, migrateFinance17To18, migrateFinance18To19, migrateFinance19To20, migrateFinance20To21, migrateFinance21To22, migrateFinance22To23, migrateFinance23To24, migrateFinance24To25, migrateFinance25To26, migrateFinance26To27, migrateFinance27To28, migrateFinance28To29, migrateFinance29To30).build()
            try {
                val legacyItem = ShoppingRepository(db).items.first().single()
                assertEquals("Fone", legacyItem.name)
                assertEquals(ListKind.WISH, legacyItem.kind)
                assertEquals(ListStatus.OPEN, legacyItem.status)
                assertEquals(ListPriority.MEDIUM, legacyItem.priority)
                val finance = FinanceRepository(db)
                val planning = PlanningRepository(db, prefs)
                assertEquals(30000L, planning.limits(month).first().single().cents)
                assertTrue(planning.commitments(month).first().single().settled)
                assertFalse(planning.commitments(month.plusMonths(1)).first().single().settled)
                assertTrue(planning.commitments(month.plusMonths(2)).first().isEmpty())
                val summary = finance.observeSummary(month).first()
                assertEquals(30000L, summary.limitCents)
                assertEquals(5000L, summary.savedCents)
                assertTrue(summary.creditPaid)
                assertEquals(80200L, summary.spentCents)
                assertEquals(75000L, summary.fixedSpentCents)
                val ledger = finance.observeTransactions(month).first()
                assertEquals(3, ledger.size)
                assertEquals(75000L, ledger.single { it.description == "Aluguel" }.amountCents)
                assertEquals(4000L, ledger.single { it.id == STATEMENT_LEDGER_ID }.amountCents)
                db.openHelper.readableDatabase.query("SELECT name FROM shopping_items WHERE id = 1").use {
                    assertTrue(it.moveToFirst())
                    assertEquals("Fone", it.getString(0))
                }
                planning.saveLimits(month, listOf(CategoryLimitChange("Mercado", "Feira", 35000L, LimitIcon.GROCERIES)))
                assertEquals("Feira", finance.observeTransactions(month).first().single { it.id == 1L }.category)
                planning.saveLimits(month, listOf(CategoryLimitChange("Feira", "Feira", null, LimitIcon.GROCERIES)))
                assertTrue(PlanningRepository(db, prefs).limits(month).first().isEmpty())
                assertEquals(1200L, finance.observeTransactions(month).first().single { it.id == 1L }.amountCents)
            } finally {
                db.close()
                scope.cancel()
            }
        }
    }

    @Test
    fun projectsInstallmentAndBillByDueMonthAndStoresPaymentsIndependently() = runBlocking {
        withTimeout(30_000) {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = Room.inMemoryDatabaseBuilder(context, ContasAlfaDatabase::class.java).build()
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            val prefs = PreferencesRepository(PreferenceDataStoreFactory.create(scope = scope) {
                File(context.cacheDir, "${UUID.randomUUID()}.preferences_pb")
            })
            try {
                val finance = FinanceRepository(db)
                val planning = PlanningRepository(db, prefs)
                val november = YearMonth.of(2025, 11)
                val december = november.plusMonths(1)
                val january = december.plusMonths(1)
                finance.saveTransaction(
                    TransactionEntity(12000, "Tênis", TransactionType.EXPENSE, november.atDay(23).toEpochDay(), ""),
                    december.atDay(10), 2,
                )
                finance.saveStatement(december, 8000, recurring = true)
                assertEquals(0L, finance.observeSummary(november).first().spentCents)
                assertTrue(planning.commitments(november).first().isEmpty())
                val first = planning.commitments(december).first().single()
                assertEquals("1/2", first.installment)
                assertEquals("2/2", planning.commitments(january).first().single().installment)
                assertEquals(0L, finance.observeSummary(december).first().spentCents)
                assertEquals(8000L, finance.observeSummary(december).first().statementOutstandingCents)
                assertEquals(8000L, finance.observeSummary(january).first().statementOutstandingCents)
                planning.setPaid(december, first.id, true)
                assertTrue(planning.commitments(december).first().single().settled)
                assertFalse(finance.observeSummary(december).first().creditPaid)
                finance.setStatementPaid(december, true)
                assertTrue(finance.observeSummary(december).first().creditPaid)
                assertFalse(finance.observeSummary(january).first().creditPaid)
                finance.saveStatement(january, 0L, recurring = false)
                assertEquals(6000L, finance.observeSummary(january).first().statementOutstandingCents)
                assertEquals(0L, finance.observeSummary(january.plusMonths(1)).first().spentCents)
            } finally {
                db.close()
                scope.cancel()
            }
        }
    }
}
