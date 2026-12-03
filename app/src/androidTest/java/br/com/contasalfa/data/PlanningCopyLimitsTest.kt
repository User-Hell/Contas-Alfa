package br.com.contasalfa.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.YearMonth
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlanningCopyLimitsTest {
    @Test
    fun recurringLimitCanBeStoppedWithoutChangingPreviousMonths() = runBlocking {
        withPlanning { planning ->
            val december = YearMonth.of(2025, 12)
            val january = december.plusMonths(1)
            planning.saveLimits(december, listOf(
                CategoryLimitChange(null, "Mercado", 20_000, LimitIcon.GROCERIES, recurring = true, carry = true),
            ))
            val carried = planning.limits(january).first().single()
            assertEquals(20_000L, carried.baseCents)
            assertEquals(40_000L, carried.cents)
            planning.saveLimits(january, listOf(
                CategoryLimitChange("Mercado", "Mercado", null, LimitIcon.GROCERIES, recurring = true),
            ))
            assertTrue(planning.limits(january).first().isEmpty())
            assertEquals(20_000L, planning.limits(december).first().single().cents)
        }
    }

    @Test
    fun rolloverAndPlanningShareCustomCompetenceAfterPaymentCorrection() = runBlocking {
        withStorage { database, preferences ->
            preferences.setFinancialMonthStart(25)
            val planning = PlanningRepository(database, preferences)
            val finance = FinanceRepository(database)
            val december = YearMonth.of(2025, 12)
            val january = december.plusMonths(1)
            planning.saveLimits(december, listOf(
                CategoryLimitChange(null, "Mercado", 10_000, LimitIcon.GROCERIES, recurring = true, carry = true),
            ))
            fun expense(cents: Long, day: Int) = TransactionEntity(cents, "Compra", TransactionType.EXPENSE,
                january.atDay(day).toEpochDay(), "Mercado")
            val corrected = finance.saveTransaction(expense(3_000, 24), null, 1)
            finance.saveTransaction(expense(2_000, 25), null, 1)
            assertEquals(17_000L, planning.limits(january).first().single().cents)
            assertEquals(17_000L, finance.observeLedger(january, 25).first().summary.limitCents)
            assertEquals(2_000L, finance.observeLedger(january, 25).first().summary.categoryLimitUsedCents)
            finance.saveTransaction(expense(4_000, 24).copy(id = corrected), null, 1)
            assertEquals(16_000L, planning.limits(january).first().single().cents)
            finance.deleteTransaction(corrected)
            assertEquals(20_000L, finance.observeLedger(january, 25).first().summary.limitCents)
        }
    }

    @Test
    fun copiesSelectedLimitsAcrossYearsKeepingExistingValuesAndIcons() = runBlocking {
        withPlanning { planning ->
            val december = YearMonth.of(2025, 12)
            val january = december.plusMonths(1)
            planning.saveLimits(december, listOf(
                limit("Saúde", 15_000L, LimitIcon.HEALTH),
                limit("Lazer", 7_000L, LimitIcon.LEISURE),
                limit("Mercado", 60_000L, LimitIcon.GROCERIES),
            ))
            val existingHealth = "SAU\u0301DE"
            planning.saveLimits(january, listOf(limit(existingHealth, 23_000L, LimitIcon.GENERAL)))

            assertEquals(1, planning.copyLimitsFromPreviousMonth(january, setOf("Saúde", "Mercado")))
            assertEquals(0, planning.copyLimitsFromPreviousMonth(january, setOf("saúde", "mercado")))
            assertEquals(
                setOf(
                    CategoryLimit(january.toString(), existingHealth, 23_000L, LimitIcon.GENERAL.name),
                    CategoryLimit(january.toString(), "Mercado", 60_000L, LimitIcon.GROCERIES.name),
                ),
                planning.limits(january).first().toSet(),
            )
            assertEquals(3, planning.limits(december).first().size)
        }
    }

    @Test
    fun emptySourceDoesNotFallBackToOlderMonths() = runBlocking {
        withPlanning { planning ->
            val source = YearMonth.of(2026, 3)
            val target = source.plusMonths(2)
            planning.saveLimits(source, listOf(limit("Lazer", 7_000L, LimitIcon.LEISURE)))
            assertEquals(0, planning.copyLimitsFromPreviousMonth(target, setOf("Lazer")))
            assertTrue(planning.limits(target).first().isEmpty())
        }
    }

    @Test
    fun simultaneousCopiesOnlyInsertEachCategoryOnce() = runBlocking {
        withPlanning { planning ->
            val source = YearMonth.of(2026, 3)
            val target = source.plusMonths(1)
            planning.saveLimits(source, listOf(limit("Lazer", 7_000L, LimitIcon.LEISURE)))
            coroutineScope {
                val first = async { planning.copyLimitsFromPreviousMonth(target, setOf("Lazer")) }
                val second = async { planning.copyLimitsFromPreviousMonth(target, setOf("LAZER")) }
                assertEquals(1, first.await() + second.await())
            }
            assertEquals(1, planning.limits(target).first().size)
        }
    }

    private fun limit(name: String, amount: Long, icon: LimitIcon) =
        CategoryLimitChange(previous = null, name = name, cents = amount, icon = icon)

    private suspend fun withPlanning(block: suspend (PlanningRepository) -> Unit) =
        withStorage { database, preferences -> block(PlanningRepository(database, preferences)) }

    private suspend fun withStorage(block: suspend (ContasAlfaDatabase, PreferencesRepository) -> Unit) = withTimeout(30_000) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, ContasAlfaDatabase::class.java).build()
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val preferences = PreferencesRepository(PreferenceDataStoreFactory.create(scope = scope) {
            File(context.cacheDir, "${UUID.randomUUID()}.preferences_pb")
        })
        try {
            block(database, preferences)
        } finally {
            database.close()
            scope.cancel()
        }
    }
}
