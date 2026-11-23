package br.com.contasalfa.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShoppingExpenseRegressionTest {
    @Test
    fun keepsPurchaseLinkedAcrossThreeEditsAndAllowsRecordingAgainAfterDeletion() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, ContasAlfaDatabase::class.java).build()
        try {
            val shopping = ShoppingRepository(db)
            val finance = FinanceRepository(db)
            val month = YearMonth.now()
            shopping.save(purchase())
            val entry = shopping.items.first().single()
            shopping.status(entry, ListStatus.BOUGHT, true)
            val original = finance.observeTransactions(month).first().single()
            val due = LocalDate.now().plusMonths(1)
            finance.saveTransaction(original, due, 2)
            val installments = finance.observeTransaction(original.id).first()
            assertEquals(2, installments.size)
            assertEquals(original.id, shopping.items.first().single().expenseId)

            val later = installments.last()
            finance.saveTransaction(later.copy(amountCents = 19000, dateEpochDay = original.dateEpochDay), due, 2)
            assertEquals(original.id, shopping.items.first().single().expenseId)
            shopping.status(entry, ListStatus.BOUGHT, true)
            assertEquals(19000L, finance.observeTransaction(original.id).first().sumOf { it.amountCents })
            assertEquals(0, finance.observeTransactions(month).first().size)

            val edited = finance.observeTransaction(original.id).first().last()
            finance.saveTransaction(edited.copy(amountCents = 19000, dateEpochDay = original.dateEpochDay), null, 1)
            val converted = finance.observeTransactions(month).first().single()
            assertEquals(original.id, converted.id)
            assertNull(converted.creditGroup)
            assertNull(converted.purchaseDay)
            assertEquals(original.id, shopping.items.first().single().expenseId)
            finance.deleteTransaction(original.id)
            assertNull(shopping.items.first().single().expenseId)
            assertEquals(ListStatus.BOUGHT, shopping.items.first().single().status)

            shopping.status(entry, ListStatus.BOUGHT, true)
            shopping.status(entry, ListStatus.BOUGHT, true)
            assertNotEquals(original.id, finance.observeTransactions(month).first().single().id)
        } finally {
            db.close()
        }
    }

    @Test
    fun recoversStaleLinksFromOlderVersions() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, ContasAlfaDatabase::class.java).build()
        try {
            db.shoppingDao().insert(purchase().copy(expenseId = 42))
            val shopping = ShoppingRepository(db)
            val entry = shopping.items.first().single()
            assertNull(entry.expenseId)
            shopping.status(entry, ListStatus.BOUGHT, true)
            assertEquals(12000L, FinanceRepository(db).observeTransactions(YearMonth.now()).first().single().amountCents)
        } finally {
            db.close()
        }
    }

    private fun purchase() = ShoppingItem(
        "Tênis", ListKind.SHOPPING, 12000, "", ListPriority.MEDIUM, "", "", "",
    )
}
