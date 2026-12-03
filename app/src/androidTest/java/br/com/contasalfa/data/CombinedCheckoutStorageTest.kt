package br.com.contasalfa.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.finance.CheckoutCardComponent
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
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

    @Test fun secondCardWithPaidInvoiceRollsBackCashFirstCardAndDraft() = runBlocking {
        withDatabase { db, repository, productId ->
            val date = LocalDate.of(2025, 12, 31)
            val secondCard = BankCard("second", "Segundo cartão", 0, 30, 5, null)
            db.cardsDao().save(secondCard)
            val cards = CardRepository(db)
            cards.purchase(secondCard.id, 700, 1, date, "Compra anterior", "Compras", purchaseId = "existing")
            val paidMonth = YearMonth.of(2026, 1)
            cards.setPaid(secondCard, paidMonth, true, date.plusDays(1))
            val paidBefore = db.cardSnapshot().invoice(secondCard, paidMonth).settlement.movements
            assertEquals(700L, paidBefore.single().cents)

            val command = command(productId).copy(date = date, cards = listOf(
                command(productId).cards.first(),
                CheckoutCardComponent("two", secondCard.id, 31, 1, BigDecimal.ZERO, null),
            ))
            val draft = CheckoutDraft("cart", command.id, "{}")
            repository.saveCheckoutDraft(draft)
            val failure = runCatching { repository.confirmCheckout(command) }.exceptionOrNull()
            assertEquals("Estorne os pagamentos da fatura antes de incluir uma compra nesse período.", failure?.message)
            assertEquals(listOf("existing"), db.cardsDao().purchases().map { it.id })
            assertTrue(db.financeDao().cashTransactions(date.toEpochDay(), date.plusDays(1).toEpochDay()).isEmpty())
            assertEquals(paidBefore, db.cardSnapshot().invoice(secondCard, paidMonth).settlement.movements)
            assertNull(db.checkoutDao().record(command.id))
            assertNull(db.checkoutDao().acquisitionOf(productId))
            assertEquals(ListStatus.OPEN, db.shoppingDao().find(productId)?.status)
            assertEquals(draft, repository.checkoutDraft("cart"))
        }
    }

    @Test fun mixedCheckoutReconcilesYearBoundaryAndRespectsPaidInvoiceOnReversal() = runBlocking {
        withDatabase { db, repository, productId ->
            val date = LocalDate.of(2025, 12, 31)
            val firstCard = checkNotNull(db.cardsDao().card("card"))
            val secondCard = BankCard("second", "Segundo cartão", 0, 30, 5, null)
            db.cardsDao().save(secondCard)
            val command = command(productId).copy(
                date = date, freightCents = 7, discountCents = 2,
                cards = listOf(
                    CheckoutCardComponent("one", firstCard.id, 1, 2, BigDecimal("20"), 500),
                    CheckoutCardComponent("two", secondCard.id, 31, 1, BigDecimal.ZERO, null),
                ),
            )

            val result = repository.confirmCheckout(command)
            assertEquals(result, repository.confirmCheckout(command))
            val january = YearMonth.of(2026, 1)
            val december = january.minusMonths(1)
            val snapshot = db.cardSnapshot()
            val firstDecember = snapshot.invoice(firstCard, december)
            val firstJanuary = snapshot.invoice(firstCard, january)
            val secondJanuary = snapshot.invoice(secondCard, january)
            assertEquals(300L, firstDecember.total)
            assertEquals(300L, firstJanuary.total)
            assertEquals(505L, secondJanuary.total)
            assertEquals(0L, snapshot.invoice(secondCard, december).total)
            assertEquals(LocalDate.of(2026, 1, 15), firstDecember.due)
            assertEquals(LocalDate.of(2026, 2, 5), secondJanuary.due)
            val cash = db.financeDao().cashTransactions(date.toEpochDay(), date.plusDays(1).toEpochDay()).single()
            assertEquals(checkNotNull(result.cashExpenseId), cash.id)
            assertEquals(1_000L, cash.amountCents)
            assertTrue(db.financeDao().allCreditTransactions().isEmpty())
            assertEquals(2_105L, org.json.JSONObject(result.snapshot).getLong("totalCents"))

            val cards = CardRepository(db)
            val paymentDate = date.plusDays(1)
            cards.setPaid(secondCard, january, true, paymentDate)
            val failure = runCatching { repository.reverseCheckoutForProduct(productId) }.exceptionOrNull()
            assertEquals("Estorne pagamentos e remova ajustes da fatura antes de estornar a aquisição.", failure?.message)
            assertEquals(result, db.checkoutDao().record(result.id))
            assertEquals(result.id, db.checkoutDao().acquisitionOf(productId))
            assertEquals(ListStatus.BOUGHT, db.shoppingDao().find(productId)?.status)
            assertEquals(cash, db.financeDao().findTransaction(cash.id))
            assertEquals(2, db.cardsDao().purchases().size)
            assertEquals(505L, db.cardSnapshot().invoice(secondCard, january).paidCents)

            cards.revertPayment(secondCard, january, paymentDate)
            assertTrue(repository.reverseCheckoutForProduct(productId))
            assertNull(db.financeDao().findTransaction(cash.id))
            assertTrue(db.cardsDao().purchases().isEmpty())
            assertNull(db.checkoutDao().acquisitionOf(productId))
            assertEquals(ListStatus.CART, db.shoppingDao().find(productId)?.status)
        }
    }

    @Test fun organizationalCheckoutKeepsSnapshotWithoutPostingAnyFinance() = runBlocking {
        withDatabase { db, repository, productId ->
            val command = command(productId).copy(recordFinances = false)
            val result = repository.confirmCheckout(command)
            assertEquals(result, repository.confirmCheckout(command))
            assertEquals(ListStatus.BOUGHT, db.shoppingDao().find(productId)?.status)
            assertEquals(result.id, db.checkoutDao().acquisitionOf(productId))
            assertNull(result.cashExpenseId)
            assertTrue(result.cardPurchaseIds().isEmpty())
            assertEquals(2_100L, org.json.JSONObject(result.snapshot).getLong("totalCents"))
            assertTrue(db.cardsDao().purchases().isEmpty())
            assertTrue(db.financeDao().allCreditTransactions().isEmpty())
            assertTrue(db.financeDao().cashTransactions(command.date.toEpochDay(), command.date.plusDays(1).toEpochDay()).isEmpty())
            assertTrue(repository.reverseCheckoutForProduct(productId))
            assertEquals(ListStatus.CART, db.shoppingDao().find(productId)?.status)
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
