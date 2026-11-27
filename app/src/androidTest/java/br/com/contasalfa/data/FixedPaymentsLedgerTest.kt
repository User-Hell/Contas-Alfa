package br.com.contasalfa.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FixedPaymentsLedgerTest {
    private val month = YearMonth.now()

    @Test
    fun existingPaymentsAppearOnceAndReopeningOnlyChangesTheSelectedMonth() = runBlocking {
        withDatabase { database, finance ->
            val planning = database.planningDao()
            planning.addFixed(FixedItem("rent", "Aluguel", 30_000, false, month.minusMonths(1).toString()))
            planning.addFixed(FixedItem("salary", "Salário", 50_000, true, month.toString()))
            planning.savePayment(MonthlyPayment(month.minusMonths(1).toString(), "rent", true))
            planning.savePayment(MonthlyPayment(month.toString(), "rent", true))

            val before = finance.observeLedger(month).first()
            assertEquals(30_000L, before.summary.fixedSpentCents)
            assertEquals(0L, before.summary.pendingFixedCents)
            assertTrue(before.pendingFixed.isEmpty())
            val imported = before.transactions.single()
            assertEquals("Aluguel", imported.description)
            assertEquals(month.atDay(1).toEpochDay(), imported.dateEpochDay)
            assertEquals(30_000L, finance.observeSummary(month).first().fixedSpentCents)
            assertEquals(0L, finance.observeSummary(month).first().incomeCents)

            saveMonthlyPayment(database, month, "salary", true)
            saveMonthlyPayment(database, month, "salary", true)
            assertEquals(2, finance.observeTransactions(month).first().size)
            assertEquals(20_000L, finance.observeSummary(month).first().availableCents)
            assertEquals(30_000L, finance.observeHistory().first().first { it.month == month }.spentCents)

            saveMonthlyPayment(database, month, "rent", false)
            assertEquals("Salário", finance.observeTransactions(month).first().single().description)
            assertEquals(0L, finance.observeSummary(month).first().spentCents)
            assertEquals(30_000L, finance.observeSummary(month.minusMonths(1)).first().spentCents)
        }
    }

    @Test
    fun onlyTheUndetailedPartOfAPaidStatementIsAddedToTheLedger() = runBlocking {
        withDatabase { _, finance ->
            val today = LocalDate.now()
            val period = YearMonth.from(today)
            finance.saveStatement(period, 30_000, false)
            assertTrue(finance.observeTransactions(period).first().isEmpty())
            finance.saveTransaction(
                TransactionEntity(10_000, "Compra", TransactionType.EXPENSE, today.toEpochDay(), "Compras"),
                today, 1,
            )
            finance.setStatementPaid(period, true)
            val entries = finance.observeTransactions(period).first()
            assertEquals(2, entries.size)
            assertEquals(20_000L, entries.single { it.id == STATEMENT_LEDGER_ID }.amountCents)
            assertEquals(today.toEpochDay(), entries.single { it.id == STATEMENT_LEDGER_ID }.dateEpochDay)
            assertEquals(30_000L, entries.sumOf { it.amountCents })
            assertEquals(30_000L, finance.observeSummary(period).first().spentCents)
        }
    }

    private suspend fun withDatabase(block: suspend (ContasAlfaDatabase, FinanceRepository) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, ContasAlfaDatabase::class.java).build()
        try {
            block(database, FinanceRepository(database))
        } finally {
            database.close()
        }
    }
}
