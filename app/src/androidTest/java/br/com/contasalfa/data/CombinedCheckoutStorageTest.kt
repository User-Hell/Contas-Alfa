package br.com.contasalfa.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.finance.CheckoutCardComponent
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CombinedCheckoutStorageTest {
    @Test fun sameCommandInParallelRegistersOneCashExpenseAndTwoCardComponents() = runBlocking {
        withDatabase { db, repository, productId ->
            val command = command(productId)
            val results = List(4) { async { repository.confirmCheckout(command) } }.awaitAll()
            val result = results.first()
            assertTrue(results.all { it == result })
            assertEquals(result, ShoppingRepository(db).confirmCheckout(command))
            assertEquals(1_000L, db.financeDao().findTransaction(checkNotNull(result.cashExpenseId))?.amountCents)
            assertEquals(1, db.shoppingDao().linkedExpenses().size)
            val components = db.cardsDao().purchases()
            assertEquals(2, components.size)
            assertEquals(1_100L, components.sumOf { it.totalCents })
            assertTrue(runCatching { repository.confirmCheckout(command.copy(id = "other")) }.isFailure)
            assertTrue(runCatching { repository.confirmCheckout(command.copy(recordFinances = false)) }.isFailure)
            assertEquals(components, db.cardsDao().purchases())
        }
    }

    @Test fun failureInSecondCardRollsBackFirstCardCashAndProductStatus() = runBlocking {
        withDatabase { db, repository, productId ->
            val command = command(productId)
            val failing = command.copy(
                products = mapOf(productId to 5_000L),
                cards = listOf(command.cards.first(), command.cards.last().copy(installments = 25)),
            )
            assertTrue(runCatching { repository.confirmCheckout(failing) }.isFailure)
            assertTrue(db.cardsDao().purchases().isEmpty())
            assertNull(db.checkoutDao().record(command.id))
            assertNull(db.checkoutDao().acquisitionOf(productId))
            assertEquals(ListStatus.OPEN, db.shoppingDao().find(productId)?.status)
            assertTrue(db.shoppingDao().linkedExpenses().isEmpty())
            assertEquals(1L, repository.confirmCheckout(command).cashExpenseId)
        }
    }

    @Test fun compoundReversalRestoresGoalAndKeepsOriginalCommandIdempotent() = runBlocking {
        withDatabase { db, repository, productId ->
            val reserves = db.reserveLedgerDao()
            reserves.save(ReserveAccount("trip", "Viagem", 10_000, 0, "MEDIUM", "ACTIVE", null))
            reserves.insert(listOf(ReserveMovement("seed", "trip", LocalDate.now().toEpochDay(), 1_200)))
            val command = command(productId).copy(goalCents = mapOf("trip" to 900))
            val confirmed = repository.confirmCheckout(command)
            assertEquals(300L, reserves.balance("trip"))
            assertTrue(repository.reverseCheckoutForProduct(productId))
            assertEquals(1_200L, reserves.balance("trip"))
            assertNull(db.financeDao().findTransaction(checkNotNull(confirmed.cashExpenseId)))
            assertTrue(db.cardsDao().purchases().isEmpty())
            assertEquals(ListStatus.CART, db.shoppingDao().find(productId)?.status)
            assertNull(db.checkoutDao().acquisitionOf(productId))
            val historical = repository.confirmCheckout(command)
            assertTrue(org.json.JSONObject(historical.snapshot).has("reversedOn"))
            assertTrue(!repository.reverseCheckoutForProduct(productId))
            assertEquals(1_200L, reserves.balance("trip"))
        }
    }

    @Test fun draftSurvivesDatabaseReopeningAndIsClearedOnlyOnSuccessfulConfirmation() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "checkout-draft-${java.util.UUID.randomUUID()}.db"
        val command = command(1)
        val draft = CheckoutDraft("cart", command.id,
            """{"selected":{"1":true},"prices":{"1":"20,"},"components":["one","two"],"selectedCards":{"one":"card","two":"card"},"installments":{"one":"2","two":"2"},"interests":{"one":"20,","two":""},"goalAmounts":{"trip":"9,"}}""")
        suspend fun open(block: suspend (ContasAlfaDatabase) -> Unit) {
            val db = Room.databaseBuilder(context, ContasAlfaDatabase::class.java, name).build()
            try {
                block(db)
            } finally {
                db.close()
            }
        }
        try {
            open { db ->
                db.cardsDao().save(BankCard("card", "Cartão", 0, 31, 15, null))
                db.shoppingDao().insert(ShoppingItem("Produto", ListKind.SHOPPING, 2_000, "Compras",
                    ListPriority.MEDIUM, "", "", "", id = 1))
                ShoppingRepository(db).saveCheckoutDraft(draft)
            }
            open { db ->
                val repository = ShoppingRepository(db)
                assertEquals(draft, repository.checkoutDraft("cart"))
                val reserves = db.reserveLedgerDao()
                reserves.save(ReserveAccount("trip", "Viagem", 10_000, 0, "MEDIUM", "ACTIVE", null))
                reserves.insert(listOf(ReserveMovement("seed", "trip", LocalDate.now().toEpochDay(), 500)))
                assertTrue(runCatching { repository.confirmCheckout(command.copy(goalCents = mapOf("trip" to 501))) }.isFailure)
                assertEquals(500L, reserves.balance("trip"))
                assertEquals(draft, repository.checkoutDraft("cart"))
                assertTrue(db.cardsDao().purchases().isEmpty())
                repository.confirmCheckout(command.copy(goalCents = mapOf("trip" to 500)))
                assertEquals(0L, reserves.balance("trip"))
                assertNull(repository.checkoutDraft("cart"))
                repository.saveCheckoutDraft(draft)
                assertNull(repository.checkoutDraft("cart"))
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    private fun command(productId: Long) = CheckoutConfirmation(
        id = "checkout",
        products = mapOf(productId to 2_000L),
        freightCents = 0,
        discountCents = 0,
        cashCents = 1_000,
        cards = listOf(
            CheckoutCardComponent("one", "card", 31, 2, BigDecimal("20"), 500),
            CheckoutCardComponent("two", "card", 31, 2, BigDecimal.ZERO, null),
        ),
        goalCents = emptyMap(),
        date = LocalDate.now(),
        recordFinances = true,
    )

    private suspend fun withDatabase(block: suspend (ContasAlfaDatabase, ShoppingRepository, Long) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, ContasAlfaDatabase::class.java).build()
        try {
            db.cardsDao().save(BankCard("card", "Cartão", 0, 31, 15, null))
            db.shoppingDao().insert(ShoppingItem("Produto", ListKind.SHOPPING, 2_000, "Compras",
                ListPriority.MEDIUM, "", "", "", id = 1))
            block(db, ShoppingRepository(db), 1)
        } finally {
            db.close()
        }
    }
}
