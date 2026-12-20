package br.com.contasalfa.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.finance.CheckoutCardComponent
import br.com.contasalfa.finance.creditExposure
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CombinedCheckoutStorageTest {
    @Test fun cashMethodIsOptionalAndDoesNotChangePostedAmounts() = runBlocking {
        for (method in CashMethod.entries + listOf(null)) {
            withDatabase { db, repository, productId ->
                val order = command(productId).copy(cashMethod = method)
                val record = repository.confirmCheckout(order)
                assertEquals(record, repository.confirmCheckout(order))
                val entry = checkNotNull(br.com.contasalfa.feature.decodeAcquisition(record))
                assertEquals(method?.label, entry.details.toMap()["Forma de pagamento"])
                val day = order.date.toEpochDay()
                assertEquals(order.cashCents, db.financeDao().cashTransactions(day, day + 1).single().amountCents)
            }
        }
    }

    @Test fun earlyPaymentReleasesLimitOnceAcrossBothPurchasePaths() = runBlocking {
        for (checkout in listOf(false, true)) for (paid in listOf(50000L, 20000L)) {
            withDatabase { db, repository, productId ->
                val date = br.com.contasalfa.DemoEnvironment.today()
                val month = YearMonth.from(date)
                val card = checkNotNull(db.cardsDao().card("card")).copy(limitCents = 60000L)
                db.cardsDao().save(card)
                val cards = CardRepository(db)
                cards.purchase(card.id, 50000L, 1, date, "Anterior", "")
                val original = db.cardSnapshot().invoice(card, month)
                cards.registerEarlyPayment(original, paid, date)
                assertTrue(runCatching { cards.registerEarlyPayment(original, paid, date) }.isFailure)
                assertEquals(10000L + paid, db.cardSnapshot().creditExposure(card).availableCents)
                if (checkout) {
                    val purchase = command(productId).copy(products = mapOf(productId to 8000L), date = date,
                        cashCents = 0, cards = listOf(CheckoutCardComponent("one", card.id, 31, 1, BigDecimal.ZERO, null)))
                    repository.confirmCheckout(purchase)
                    repository.confirmCheckout(purchase)
                } else cards.purchase(card.id, 8000L, 1, date, "Posterior", "")
                val state = db.cardSnapshot()
                val bill = state.invoice(card, month)
                assertTrue(!bill.locked && !bill.paid)
                assertEquals(58000L, bill.total)
                assertEquals(paid, bill.paidCents)
                assertEquals(58000L - paid, bill.remainingCents)
                assertEquals(2000L + paid, state.creditExposure(card).availableCents)
                assertEquals(paid, FinanceRepository(db).observeLedger(month).first().transactions.single().amountCents)
            }
        }
    }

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
            repository.setProductGoal(productId, "trip")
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
                repository.setProductGoal(command.products.keys.single(), "trip")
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
            val card = checkNotNull(db.cardsDao().card("card")).copy(limitCents = 1)
            db.cardsDao().save(card)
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

    @Test fun checkoutRejectsPausedGoalAndEmergencyReserveWithoutPartialWrites() = runBlocking {
        withDatabase { db, repository, productId ->
            val reserves = db.reserveLedgerDao()
            val day = LocalDate.now().toEpochDay()
            val paused = ReserveAccount("paused", "Meta pausada", 10_000, 0, "MEDIUM", "PAUSED", null)
            val emergency = paused.copy(id = EMERGENCY_RESERVE_ID, status = "ACTIVE")
            reserves.save(paused)
            reserves.save(emergency)
            reserves.insert(listOf(
                ReserveMovement("paused-seed", paused.id, day, 1_000),
                ReserveMovement("reserve-seed", emergency.id, day, 1_000),
            ))
            val command = command(productId)

            listOf(paused.id, emergency.id).forEach { accountId ->
                db.shoppingCollectionDao().saveGoal(ShoppingProductGoal(productId, accountId))
                val failure = runCatching {
                    repository.confirmCheckout(command.copy(goalCents = mapOf(accountId to 900)))
                }
                assertTrue(failure.isFailure)
                assertEquals(1_000L, reserves.balance(accountId))
                assertNull(db.checkoutDao().record(command.id))
                assertNull(db.checkoutDao().acquisitionOf(productId))
                assertEquals(ListStatus.OPEN, db.shoppingDao().find(productId)?.status)
                assertTrue(db.cardsDao().purchases().isEmpty())
                assertTrue(db.financeDao().cashTransactions(day, day + 1).isEmpty())
            }
        }
    }

    @Test fun cashOnlyPostsOneExpenseWithAdjustmentsAndNoCardPurchase() = runBlocking {
        withDatabase { db, repository, productId ->
            val command = command(productId).copy(
                freightCents = 11,
                discountCents = 2,
                cashCents = 2_009,
                cards = emptyList(),
            )
            val result = repository.confirmCheckout(command)

            assertEquals(ListStatus.BOUGHT, db.shoppingDao().find(productId)?.status)
            assertEquals(result.id, db.checkoutDao().acquisitionOf(productId))
            assertTrue(result.cardPurchaseIds().isEmpty())
            assertTrue(db.cardsDao().purchases().isEmpty())
            val expense = db.financeDao().cashTransactions(
                command.date.toEpochDay(), command.date.plusDays(1).toEpochDay(),
            ).single()
            assertEquals(result.cashExpenseId, expense.id)
            assertEquals(2_009L, expense.amountCents)
            assertEquals(2_009L, org.json.JSONObject(result.snapshot).getLong("totalCents"))
        }
    }

    @Test fun cardOnlyPostsExactlyTheQuotedCentsInOneOrMultipleInvoices() = runBlocking {
        for (installments in listOf(1, 3)) {
            withDatabase { db, repository, productId ->
                val day = LocalDate.of(2025, 2, 28)
                val command = command(productId).copy(
                    date = day,
                    freightCents = 1,
                    cashCents = 0,
                    cards = listOf(CheckoutCardComponent("one", "card", 31, installments, BigDecimal.ZERO, null)),
                )
                val result = repository.confirmCheckout(command)
                val purchase = db.cardsDao().purchases().single()
                val parts = db.cardSnapshot().parts(purchase)

                assertEquals(ListStatus.BOUGHT, db.shoppingDao().find(productId)?.status)
                assertEquals(listOf(purchase.id), result.cardPurchaseIds().toList())
                assertNull(result.cashExpenseId)
                assertEquals(2_001L, purchase.totalCents)
                assertEquals(List(installments) { YearMonth.from(day).plusMonths(it.toLong()) }, parts.map { it.month })
                assertEquals(List(installments) { 2_001L / installments }, parts.map { it.cents })
                assertTrue(db.financeDao().allCreditTransactions().isEmpty())
                assertTrue(db.financeDao().cashTransactions(day.toEpochDay(), day.plusDays(1).toEpochDay()).isEmpty())
            }
        }
    }

    @Test fun twoCardsWithoutCashKeepSeparateInvoicesAndPayments() = runBlocking {
        withDatabase { db, repository, productId ->
            val date = LocalDate.of(2025, 12, 31)
            val first = checkNotNull(db.cardsDao().card("card"))
            val second = BankCard("second", "Segundo cartão", 0, 30, 5, null)
            db.cardsDao().save(second)
            val command = command(productId).copy(
                date = date,
                cashCents = 0,
                cards = listOf(
                    CheckoutCardComponent("one", first.id, 31, 1, BigDecimal.ZERO, 700),
                    CheckoutCardComponent("two", second.id, 30, 1, BigDecimal.ZERO, null),
                ),
            )
            val result = repository.confirmCheckout(command)
            assertNull(result.cashExpenseId)
            assertEquals(2, result.cardPurchaseIds().size)
            assertEquals(2_000L, org.json.JSONObject(result.snapshot).getLong("totalCents"))
            assertTrue(db.financeDao().allCreditTransactions().isEmpty())
            assertTrue(db.financeDao().cashTransactions(date.toEpochDay(), date.plusDays(1).toEpochDay()).isEmpty())

            val december = YearMonth.from(date)
            val january = december.plusMonths(1)
            val cards = CardRepository(db)
            cards.setPaid(first, december, true, LocalDate.of(2026, 1, 15))
            cards.setPaid(second, january, true, LocalDate.of(2026, 2, 5))
            val snapshot = db.cardSnapshot()
            assertEquals(700L, snapshot.invoice(first, december).settlement.movements.single().cents)
            assertEquals(1_300L, snapshot.invoice(second, january).settlement.movements.single().cents)
            assertEquals(0L, snapshot.invoice(first, january).total)
            assertEquals(0L, snapshot.invoice(second, december).total)
            assertEquals(result, repository.confirmCheckout(command))
            assertEquals(2, db.cardsDao().purchases().size)
        }
    }

    @Test fun repeatedCardChecksAvailableLimitWithInterestBeforePostingAnyPart() = runBlocking {
        withDatabase { db, repository, productId ->
            val command = command(productId)
            val limited = checkNotNull(db.cardsDao().card("card")).copy(limitCents = 1_299)
            db.cardsDao().save(limited)
            val cards = CardRepository(db)
            val previousDate = command.date.minusMonths(2).withDayOfMonth(1)
            cards.purchase(limited.id, 400, 1, previousDate, "Fatura já paga", "Compras", purchaseId = "paid")
            cards.setPaid(limited, YearMonth.from(previousDate), true, previousDate.plusDays(1))
            cards.purchase(limited.id, 200, 1, command.date, "Em aberto", "Compras", purchaseId = "unpaid")
            val purchasesBefore = db.cardsDao().purchases()
            val draft = CheckoutDraft("cart", command.id, "{}")
            repository.saveCheckoutDraft(draft)

            val failure = runCatching { repository.confirmCheckout(command) }.exceptionOrNull()
            assertEquals("Limite disponível insuficiente no cartão Cartão.", failure?.message)
            assertEquals(purchasesBefore, db.cardsDao().purchases())
            assertEquals(400L, db.cardSnapshot().invoice(limited, YearMonth.from(previousDate)).paidCents)
            assertTrue(db.financeDao().cashTransactions(command.date.toEpochDay(), command.date.plusDays(1).toEpochDay()).isEmpty())
            assertNull(db.checkoutDao().record(command.id))
            assertNull(db.checkoutDao().acquisitionOf(productId))
            assertEquals(ListStatus.OPEN, db.shoppingDao().find(productId)?.status)
            assertEquals(draft, repository.checkoutDraft("cart"))

            db.cardsDao().save(limited.copy(limitCents = 1_300))
            val confirmed = repository.confirmCheckout(command)
            assertEquals(1_100L, db.cardsDao().purchases().filter { it.id in confirmed.cardPurchaseIds() }.sumOf { it.totalCents })
            assertEquals(1_000L, db.financeDao().findTransaction(checkNotNull(confirmed.cashExpenseId))?.amountCents)
            assertNull(repository.checkoutDraft("cart"))
        }
    }

    @Test fun goalCanFundOnlyItsLinkedProductsAndCashShare() = runBlocking {
        withDatabase { db, repository, productId ->
            val reserves = db.reserveLedgerDao()
            val day = LocalDate.now().toEpochDay()
            reserves.save(ReserveAccount("trip", "Viagem", 10_000, 0, "MEDIUM", "ACTIVE", null))
            reserves.insert(listOf(ReserveMovement("seed", "trip", day, 2_000)))
            val other = 2L
            db.shoppingDao().insert(checkNotNull(db.shoppingDao().find(productId)).copy(id = other, name = "Outro"))
            val mixed = command(productId).copy(products = mapOf(productId to 600L, other to 1_400L))
            assertTrue(runCatching { repository.confirmCheckout(mixed.copy(goalCents = mapOf("trip" to 1))) }.isFailure)
            repository.setProductGoal(productId, "trip")
            assertTrue(runCatching { repository.confirmCheckout(mixed.copy(goalCents = mapOf("trip" to 601))) }.isFailure)
            assertEquals(2_000L, reserves.balance("trip"))
            assertNull(db.checkoutDao().record(mixed.id))
            repository.confirmCheckout(mixed.copy(goalCents = mapOf("trip" to 600)))
            assertEquals(1_400L, reserves.balance("trip"))
        }
    }

    @Test fun retroactiveCheckoutUsesCurrentOpenExposureAndRespectsInvoicePayments() = runBlocking {
        withDatabase { db, repository, productId ->
            val card = checkNotNull(db.cardsDao().card("card")).copy(limitCents = 2_099)
            db.cardsDao().save(card)
            val cards = CardRepository(db)
            val historicalDate = LocalDate.now().minusMonths(4).withDayOfMonth(1)
            val newerDate = historicalDate.plusMonths(3)
            cards.purchase(card.id, 100, 1, newerDate, "Em aberto", "Compras")
            val command = command(productId).copy(date = historicalDate, cashCents = 0,
                cards = listOf(CheckoutCardComponent("one", card.id, 31, 1, BigDecimal.ZERO, null)))

            val limit = runCatching { repository.confirmCheckout(command) }.exceptionOrNull()
            assertEquals("Limite disponível insuficiente no cartão Cartão.", limit?.message)
            assertNull(db.checkoutDao().record(command.id))
            cards.setPaid(card, YearMonth.from(newerDate), true, newerDate.plusDays(1))
            cards.purchase(card.id, 50, 1, historicalDate, "Já faturada", "Compras")
            cards.setPaid(card, YearMonth.from(historicalDate), true, historicalDate.plusDays(1))
            assertTrue(runCatching { repository.confirmCheckout(command) }.exceptionOrNull()
                ?.message.orEmpty().contains("Estorne os pagamentos"))
            assertNull(db.checkoutDao().record(command.id))
            val shifted = historicalDate.plusMonths(1)
            val result = repository.confirmCheckout(command.copy(date = shifted))
            val purchase = checkNotNull(db.cardsDao().purchase(result.cardPurchaseIds().single()))
            assertEquals(shifted.toEpochDay(), purchase.dateEpochDay)
            assertEquals(2_000L, db.cardSnapshot().invoice(card, YearMonth.from(shifted)).total)
        }
    }

    @Test fun acquisitionCostAndMonthlyBudgetReconcileAcrossOverlappingCollections() = runBlocking {
        withDatabase { db, repository, firstId ->
            val secondId = 2L
            val original = checkNotNull(db.shoppingDao().find(firstId))
            db.shoppingDao().insert(original.copy(id = secondId, name = "Outro produto"))
            val groups = db.shoppingCollectionDao()
            groups.save(ShoppingCollection("a", "Projeto A"))
            groups.save(ShoppingCollection("b", "Projeto B"))
            groups.link(CollectionProduct("a", firstId))
            groups.link(CollectionProduct("b", firstId))
            groups.link(CollectionProduct("b", secondId))
            val date = LocalDate.now().minusMonths(2).withDayOfMonth(1)
            val month = YearMonth.from(date)
            val finance = FinanceRepository(db)
            val command = command(firstId).copy(date = date, products = mapOf(firstId to 1_000L, secondId to 1_000L),
                cards = listOf(CheckoutCardComponent("one", "card", 31, 1, BigDecimal("10"), null)))
            val result = repository.confirmCheckout(command)
            val costs = repository.observeCheckoutCosts().first()
            val memberships = groups.observeProducts().first()
            val subtotals = memberships.groupBy { it.collectionId }.mapValues { (_, links) ->
                links.sumOf { costs.getValue(it.productId) }
            }
            assertEquals(mapOf(firstId to 1_050L, secondId to 1_050L), costs)
            assertEquals(mapOf("a" to 1_050L, "b" to 2_100L), subtotals)
            assertEquals(2_100L, costs.values.sum())
            assertEquals(costs, result.productEffectiveCosts())

            val beforePayment = finance.observeLedger(month).first()
            assertEquals(1_000L, beforePayment.summary.cashExpenseCents)
            assertEquals(1_100L, beforePayment.summary.openOtherObligationsCents)
            assertEquals(1_000L, beforePayment.transactions.single().amountCents)

            val card = checkNotNull(db.cardsDao().card("card"))
            CardRepository(db).setPaid(card, month, true, date.plusDays(1))
            val afterPayment = finance.observeLedger(month).first()
            assertEquals(0L, afterPayment.summary.openOtherObligationsCents)
            assertEquals(1_100L, afterPayment.summary.cardRealizedCents)
            assertEquals(2_100L, afterPayment.summary.cashExpenseCents)
            assertEquals(listOf(1_000L, 1_100L), afterPayment.transactions.map { it.amountCents }.sorted())
            assertEquals(costs, repository.observeCheckoutCosts().first())
        }
    }

    @Test fun advancesCheckoutPartAtomicallyAndReconcilesCostsUntilReversal() = runBlocking {
        withDatabase { db, repository, firstId ->
            val secondId = 2L
            val item = checkNotNull(db.shoppingDao().find(firstId))
            db.shoppingDao().update(item.copy(status = ListStatus.CART))
            db.shoppingDao().insert(item.copy(id = secondId, name = "Outro", status = ListStatus.CART))
            val today = LocalDate.now().withDayOfMonth(1)
            val month = YearMonth.from(today)
            val command = command(firstId).copy(date = today, products = mapOf(firstId to 1_000L, secondId to 1_000L))
            val confirmed = repository.confirmCheckout(command)
            val purchaseId = confirmed.cardPurchaseIds().first()
            val card = checkNotNull(db.cardsDao().card("card"))
            val cards = CardRepository(db)
            val move = br.com.contasalfa.finance.CardAdvance(2, month, 37L)
            repeat(2) { cards.advance(purchaseId, move, today) }
            val adjusted = checkNotNull(db.checkoutDao().record(command.id))
            assertEquals(confirmed.request, adjusted.request)
            assertEquals(2_063L, repository.observeCheckoutCosts().first().values.sum())
            assertEquals(813L, db.cardSnapshot().invoice(card, month).total)
            assertEquals(250L, db.cardSnapshot().invoice(card, month.plusMonths(1)).total)
            assertEquals(1_000L, db.financeDao().findTransaction(checkNotNull(adjusted.cashExpenseId))?.amountCents)
            assertEquals(adjusted, repository.confirmCheckout(command))

            cards.setPaid(card, month, true, today)
            assertTrue(runCatching { cards.reverseAdvance(purchaseId, 2) }.isFailure)
            assertTrue(runCatching { repository.reverseCheckoutForProduct(firstId) }.isFailure)
            assertEquals(adjusted, db.checkoutDao().record(command.id))
            cards.setPaid(card, month, false, today)

            repeat(2) { cards.reverseAdvance(purchaseId, 2) }
            assertEquals(confirmed.productEffectiveCosts(), repository.observeCheckoutCosts().first())
            assertEquals(550L, db.cardSnapshot().invoice(card, month.plusMonths(1)).total)

            cards.advance(purchaseId, move, today)
            cards.correct(card, month, 900L, null)
            val protected = db.checkoutDao().record(command.id)
            assertTrue(runCatching { repository.reverseCheckoutForProduct(firstId) }.isFailure)
            assertTrue(runCatching { cards.reverseAdvance(purchaseId, 2) }.isFailure)
            assertEquals(protected, db.checkoutDao().record(command.id))
            cards.correct(card, month, null, null)
            assertTrue(repository.reverseCheckoutForProduct(firstId))
            assertTrue(db.cardsDao().purchases().isEmpty())
            assertTrue(repository.observeCheckoutCosts().first().isEmpty())
            val historical = checkNotNull(db.checkoutDao().record(command.id))
            assertEquals(2_063L, historical.productEffectiveCosts(includeReversed = true).values.sum())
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
