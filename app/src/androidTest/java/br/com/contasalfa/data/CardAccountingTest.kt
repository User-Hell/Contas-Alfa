package br.com.contasalfa.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.finance.calculateMonthlyBudget
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CardAccountingTest {
    private val november = YearMonth.of(2026, 11)

    @Test fun confirmingBankAmountKeepsInvoiceOpenAndPreservesTheForecast() = runBlocking {
        useCard { repository, _, card ->
            repository.correct(card, november, 9_000L, null)
            val original = repository.state.first().invoice(card, november)
            repository.confirmValue(original, 10_000L)
            val confirmed = repository.state.first().invoice(card, november)
            assertEquals(9_000L, confirmed.saved?.expectedCents)
            assertEquals(10_000L, confirmed.saved?.actualCents)
            assertFalse(confirmed.paid)
            assertEquals(0L, confirmed.paidCents)
            assertTrue(runCatching { repository.confirmValue(original, 8_000L) }.isFailure)
            repository.purchase(card.id, 12_000L, 1, november.atDay(8), "Compra", "")
            val updated = repository.state.first().invoice(card, november)
            assertEquals(12_000L, updated.total)
            assertEquals(12_000L, updated.remainingCents)
            assertTrue(updated.payments.isEmpty())
        }
    }

    @Test fun twelveInstallmentsBeforeClosingBookOnlyTheFirst100Reais() = runBlocking {
        useCard { repository, finance, card ->
            val date = november.atDay(9)
            repository.purchase(card.id, 120_000L, 12, date, "Compra", "")
            val model = repository.state.first()
            val purchase = model.purchases.single()
            assertEquals(november, purchase.start)
            assertEquals(november.plusMonths(11), purchase.end)
            assertEquals(List(12) { 10_000L }, model.parts(purchase).map { it.cents })
            val ledger = finance.observeLedger(november).first()
            val budget = calculateMonthlyBudget(ledger.summary.copy(incomeCents = 80_000), date)
            assertEquals(70_000L, budget.canSpendCents)
            val withLimit = calculateMonthlyBudget(ledger.summary.copy(incomeCents = 80_000, limitCents = 15_000), date)
            assertEquals(15_000L, withLimit.canSpendCents)
        }
    }

    @Test fun afterClosingBooksFirstPartTodayAndDoesNotRepeatItNextMonth() = runBlocking {
        useCard { repository, _, card ->
            val date = november.atDay(11)
            repository.purchase(card.id, 120_000L, 12, date, "Compra", "")
            val model = repository.state.first()
            val next = november.plusMonths(1)
            assertEquals(next, model.purchases.single().start)
            assertEquals(10_000L, model.invoice(card, next).total)
            assertEquals(10_000L, model.booked(november, date))
            assertEquals(0L, model.booked(next, next.atEndOfMonth()))
            assertEquals(10_000L, model.booked(next.plusMonths(1), next.plusMonths(1).atEndOfMonth()))
        }
    }

    @Test fun installmentEndingNextMonthFreesItsMonthlyAmount() = runBlocking {
        useCard { repository, _, card ->
            repository.purchase(card.id, 20_000L, 2, november.atDay(8), "Compra", "")
            val state = repository.state.first()
            val next = november.plusMonths(1)
            assertEquals(next, state.purchases.single().end)
            assertEquals(10_000L, state.invoice(card, next).total)
            assertEquals(0L, state.invoice(card, next.plusMonths(1)).total)
        }
    }

    @Test fun paidInvoiceWithEstimateIsOneRealizedExpenseAndKeepsBudgetStable() = runBlocking {
        useCard { repository, finance, card ->
            val date = november.atDay(10)
            repository.purchase(card.id, 4_000L, 1, date, "Compra", "")
            repository.correct(card, november, 12_700L, null)
            val unpaid = finance.observeLedger(november).first()
            assertTrue(unpaid.transactions.isEmpty())
            val before = repository.state.first().invoice(card, november)
            assertEquals(4_000L, before.detailed)
            assertEquals(8_700L, before.remainder)
            repository.setPaid(card, november, true, date)
            repository.setPaid(card, november, true, date.plusDays(1))
            val paid = finance.observeLedger(november).first()
            assertEquals(12_700L, paid.transactions.single().amountCents)
            assertEquals(date.toEpochDay(), paid.transactions.single().dateEpochDay)
            assertEquals(12_700L, paid.summary.cardBookedCents)
            assertEquals(unpaid.summary.cardBookedCents, paid.summary.cardBookedCents)
            assertEquals(12_700L, calculateMonthlyBudget(paid.summary, date).realizedSpendingCents)
        }
    }

    @Test fun cancelledInstallmentsPreservePaidAmountsAndCanBeUndone() = runBlocking {
        useCard { repository, _, card ->
            repository.purchase(card.id, 30_000L, 3, november.atDay(8), "Compra", "")
            repository.setPaid(card, november, true, november.atDay(20))
            val id = repository.state.first().purchases.single().id
            val undo = checkNotNull(repository.stop(id, november, "Cancelado"))
            val cancelled = repository.state.first()
            assertEquals("Cancelado", cancelled.purchases.single().stoppedAs)
            assertEquals(10_000L, cancelled.invoice(card, november).total)
            assertEquals(0L, cancelled.invoice(card, november.plusMonths(1)).total)
            undo()
            val restored = repository.state.first()
            assertNull(restored.purchases.single().stoppedAs)
            assertEquals(10_000L, restored.invoice(card, november.plusMonths(1)).total)
        }
    }

    @Test fun creditWithManualDueDateReservesFirstPartInItsCompetence() = runBlocking {
        useCard { _, finance, _ ->
            val bought = november.atDay(15)
            val due = november.plusMonths(1).atDay(6)
            finance.saveTransaction(TransactionEntity(120_000L, "Sem cartão", TransactionType.EXPENSE,
                bought.toEpochDay(), "Compras"), due, 12)
            val current = finance.observeLedger(november).first().summary.copy(incomeCents = 50_000)
            val next = finance.observeLedger(YearMonth.from(due)).first().summary.copy(incomeCents = 50_000)
            assertEquals(50_000L, calculateMonthlyBudget(current, bought).canSpendCents)
            assertEquals(40_000L, calculateMonthlyBudget(next, due).canSpendCents)
        }
    }

    private suspend fun useCard(block: suspend (CardRepository, FinanceRepository, BankCard) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, ContasAlfaDatabase::class.java).build()
        try {
            val repository = CardRepository(db)
            repository.saveCard("Nubank", 0xFF8067F2, 10, 20, null)
            block(repository, FinanceRepository(db), repository.state.first().cards.single())
        } finally {
            db.close()
        }
    }
}
