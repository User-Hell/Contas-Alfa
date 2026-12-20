package br.com.contasalfa.data

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.finance.PurchasePayment
import br.com.contasalfa.finance.PurchaseTerms
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PurchaseSimulationStorageTest {
    @Test fun savesEditsAndDeletesScenariosWithoutChangingCashOrObligations() = runBlocking {
        usingShopping { db, shopping, item ->
            val month = YearMonth.of(2026, 12)
            val cash = draft(month, PurchaseTerms.Cash)
            val cashId = shopping.saveSimulation(item.id, cash)
            val financed = draft(month, PurchaseTerms.NoInterest(2))
            val financedId = shopping.saveSimulation(item.id, financed)
            assertEquals(2, shopping.observeSimulations(item.id).first().size)
            assertEquals(financedId, shopping.saveSimulation(item.id, financed.copy(label = "Revisado"), financedId))
            val saved = shopping.observeSimulations(item.id).first()
            assertEquals("Revisado", saved.first().draft.label)
            assertEquals(item.name, saved.first().productName)
            assertEquals(ListStatus.OPEN, shopping.items.first().single().status)
            assertEquals(emptyList<FixedItem>(), db.planningDao().allFixed())
            assertEquals(emptyList<TransactionEntity>(), db.financeDao().cashTransactions(0, 99_999))
            assertTrue(shopping.deleteSimulation(item.id, cashId))
            assertFalse(shopping.deleteSimulation(item.id, cashId))
        }
    }

    @Test fun confirmedEntryAndExactFutureInstallmentsAreRecordedOnce() = runBlocking {
        usingShopping { db, shopping, item ->
            val today = LocalDate.now()
            val month = YearMonth.from(today)
            val next = month.plusMonths(1)
            val draft = draft(next, PurchaseTerms.ManualInstallments(listOf(5_001, 6_003)),
                downPayment = PurchasePayment(month, 2_000))
            val id = shopping.saveSimulation(item.id, draft)
            val choice = PurchaseConversion(today, initialPaidOn = today)
            val (first, repeated) = coroutineScope {
                val first = async { shopping.convertSimulation(item.id, id, choice) }
                val second = async { shopping.convertSimulation(item.id, id, choice) }
                first.await() to second.await()
            }
            assertEquals(first, repeated)
            assertEquals(2, first.obligationIds.toSet().size)
            val cash = db.financeDao().cashTransactions(today.toEpochDay(), today.plusDays(1).toEpochDay())
            assertEquals(listOf(2_000L), cash.map(TransactionEntity::amountCents))
            assertEquals("Eletrônicos", cash.single().category)
            assertEquals("Compra confirmada", cash.single().description)
            assertEquals(cash.single().id, first.paidExpenseId)
            val upcoming = db.planningDao().allFixed().sortedBy(FixedItem::starts)
            assertEquals(listOf(5_001L, 6_003L), upcoming.map(FixedItem::cents))
            assertEquals(listOf(next.toString(), next.plusMonths(1).toString()), upcoming.map(FixedItem::starts))
            assertEquals(listOf(next.plusMonths(1).toString(), next.plusMonths(2).toString()), upcoming.map(FixedItem::endsBefore))
            assertEquals(listOf(1, 2), upcoming.map(FixedItem::firstInstallment))
            assertEquals(listOf("Eletrônicos", "Eletrônicos"), upcoming.map(FixedItem::category))
            assertEquals(next.lengthOfMonth(), upcoming.first().dueDay)
            saveMonthlyPayment(db, next, upcoming.first().id, true, date = today)
            val paidInstallment = FinanceRepository(db).observeTransactions(month).first().single { it.id < 0 }
            assertEquals(5_001L, paidInstallment.amountCents)
            assertEquals("Eletrônicos", paidInstallment.category)
            val confirmed = shopping.observeSimulations(item.id).first().single()
            assertEquals(draft.quote, confirmed.draft.quote)
            assertEquals(today, confirmed.convertedOn)
            assertEquals(ListStatus.BOUGHT, shopping.items.first().single().status)
            assertFalse(shopping.deleteSimulation(item.id, id))
        }
    }

    @Test fun unpaidEntryStaysAnObligationAndCannotCreateAnotherCashExpense() = runBlocking {
        usingShopping { db, shopping, item ->
            val today = LocalDate.now()
            val month = YearMonth.from(today).plusMonths(1)
            val draft = draft(month, PurchaseTerms.Cash)
            val id = shopping.saveSimulation(item.id, draft)
            val other = shopping.saveSimulation(item.id, draft.copy(label = "Outra condição"))
            val converted = shopping.convertSimulation(item.id, id, PurchaseConversion(today))
            assertNull(converted.paidExpenseId)
            assertEquals(1, converted.obligationIds.size)
            shopping.status(item, ListStatus.BOUGHT, recordExpense = true)
            assertEquals(emptyList<TransactionEntity>(), db.financeDao().cashTransactions(0, 99_999))
            assertEquals(12_000L, db.planningDao().allFixed().single().cents)
            assertTrue(runCatching { shopping.convertSimulation(item.id, other, PurchaseConversion(today)) }.isFailure)
            assertEquals(1, db.planningDao().allFixed().size)
        }
    }

    @Test fun migratesPublishedVersionNineAndPreservesItsLedgerAndFixos() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val schemaPath = "${ContasAlfaDatabase::class.java.name}/9.json"
        val schema = instrumentation.context.assets.open(schemaPath).bufferedReader().use {
            JSONObject(it.readText()).getJSONObject("database")
        }
        assertEquals(9, schema.getInt("version"))
        val path = File(instrumentation.targetContext.cacheDir, "migration-${UUID.randomUUID()}.db")
        val month = YearMonth.of(2026, 10)
        val day = month.atDay(12)
        try {
            SQLiteDatabase.openOrCreateDatabase(path, null).use { sqlite ->
                val entities = schema.getJSONArray("entities")
                for (i in 0 until entities.length()) {
                    val table = entities.getJSONObject(i)
                    val name = table.getString("tableName")
                    sqlite.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", name))
                    val indexes = table.optJSONArray("indices")
                    for (j in 0 until (indexes?.length() ?: 0)) {
                        sqlite.execSQL(checkNotNull(indexes).getJSONObject(j).getString("createSql")
                            .replace("\${TABLE_NAME}", name))
                    }
                }
                val views = schema.getJSONArray("views")
                for (i in 0 until views.length()) {
                    val view = views.getJSONObject(i)
                    sqlite.execSQL(view.getString("createSql").replace("\${VIEW_NAME}", view.getString("viewName")))
                }
                val setup = schema.getJSONArray("setupQueries")
                for (i in 0 until setup.length()) sqlite.execSQL(setup.getString(i))
                sqlite.execSQL(
                    "INSERT INTO transactions (id, amountCents, description, type, dateEpochDay, category) VALUES (1, 1500, 'Feira', 'EXPENSE', ?, 'Mercado')",
                    arrayOf(day.toEpochDay()),
                )
                sqlite.execSQL(
                    "INSERT INTO fixed_items (id, name, cents, income, starts, dueDay) VALUES ('legacy', 'Aluguel', 4000, 0, ?, 12)",
                    arrayOf(month.toString()),
                )
                sqlite.version = 9
            }
            val db = Room.databaseBuilder(instrumentation.targetContext, ContasAlfaDatabase::class.java, path.absolutePath)
                .addMigrations(migrateFinance9To10, migrateFinance10To11, migrateFinance11To12, migrateFinance12To13, migrateFinance13To14, migrateFinance14To15, migrateFinance15To16, migrateFinance16To17, migrateFinance17To18, migrateFinance18To19, migrateFinance19To20, migrateFinance20To21, migrateFinance21To22, migrateFinance22To23, migrateFinance23To24, migrateFinance24To25, migrateFinance25To26, migrateFinance26To27, migrateFinance27To28, migrateFinance28To29, migrateFinance29To30).build()
            try {
                assertEquals("Mercado", db.financeDao().findTransaction(1)?.category)
                val legacy = db.planningDao().allFixed().single()
                assertEquals("Aluguel", legacy.name)
                assertNull(legacy.category)
                assertTrue(db.purchaseSimulationDao().observe(1L).first().isEmpty())
                saveMonthlyPayment(db, month, legacy.id, true, date = day)
                val ledger = FinanceRepository(db).observeTransactions(month).first()
                assertEquals(2, ledger.size)
                assertEquals("Fixos", ledger.single { it.id < 0 }.category)
            } finally {
                db.close()
            }
        } finally {
            SQLiteDatabase.deleteDatabase(path)
        }
    }

    private fun draft(month: YearMonth, terms: PurchaseTerms, downPayment: PurchasePayment? = null) =
        PurchaseSimulationDraft("Principal", "Compra confirmada", "Eletrônicos", 12_000L, month, terms, downPayment)

    private suspend fun usingShopping(
        block: suspend (ContasAlfaDatabase, ShoppingRepository, ShoppingItem) -> Unit,
    ) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, ContasAlfaDatabase::class.java).build()
        try {
            val shopping = ShoppingRepository(db)
            shopping.save(ShoppingItem(
                "Telefone", ListKind.WISH, 12_000L, "Eletrônicos", ListPriority.MEDIUM, "", "", "",
            ))
            block(db, shopping, shopping.items.first().single())
        } finally {
            db.close()
        }
    }
}
