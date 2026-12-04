package br.com.contasalfa.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.creditExposure
import br.com.contasalfa.finance.GoalStatus
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ObligationPaymentsTest {
    @Test fun editingThePlanTargetPreservesTheSavedAmountAndLedger() = runBlocking {
        useRepositories { _, finance, _, _ ->
            val month = YearMonth.now()
            finance.setSavings(month, 3_000, 700)
            val before = finance.observeTransactions(month).first()
            finance.setSavingsTarget(month, 5_000)
            val revised = finance.observeSummary(month).first()
            assertEquals(5_000L, revised.savingsTargetCents)
            assertEquals(700L, revised.savedCents)
            assertEquals(before, finance.observeTransactions(month).first())
            finance.setSavingsTarget(month, null)
            assertEquals(700L, finance.observeSummary(month).first().savedCents)
        }
    }

    @Test fun contributionUsesOnlyCashInsideTheConfiguredCompetence() = runBlocking {
        val today = LocalDate.now()
        val month = br.com.contasalfa.finance.financialCompetence(today, 31)
        val opening = br.com.contasalfa.finance.FinancialMonth(month, 31).start
        useRepositories(startDay = 31) { _, finance, _, reserves ->
            fun receipt(amount: Long, date: LocalDate) =
                TransactionEntity(amount, "Receita", TransactionType.INCOME, date.toEpochDay(), "Salário")
            finance.saveTransaction(receipt(20_000, opening.minusDays(1)), null, 1)
            reserves.save(ReserveAccount("competence-goal", "Meta", 30_000, 0, "HIGH", "ACTIVE", null))
            assertEquals(0L, freeReserveCash(finance.budgetForReserveMovement(today, 31)))
            assertTrue(runCatching { reserves.move("blocked", today, mapOf("competence-goal" to 1L)) }.isFailure)
            finance.saveTransaction(receipt(10_000, opening), null, 1)
            assertEquals(10_000L, freeReserveCash(finance.budgetForReserveMovement(today, 31)))
            reserves.move("allowed", today, mapOf("competence-goal" to 10_000L))
            assertEquals(0L, freeReserveCash(finance.budgetForReserveMovement(today, 31)))
            assertTrue(runCatching { reserves.move("blocked-again", today, mapOf("competence-goal" to 1L)) }.isFailure)
            assertEquals(10_000L, reserves.state.first().single().savedCents)
        }
    }

    @Test fun goalStatusActionsPreserveCashAndRejectArchivingAnAccountWithBalance() = runBlocking {
        useRepositories { _, finance, _, reserves ->
            val date = LocalDate.now()
            val month = YearMonth.from(date)
            finance.saveTransaction(TransactionEntity(10_000, "Receita", TransactionType.INCOME,
                date.toEpochDay(), "Salário"), null, 1)
            reserves.save(ReserveAccount("a", "Meta A", 10_000, 2_000, "HIGH", "ACTIVE", null))
            reserves.move("deposit-status", date, mapOf("a" to 1_000L))
            val ledger = finance.observeTransactions(month).first()
            reserves.changeGoalStatus("a", GoalStatus.ACTIVE, GoalStatus.PAUSED)
            assertTrue(runCatching { reserves.changeGoalStatus("a", GoalStatus.ACTIVE, GoalStatus.ARCHIVED) }.isFailure)
            assertTrue(runCatching { reserves.changeGoalStatus("a", GoalStatus.PAUSED, GoalStatus.ARCHIVED) }.isFailure)
            assertEquals(1_000L, reserves.state.first().single { it.account.id == "a" }.savedCents)
            reserves.changeGoalStatus("a", GoalStatus.PAUSED, GoalStatus.ACTIVE)
            reserves.move("withdrawal-status", date, mapOf("a" to -1_000L))
            reserves.changeGoalStatus("a", GoalStatus.ACTIVE, GoalStatus.ARCHIVED)
            val archived = reserves.state.first().single { it.account.id == "a" }
            assertEquals("ARCHIVED", archived.account.status)
            assertEquals(2_000L, archived.account.monthlyCents)
            assertEquals(ledger, finance.observeTransactions(month).first())
            assertEquals(2, reserves.history.first().size)
        }
    }

    @Test fun reserveBatchIsAtomicAndIdempotentAndDoesNotCreateExpenses() = runBlocking {
        useRepositories { _, finance, _, reserves ->
            val date = LocalDate.now()
            val month = YearMonth.from(date)
            finance.saveTransaction(TransactionEntity(80_000, "Salário", TransactionType.INCOME,
                date.toEpochDay(), "Salário"), null, 1)
            reserves.save(ReserveAccount("a", "Meta A", 30_000, 0, "HIGH", "ACTIVE", null))
            reserves.save(ReserveAccount(EMERGENCY_RESERVE_ID, "Reserva", 50_000, 0, "HIGH", "ACTIVE", null))
            assertTrue(runCatching { reserves.move("bad", date, mapOf("a" to 5_000L, "missing" to 500L)) }.isFailure)
            assertTrue(reserves.history.first().isEmpty())

            val distribution = mapOf("a" to 20_000L, EMERGENCY_RESERVE_ID to 10_000L)
            repeat(2) { reserves.move("deposit", date, distribution) }
            assertEquals(2, reserves.history.first().size)
            assertTrue(runCatching { reserves.move("deposit", date, mapOf("a" to 1L)) }.isFailure)
            assertTrue(runCatching { reserves.save(ReserveAccount("a", "Meta A", 30_000, 0,
                "HIGH", GoalStatus.ARCHIVED.name, null)) }.isFailure)
            val budget = calculateMonthlyBudget(finance.observeSummary(month).first(), date)
            assertEquals(80_000L, budget.realBalanceCents)
            assertEquals(50_000L, budget.availability.nowCents)
            assertEquals(0L, budget.cashExpenseCents)

            reserves.move("first-withdrawal", date, mapOf(EMERGENCY_RESERVE_ID to -2_000L))
            reserves.move("second-withdrawal", date, mapOf(EMERGENCY_RESERVE_ID to -3_000L))
            val emergency = reserves.state.first().single { it.account.id == EMERGENCY_RESERVE_ID }
            assertEquals(5_000L, emergency.savedCents)
            assertEquals(10_000L, checkNotNull(emergency.account.referenceCents))
            assertEquals(55_000L, calculateMonthlyBudget(finance.observeSummary(month).first(), date).availability.nowCents)
            assertEquals(1, finance.observeTransactions(month).first().size)
        }
    }

    @Test fun fixedHistoryUsesPaymentYearAndUpdatesAfterReversal() = runBlocking {
        useRepositories { planning, finance, _, _ ->
            val previous = YearMonth.of(2025, 12)
            val next = previous.plusMonths(1)
            val due = planning.addFixed(previous, FixedDraft("Serviço", 1_000, false, 31, "", null, null, null))
            val salary = planning.addFixed(next, FixedDraft("Receita", 5_000, true, 2, "", null, null, null))
            planning.recordPayment(previous, due, 400, false, next.atDay(2))
            planning.recordPayment(previous, due, 600, true, next.atDay(3))
            planning.recordPayment(next, salary, 5_000, true, next.atDay(2))
            assertTrue(planning.realizationHistory(2025).first().isEmpty())

            val rows = planning.realizationHistory(2026).first()
            val expense = br.com.contasalfa.finance.fixedHistoryTotals(rows, false, due)
            assertEquals(1_000L, expense.total)
            assertEquals(1_000L, expense.average)
            assertEquals(listOf(600L, 400L), expense.byMonth.getValue(next).map { it.cents })
            assertEquals(5_000L, br.com.contasalfa.finance.fixedHistoryTotals(rows, true, salary).total)
            assertEquals(listOf(400L, 600L, 5_000L), finance.observeTransactions(next).first().map { it.amountCents }.sorted())

            planning.revertPayment(previous, due, next.atDay(3))
            val after = br.com.contasalfa.finance.fixedHistoryTotals(planning.realizationHistory(2026).first(), false, due)
            assertEquals(400L, after.total)
            assertEquals(listOf(400L, 5_000L), finance.observeTransactions(next).first().map { it.amountCents }.sorted())
        }
    }

    @Test fun realAdvanceMovesOnlyOnePartProtectsPaidBillsAndCanBeReversed() = runBlocking {
        useRepositories { _, finance, cards, _ ->
            val month = YearMonth.of(2026, 6)
            val day = month.atDay(10)
            cards.saveCard("Cartão", 0, 20, 25, 10_000)
            val card = cards.state.first().cards.single()
            cards.purchase(card.id, 3_000, 3, month.atDay(1), "Compra", "", purchaseId = "advance")
            val move = br.com.contasalfa.finance.CardAdvance(3, month, 100)
            val before = finance.observeTransactions(month).first()
            repeat(2) { cards.advance("advance", move, day) }
            val after = cards.state.first()
            assertEquals(1_900L, after.invoice(card, month).total)
            assertEquals(0L, after.invoice(card, month.plusMonths(2)).total)
            assertEquals(2_900L, after.creditExposure(card).usedCents)
            assertEquals(before, finance.observeTransactions(month).first())
            cards.recordPayment(card, month, 100, false, month.atDay(25))
            assertTrue(runCatching { cards.reverseAdvance("advance", 3) }.isFailure)
            assertTrue(runCatching { cards.advance("advance", move.copy(index = 2), day) }.isFailure)
            cards.revertPayment(card, month, month.atDay(25))
            repeat(2) { cards.reverseAdvance("advance", 3) }
            val restored = cards.state.first()
            assertEquals(1_000L, restored.invoice(card, month.plusMonths(2)).total)
            assertEquals(3_000L, restored.creditExposure(card).usedCents)
            assertEquals(before, finance.observeTransactions(month).first())
        }
    }

    @Test fun installmentStopPreviewMatchesTheWriteAndUndoWithAnInvoiceAlreadyPaid() = runBlocking {
        useRepositories { _, finance, cards, _ ->
            val month = YearMonth.of(2025, 10)
            cards.saveCard("Cartão", 0L, 20, 25, null)
            val card = cards.state.first().cards.single()
            cards.purchase(card.id, 1_001, 3, month.atDay(1), "Compra", "Compras", purchaseId = "purchase")
            cards.setPaid(card, month, true, month.atDay(24))
            val before = cards.state.first()
            val purchase = before.purchases.single()
            val pad = br.com.contasalfa.finance.previewInstallmentStop(before, purchase, month)
            assertEquals(2, pad.removedCount)
            assertEquals(667L, pad.removedCents)
            assertEquals(1, pad.protectedCount)
            val ledger = finance.observeTransactions(month).first()
            val undo = checkNotNull(cards.stop(purchase.id, month, "Cancelado"))
            assertEquals(1, cards.state.first().parts(cards.state.first().purchases.single()).size)
            assertEquals(ledger, finance.observeTransactions(month).first())
            undo()
            val restored = cards.state.first()
            assertEquals(before.parts(purchase), restored.parts(restored.purchases.single()))
            assertEquals(ledger, finance.observeTransactions(month).first())
        }
    }

    @Test fun subscriptionResumesWithoutRestoringSkippedBillsOrDuplicatingTheLedger() = runBlocking {
        useRepositories { planning, finance, _, _ ->
            val month = YearMonth.of(2026, 1)
            val id = planning.addFixed(month, FixedDraft("Serviço", 12_000, false, 20, "", null, null, null,
                intervalMonths = 12, subscription = true))
            planning.setPaid(month, id, true)
            checkNotNull(planning.endFixed(month.plusMonths(1), id))
            planning.resumeSubscription(id, LocalDate.of(2027, 2, 1))
            val service = planning.subscriptions(LocalDate.of(2027, 2, 1)).first().single()
            assertEquals(1_000L, service.monthlyCents)
            assertEquals(12_000L, service.annualCents)
            assertEquals(YearMonth.of(2028, 1), service.next?.competence)
            assertEquals(0L, finance.observeSummary(YearMonth.of(2027, 1)).first().pendingFixedCents)
            assertEquals(12_000L, finance.observeSummary(YearMonth.of(2028, 1)).first().pendingFixedCents)
            assertEquals(1, planning.realizationHistory(LocalDate.now().year).first().size)
        }
    }

    @Test fun weeklyOccurrencesInOneCivilMonthKeepSeparatePaymentsAndFinancialCompetence() = runBlocking {
        useRepositories(startDay = 26) { planning, finance, _, _ ->
            val first = LocalDate.of(2027, 1, 26)
            val storedMonth = YearMonth.from(first)
            val financialMonth = br.com.contasalfa.finance.FinancialMonth(storedMonth, 26)
            val id = planning.addFixed(storedMonth, FixedDraft("Feira semanal", 2_000, false, null, "", null, null, null,
                intervalDays = 7, firstDue = first, variableAmount = true, note = "Estimativa da feira"))
            val rows = planning.commitments(storedMonth).first().filter { it.seriesId == id }
            assertEquals(listOf(0L, 7L, 14L, 21L, 28L).map(first::plusDays).filter { it in financialMonth },
                rows.map { it.due })
            assertTrue(rows.all { it.displayCompetence == storedMonth && it.variableAmount })
            assertEquals(rows.size, rows.map { it.id }.distinct().size)
            val paidAt = LocalDate.of(2027, 2, 5)
            val a = rows[0]
            val b = rows[1]
            assertTrue(runCatching { planning.setPaid(a.competence, a.id, true) }.isFailure)
            repeat(2) { planning.recordPayment(a.competence, a.id, 2_300, true, paidAt, "Ajuste no caixa") }
            planning.recordPayment(b.competence, b.id, 1_800, true, paidAt)
            assertEquals(4_100L, finance.observeLedger(storedMonth, 26).first().transactions
                .filter { it.description == "Feira semanal" }.sumOf { it.amountCents })
            val completed = planning.commitments(storedMonth).first().filter { it.seriesId == id }
            assertEquals("Ajuste no caixa", completed.first().payments.single().note)
            planning.updateFixedAppearance(id, "Recorrência editada", LimitIcon.GROCERIES, 0x29936e)
            val styled = planning.commitments(storedMonth).first().first { it.id == a.id }
            assertEquals("Recorrência editada", styled.note)
            assertEquals(LimitIcon.GROCERIES, styled.symbol)
            assertEquals("Ajuste no caixa", styled.payments.single().note)
            assertTrue(completed.drop(2).all { it.remainingCents == 2_000L })
            planning.revertPayment(a.competence, a.id, paidAt)
            val reopened = planning.commitments(storedMonth).first().filter { it.seriesId == id }
            assertEquals(2_000L, reopened.first().remainingCents)
            assertTrue(reopened[1].settled)
            val next = storedMonth.plusMonths(1)
            planning.reviseFutureAmount(next, id, 3_000, paidAt)
            assertEquals(2_000L, planning.commitments(storedMonth).first()
                .single { it.seriesId == id && it.due == LocalDate.of(2027, 2, 23) }.remainingCents)
            assertEquals(3_000L, planning.commitments(next).first()
                .single { it.seriesId == id && it.due == LocalDate.of(2027, 3, 2) }.remainingCents)
        }
    }

    @Test fun fortnightlyAnchorCrossesTheYearAndVisitsLeapDay() = runBlocking {
        useRepositories { planning, _, _, _ ->
            val anchor = LocalDate.of(2023, 12, 21)
            val id = planning.addFixed(YearMonth.from(anchor), FixedDraft("Receita quinzenal", 10_000, true,
                null, "", null, null, null, intervalDays = 14, firstDue = anchor))
            val jan = planning.commitments(YearMonth.of(2024, 1)).first().filter { it.seriesId == id }
            val feb = planning.commitments(YearMonth.of(2024, 2)).first().filter { it.seriesId == id }
            assertEquals(listOf(4, 18), jan.map { it.due?.dayOfMonth })
            assertEquals(listOf(1, 15, 29), feb.map { it.due?.dayOfMonth })
        }
    }

    @Test fun scheduledRevisionUsesConfiguredCompetenceAndPreservesPreviousForecast() = runBlocking {
        useRepositories(startDay = 26) { planning, _, _, _ ->
            val date = LocalDate.of(2027, 2, 5)
            val closed = YearMonth.of(2026, 12)
            val current = YearMonth.of(2027, 1)
            val future = YearMonth.of(2027, 2)
            val id = planning.addFixed(closed, FixedDraft("Internet", 8_000, false, 15, "", null, null, null))
            assertTrue(runCatching { planning.reviseFutureAmount(current, id, 9_000, date) }.isFailure)
            planning.reviseFutureAmount(future, id, 9_000, date)
            assertEquals(8_000L, planning.commitments(closed).first().single { it.id == id }.cents)
            assertEquals(8_000L, planning.commitments(current).first().single { it.id == id }.cents)
            assertEquals(9_000L, planning.commitments(future).first().single { it.id == id }.cents)
        }
    }

    @Test fun newCommitmentUsesExplicitStartAndKeepsItsCategoryAcrossOccurrences() = runBlocking {
        useRepositories { planning, _, _, _ ->
            val displayedMonth = YearMonth.now().plusMonths(3)
            val start = displayedMonth.plusMonths(1)
            val id = planning.addFixed(displayedMonth, FixedDraft("Internet", 8_000, false, 15, "", null, null, null,
                intervalMonths = 2, category = " Casa ", starts = start))
            assertTrue(planning.commitments(displayedMonth).first().none { it.id == id })
            assertEquals("Casa", planning.commitments(start).first().single { it.id == id }.category)
            assertTrue(planning.commitments(start.plusMonths(1)).first().none { it.id == id })
            assertEquals(8_000L, planning.commitments(start.plusMonths(2)).first().single { it.id == id }.cents)
        }
    }

    @Test fun annualFixedExpenseCommitsTheFullAmountOnlyInItsScheduledMonth() = runBlocking {
        useRepositories { planning, finance, _, _ ->
            val month = YearMonth.of(2025, 11)
            val id = planning.addFixed(month, FixedDraft("Serviço anual", 12_001, false,
                30, "", null, null, null, intervalMonths = 12))
            assertEquals(12_001L, finance.observeSummary(month).first().pendingFixedCents)
            assertEquals(0L, finance.observeSummary(month.plusMonths(1)).first().pendingFixedCents)
            val essential = planning.essentialFixedSources(month.plusMonths(1)).first().single()
            assertEquals(id, essential.id)
            assertEquals(12, essential.intervalMonths)
            assertEquals(1_000L, essential.monthlyCents)
            assertEquals(12_001L, finance.observeSummary(month.plusYears(1)).first().pendingFixedCents)
            planning.recordPayment(month, id, 12_001, true, month.atDay(30))
            assertEquals(12_001L, finance.observeTransactions(month).first().single().amountCents)
            assertEquals(0L, finance.observeSummary(month).first().pendingFixedCents)
        }
    }

    @Test fun anExceededCategoryDoesNotConsumeAnotherCategorysCarryover() = runBlocking {
        useRepositories { planning, finance, _, _ ->
            val month = YearMonth.of(2025, 11)
            val prior = month.minusMonths(1)
            planning.saveLimits(prior, listOf("Mercado", "Transporte").map { name ->
                CategoryLimitChange(null, name, 10_000, LimitIcon.GENERAL, recurring = true, carry = true)
            })
            suspend fun post(cents: Long, type: TransactionType, date: LocalDate, category: String) {
                finance.saveTransaction(TransactionEntity(cents, category, type, date.toEpochDay(), category), null, 1)
            }
            post(10_000, TransactionType.EXPENSE, prior.atDay(1), "Mercado")
            post(5_000, TransactionType.EXPENSE, prior.atDay(1), "Transporte")
            post(22_000, TransactionType.INCOME, month.atDay(1), "Salário")
            post(12_000, TransactionType.EXPENSE, month.atDay(1), "Mercado")
            post(2_000, TransactionType.EXPENSE, month.atDay(1), "Transporte")

            val ledger = finance.observeLedger(month).first()
            val summary = ledger.summary
            val budget = calculateMonthlyBudget(summary, month.atDay(2))
            assertEquals(25_000L, checkNotNull(summary.limitCents))
            assertEquals(14_000L, checkNotNull(summary.categoryLimitUsedCents))
            assertEquals(13_000L, checkNotNull(budget.limitRemainingCents))
            assertEquals(1, summary.overdrawnCategoryCount)
            assertTrue(budget.alert)
            assertEquals(8_000L, budget.realBalanceCents)
            assertEquals(8_000L, budget.availability.nowCents)
            assertEquals(3, ledger.transactions.size)

            val next = planning.limits(month.plusMonths(1)).first().associate { it.name to it.cents }
            assertEquals(mapOf("Mercado" to 10_000L, "Transporte" to 23_000L), next)
        }
    }

    @Test fun effectiveCategoryLimitReconcilesWithActualSpendingAndAvailableCash() = runBlocking {
        useRepositories { planning, finance, _, _ ->
            val month = YearMonth.of(2025, 11)
            val prior = month.minusMonths(1)
            planning.saveLimits(prior, listOf(
                CategoryLimitChange(null, "Mercado", 20_000, LimitIcon.GROCERIES, recurring = true, carry = true),
            ))
            suspend fun post(cents: Long, type: TransactionType, date: LocalDate, category: String) {
                finance.saveTransaction(TransactionEntity(cents, category, type, date.toEpochDay(), category), null, 1)
            }
            post(5_000, TransactionType.EXPENSE, prior.atDay(1), "Mercado")
            post(30_000, TransactionType.INCOME, month.atDay(1), "Salário")
            post(10_000, TransactionType.EXPENSE, month.atDay(1), "Mercado")

            val summary = finance.observeSummary(month).first()
            val limit = planning.limits(month).first().single()
            val budget = calculateMonthlyBudget(summary, month.atDay(2))
            assertEquals(35_000L, limit.cents)
            assertEquals(limit.cents, checkNotNull(summary.limitCents))
            assertEquals(20_000L, checkNotNull(summary.categoryLimitBaseCents))
            assertEquals(10_000L, checkNotNull(summary.categoryLimitUsedCents))
            assertEquals(25_000L, checkNotNull(budget.limitRemainingCents))
            assertEquals(20_000L, budget.availability.nowCents)
            assertEquals(10_000L, budget.freeMarginCents)
        }
    }

    @Test fun partialPaymentRepeatedThenDiscountSettlementAcrossMonths() = runBlocking {
        useRepositories { planning, finance, _, _ ->
            val today = LocalDate.now()
            val current = YearMonth.from(today)
            val dueMonth = current.minusMonths(1)
            val id = planning.addFixed(dueMonth, FixedDraft("Aluguel", 80_000, false, 8, "", null, 1, 1))
            val late = planning.commitments(current).first().single()
            assertTrue(late.overdue)
            assertEquals(dueMonth, late.competence)
            assertEquals(80_000L, finance.observeSummary(current).first().priorOpenObligationsCents)
            val partialDate = dueMonth.atDay(20)
            repeat(2) { planning.recordPayment(dueMonth, id, 30_000, false, partialDate) }
            val partial = planning.commitments(current).first().single()
            assertEquals(50_000L, partial.remainingCents)
            assertEquals(30_000L, partial.paidCents)
            assertEquals(30_000L, finance.observeTransactions(dueMonth).first().single().amountCents)
            assertTrue(finance.observeTransactions(current).first().isEmpty())
            assertEquals(-80_000L, calculateMonthlyBudget(finance.observeSummary(dueMonth).first(), today).plannedBalanceCents)

            planning.recordPayment(dueMonth, id, 45_000, true, today)
            assertTrue(planning.commitments(current).first().isEmpty())
            assertEquals(45_000L, finance.observeTransactions(current).first().single().amountCents)
            assertEquals(0L, finance.observeSummary(current).first().priorOpenObligationsCents)
            assertEquals(80_000L, planning.commitments(dueMonth).first().single().plannedCents)
            planning.revertPayment(dueMonth, id, today)
            assertEquals(50_000L, planning.commitments(current).first().single().remainingCents)
            planning.revertPayment(dueMonth, id, partialDate)
            assertEquals(80_000L, planning.commitments(current).first().single().remainingCents)
            assertTrue(finance.observeTransactions(dueMonth).first().isEmpty())
        }
    }

    @Test fun editsAndCancellationPreserveOriginalPlanAndOtherOccurrences() = runBlocking {
        useRepositories { planning, finance, _, _ ->
            val today = LocalDate.now()
            val month = YearMonth.from(today)
            val id = planning.addFixed(month, FixedDraft("Serviço", 80_000, false, null, "", null, null, null))
            planning.editAmount(month, id, 90_000)
            val changed = planning.commitments(month).first().single()
            assertEquals(80_000L, changed.plannedCents)
            assertEquals(90_000L, changed.remainingCents)
            assertEquals(80_000L, planning.commitments(month.plusMonths(1)).first().single().remainingCents)

            planning.recordPayment(month, id, 95_000L, true, today)
            val paid = planning.commitments(month).first().single()
            assertEquals(95_000L, paid.paidCents)
            assertEquals(80_000L, paid.plannedCents)
            assertTrue(paid.settled)
            assertTrue(runCatching { planning.cancelOccurrence(month, id) }.isFailure)
            planning.revertPayment(month, id, today)
            planning.cancelOccurrence(month, id)
            planning.cancelOccurrence(month, id)
            assertTrue(planning.commitments(month).first().isEmpty())
            assertTrue(finance.observeTransactions(month).first().isEmpty())
            assertEquals(80_000L, planning.commitments(month.plusMonths(1)).first().single().remainingCents)
        }
    }

    @Test fun cardInstallmentsRemainCoveredBySingleInvoiceAndPaymentsAreActualCash() = runBlocking {
        useRepositories { _, finance, cards, _ ->
            val today = LocalDate.now()
            val month = YearMonth.from(today)
            cards.saveCard("Cartão", 0L, 31, 15, null)
            val card = cards.state.first().cards.single()
            cards.purchase(card.id, 80_001L, 2, month.atDay(1), "Compra", "")
            val invoice = cards.state.first().invoice(card, month)
            assertEquals(40_001L, invoice.total)
            assertEquals(80_001L, cards.state.first().creditExposure(card).usedCents)
            assertEquals(40_001L, finance.observeSummary(month).first().openOtherObligationsCents)
            assertTrue(finance.observeTransactions(month).first().isEmpty())
            repeat(2) { cards.recordPayment(card, month, 10_000L, false, today) }
            val partial = cards.state.first().invoice(card, month)
            assertFalse(partial.paid)
            assertEquals(30_001L, partial.remainingCents)
            assertEquals(70_001L, cards.state.first().creditExposure(card).usedCents)
            assertEquals(10_000L, finance.observeTransactions(month).first().single().amountCents)
            cards.setPaid(card, month, true, today)
            cards.setPaid(card, month, true, today)
            assertEquals(40_001L, finance.observeTransactions(month).first().single().amountCents)
            assertEquals(0L, finance.observeSummary(month).first().openOtherObligationsCents)
            assertEquals(40_000L, cards.state.first().creditExposure(card).usedCents)
            cards.revertPayment(card, month, today)
            assertEquals(80_001L, cards.state.first().creditExposure(card).usedCents)
            assertTrue(finance.observeTransactions(month).first().isEmpty())
            assertEquals(40_001L, finance.observeSummary(month).first().openOtherObligationsCents)
        }
    }

    private suspend fun useRepositories(startDay: Int = 1, block: suspend (PlanningRepository, FinanceRepository, CardRepository, ReserveLedgerRepository) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, ContasAlfaDatabase::class.java).build()
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val prefs = PreferencesRepository(PreferenceDataStoreFactory.create(scope = scope) {
            File(context.cacheDir, "${UUID.randomUUID()}.preferences_pb")
        })
        try {
            val planning = PlanningRepository(db, prefs)
            prefs.setFinancialMonthStart(startDay)
            val finance = FinanceRepository(db, planning::importOnce)
            block(planning, finance, CardRepository(db), ReserveLedgerRepository(db, finance) { prefs.financialMonthStart.first() })
        } finally {
            db.close()
            scope.cancel()
        }
    }
}
