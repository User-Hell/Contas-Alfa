package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProjectionCorridorTest {
    private val today = LocalDate.of(2026, 12, 1)
    private val month = YearMonth.of(2027, 1)

    @Test
    fun economyCannotRemoveMoreThanVariableSpending() {
        val projection = ShoppingProjection(
            listOf(MonthlySummary(month, 0L, 10_000L, 2_000L, plannedFixedCents = 9_000L)), today,
        )
        val period = projection.months(3).first()
        assertEquals(90.0, requireNotNull(period.commitmentPercentage(false)), .0001)
        assertEquals(110.0, requireNotNull(period.commitmentPercentage(true)), .0001)
        assertEquals(ProjectionScenarioMargins(1_000L, -1_000L, -1_500L), period.scenarioMargins(4_000L, 500L))
        assertNull(projection.months(3)[1].scenarioMargins(4_000L, 500L))
    }

    @Test
    fun zeroIncomeDoesNotProduceAnInfiniteRatio() {
        val period = ShoppingProjection(listOf(MonthlySummary(month, 0L, 0L, null)), today)
            .months(3).first()
        assertNull(period.commitmentPercentage(true))
        assertNull(period.scenarioMargins(100L, 0L)?.economical)
    }
}
