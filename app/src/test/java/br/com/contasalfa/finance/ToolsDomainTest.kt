package br.com.contasalfa.finance

import br.com.contasalfa.data.CardSnapshot
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolsDomainTest {
    private val today = LocalDate.of(2026, 11, 25)
    private val month = YearMonth.from(today)

    @Test fun planKeepsOutstandingFixedCostsAndAvoidsCountingSavingsTwice() {
        val pending = MonthlySummary(month, 0, 250_000, 180_000,
            pendingFixedCents = 100_000, savingsTargetCents = 40_000, savedCents = 10_000, cardInvoiceCents = 10_000)
        val paid = pending.copy(spentCents = 100_000, fixedSpentCents = 100_000, pendingFixedCents = 0)
        assertEquals(80_000L, calculateMonthlyBudget(pending, today).planOverrunCents)
        assertEquals(80_000L, calculateMonthlyBudget(paid, today).planOverrunCents)
        assertEquals(140_000L, calculateMonthlyBudget(pending, today).plannedBalanceCents)
    }

    @Test fun notifiesOnlyOnTransitionAndAtMostOncePerDay() {
        assertTrue(shouldNotifyPlan(100, wasOver = false, sentToday = false))
        assertEquals(false, shouldNotifyPlan(100, wasOver = true, sentToday = false))
        assertEquals(false, shouldNotifyPlan(100, wasOver = false, sentToday = true))
        assertEquals(false, shouldNotifyPlan(0, wasOver = false, sentToday = false))
    }

    @Test fun skipsPaidIncomeAndUndatedItemsAndClampsDueDay() {
        val original = FixedCommitment("rent", "Aluguel", 90_000, false, month, false, dueDay = 31)
        val entries = listOf(original, original.copy(id = "paid", settled = true),
            original.copy(id = "income", income = true), original.copy(id = "undated", dueDay = null))
        val due = upcomingPayments(today, listOf(month to entries), CardSnapshot(), listOf(month))
        assertEquals(listOf(LocalDate.of(2026, 11, 30)), due.map { it.due })
        assertEquals("fixed:rent", due.single().preferenceKey)
    }

    @Test fun anUpcomingPartialObligationUsesTheOpenBalanceAndStoredDueDate() {
        val partial = FixedCommitment("rent", "Aluguel", 90_000, false, month.minusMonths(1), false,
            dueDay = 3, competence = month, remainingCents = 30_000, due = today.plusDays(2))
        val paid = partial.copy(id = "paid", remainingCents = 0)
        val due = upcomingPayments(today, listOf(month to listOf(partial, paid), month to listOf(partial)),
            CardSnapshot(), listOf(month)).single()
        assertEquals(30_000L, due.cents)
        assertEquals(today.plusDays(2), due.due)
        assertEquals("fixed:rent:$month", due.occurrence)
    }

    @Test fun monthlyFixedDisplayOmitsPriorDebtAndInstallmentsAlreadyInTheInvoice() {
        val item = FixedCommitment("rent", "Aluguel", 90_000, false, month.minusMonths(1), false, competence = month)
        val salary = item.copy(id = "salary", cents = 300_000, income = true)
        val prior = item.copy(competence = month.minusMonths(1))
        val included = item.copy(id = "credit", cents = 20_000, transactionId = 1)
        val totals = fixedMonthlyTotals(listOf(item, prior, included, salary), statementCents = 20_000, competence = month)
        assertEquals(300_000L, totals.incomeCents)
        assertEquals(110_000L, totals.expenseCents)
    }

    @Test fun priceEstimatesUseRecordedSpendingAndCheckEachInstallment() {
        val history = (1L..3).map { MonthlySummary(month.minusMonths(it), 20_000, 0, null) }
        val current = MonthlySummary(month, 70_000, 100_000, null)
        val future = MonthlySummary(month.plusMonths(1), 0, 100_000, null, pendingFixedCents = 70_000, cardInvoiceCents = 0)
        val projection = ShoppingProjection(history + current + future + future.copy(month = month.plusMonths(2), pendingFixedCents = 0), today)
        assertTrue(projection.label(20_000).startsWith("Cabe agora"))
        assertEquals("A partir de 01/01/2027", projection.label(90_000))
        assertEquals(listOf(15_000L, -5_000L), projection.installments(30_000, 2).map { it.remainingCents })
    }

    @Test fun historyChoosesMostUsedCategoryAndMostRecentAmount() {
        val recent = TransactionEntity(1_800, "Cafe expresso", TransactionType.EXPENSE, 3, "Lazer")
        val repeated = recent.copy(amountCents = 1_500, description = "Café  expresso!", dateEpochDay = 1, category = "Alimentação")
        val suggestions = TransactionSuggestions(listOf(recent, repeated, repeated.copy(dateEpochDay = 2)))
        assertEquals("Alimentação", suggestions.matching("café", TransactionType.EXPENSE)?.category)
        assertEquals(1_800L, suggestions.matching("CAFÉ EXPRESSO", TransactionType.EXPENSE)?.amountCents)
        assertEquals(1_500L, suggestions.frequent.single().amountCents)
    }
}
