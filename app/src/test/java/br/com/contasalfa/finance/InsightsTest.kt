package br.com.contasalfa.finance

import br.com.contasalfa.data.STATEMENT_LEDGER_ID
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InsightsTest {
    private val february = YearMonth.of(2024, 2)

    @Test
    fun groupsRecordedSpendingAndKeepsUnitemizedCreditOutsideDatedFlows() {
        val inputs = listOf(
            item(february, 1, 1000, "Mercado"),
            item(february, 8, 500, "Mercado"),
            item(february, 29, 750, "Ônibus"),
            item(february, 7, 4000, "Salário", TransactionType.INCOME),
            item(february.plusMonths(1), 1, 4000, "Outro mês"),
        )
        val stats = monthlyInsights(
            MonthlySummary(february, 2500, 4000, null, creditCents = 750, expectedCreditCents = 1000),
            inputs,
            MonthlySummary(february.minusMonths(1), 900, 3000, null),
        )

        assertEquals(listOf(CategorySpending("Mercado", 1500, 2), CategorySpending("Ônibus", 750, 1)),
            stats.categories)
        assertEquals(3, stats.recordedExpenses)
        assertEquals(250L, stats.unitemizedCreditCents)
        assertEquals(WeeklyFlow(1, 7, 4000, 1000), stats.weeklyFlow.first())
        assertEquals(WeeklyFlow(8, 14, 0, 500), stats.weeklyFlow[1])
        assertEquals(WeeklyFlow(29, 29, 0, 750), stats.weeklyFlow.last())
        assertEquals(900L, stats.previousMonth?.spentCents)
    }

    @Test
    fun handlesAnEmptyMonthWithoutInferringMissingPreviousData() {
        val nonLeapFebruary = YearMonth.of(2025, 2)
        val stats = monthlyInsights(
            MonthlySummary(nonLeapFebruary, 0, 0, null),
            emptyList(),
            MonthlySummary(nonLeapFebruary.minusMonths(2), 100, 100, null),
        )
        assertEquals(0, stats.recordedExpenses)
        assertEquals(emptyList<CategorySpending>(), stats.categories)
        assertEquals(4, stats.weeklyFlow.size)
        assertEquals(WeeklyFlow(22, 28, 0, 0), stats.weeklyFlow.last())
        assertEquals(0L, stats.unitemizedCreditCents)
        assertNull(stats.previousMonth)
    }

    @Test
    fun countsUndetailedStatementPaymentInTheWeekItWasActuallyPaid() {
        val payment = item(february, 8, 12_000, "Fatura").copy(id = STATEMENT_LEDGER_ID)
        val stats = monthlyInsights(MonthlySummary(february, 12_000, 0, null), listOf(payment), null)

        assertEquals(listOf(CategorySpending("Fatura", 12_000, 1)), stats.categories)
        assertEquals(1, stats.recordedExpenses)
        assertEquals(WeeklyFlow(8, 14, 0, 12_000), stats.weeklyFlow[1])
    }

    @Test
    fun fallbackLedgerTotalsExcludeTransactionsOutsideTheSelectedMonth() {
        val inputs = listOf(
            item(february, 1, 300_000, "Salário", TransactionType.INCOME),
            item(february, 8, 80_000, "Fatura"),
            item(february.plusMonths(1), 1, 12_000, "Fatura"),
        )
        val summary = summaryFromRealizedLedger(february, inputs)
        val budget = calculateMonthlyBudget(summary, february.atDay(28))

        assertEquals(300_000L, budget.receivedIncomeCents)
        assertEquals(80_000L, budget.cashExpenseCents)
        assertEquals(220_000L, budget.realBalanceCents)
    }

    private fun item(
        month: YearMonth, day: Int, cents: Long, category: String, type: TransactionType = TransactionType.EXPENSE,
    ) = TransactionEntity(cents, "", type, month.atDay(day).toEpochDay(), category)
}
