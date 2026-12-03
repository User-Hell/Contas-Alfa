package br.com.contasalfa.finance

import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InsightSpendingPatternsTest {
    private val month = YearMonth.of(2026, 3)
    private val summary = MonthlySummary(month, 0, 0, null, financialMonthStartDay = 15)
    private val previous = summary.copy(month = month.minusMonths(1))

    @Test fun dailyTotalsFollowCustomCompetenceAndReconcileWithMonthlyTotals() {
        val start = month.atDay(15)
        val rows = listOf(
            item(start.minusDays(1), 900, "Outro período"),
            item(start, 100, "Mercado"),
            item(start, 400, "Mercado"),
            item(start, 99, "Salário", TransactionType.INCOME),
            item(start.plusMonths(1).minusDays(1), 300, "Ônibus"),
            item(start.plusMonths(1), 800, "Outro período"),
        )
        val current = monthlyInsights(summary, rows, previous)

        assertEquals(start, current.dailySpending.first().date)
        assertEquals(start.plusMonths(1).minusDays(1), current.dailySpending.last().date)
        assertEquals(500L, current.dailySpending.first().cents)
        assertEquals(2, current.dailySpending.first().count)
        assertEquals(0, current.dailySpending[1].count)
        assertEquals(800L, current.dailySpending.sumOf { it.cents })
        assertEquals(current.recordedExpenses, current.dailySpending.sumOf { it.count })
    }

    @Test fun compositionTracksNewAndRemovedCategoriesAndReconcilesDifferences() {
        val day = month.atDay(15)
        val rows = listOf(item(day, 500, "Mercado"), item(day, 400, "Nova"))
        val priorRows = listOf(item(day.minusMonths(1), 800, "Mercado"), item(day.minusMonths(1), 200, "Antiga"))
        val current = monthlyInsights(summary, rows, previous)
        val compared = checkNotNull(recordedSpendingComparison(summary, current, previous, priorRows, day.plusMonths(1)))

        assertEquals(listOf("Nova", "Mercado", "Antiga"), compared.categories.map { it.category })
        assertEquals(-100L, compared.categories.sumOf { it.difference })
        assertEquals(compared.difference, compared.categories.sumOf { it.difference })
        assertEquals(-10.0, checkNotNull(compared.percentage), 0.0)
        assertEquals(450L, checkNotNull(compared.currentAverage))
        assertEquals(500L, checkNotNull(compared.previousAverage))
        assertNull(compared.categories[0].percentage)
        assertEquals(-37.5, checkNotNull(compared.categories[1].percentage), 0.0)
        assertEquals(-100.0, checkNotNull(compared.categories[2].percentage), 0.0)
    }

    @Test fun partialPeriodsAndMissingCoverageDifferFromObservedZeroSpending() {
        val day = month.atDay(15)
        val current = monthlyInsights(summary, listOf(item(day, 1200, "Mercado")), previous)
        val incomeOnly = listOf(item(day.minusMonths(1), 3000, "Salário", TransactionType.INCOME))

        assertNull(recordedSpendingComparison(summary, current, previous, incomeOnly, day.plusMonths(1).minusDays(1)))
        assertNull(recordedSpendingComparison(summary, current, previous, emptyList(), day.plusMonths(1)))
        assertNull(recordedSpendingComparison(summary, current, previous.copy(financialMonthStartDay = 1), incomeOnly, day.plusMonths(1)))
        val observedZero = checkNotNull(recordedSpendingComparison(summary, current, previous, incomeOnly, day.plusMonths(1)))
        assertEquals(0L, observedZero.previousTotal)
        assertNull(observedZero.previousAverage)
        assertNull(observedZero.percentage)
        assertNull(observedZero.categories.single().percentage)
    }

    private fun item(date: LocalDate, cents: Long, category: String, type: TransactionType = TransactionType.EXPENSE) =
        TransactionEntity(cents, "", type, date.toEpochDay(), category)
}
