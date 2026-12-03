package br.com.contasalfa.finance

import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScenarioSimulationTest {
    @Test fun cumulativeImpactRetainsSignsAndStopsAtMissingReference() {
        val first = YearMonth.of(2026, 12)
        val months = listOf(
            ScenarioMonth(first, 500L, 300L),
            ScenarioMonth(first.plusMonths(1), -700L, -500L),
            ScenarioMonth(first.plusMonths(2), null, null),
            ScenarioMonth(first.plusMonths(3), 1_000L, 500L),
        )
        assertEquals(listOf(500L, -200L, null, null), months.accumulatedScenarioMargins().map { it.originalCents })
        assertEquals(listOf(300L, -200L, null, null), months.accumulatedScenarioMargins().map { it.simulatedCents })
    }

    @Test fun comparesOnlyScenariosWithEquivalentReferenceAndKeepsUnknownMargins() {
        val first = YearMonth.of(2026, 12)
        val next = first.plusMonths(1)
        val reference = ScenarioReference(20_000, mapOf(first to 5_000L, next to null))
        val original = FinancialScenario("1", "Original", reference,
            listOf(ScenarioChange(first, "Despesa", -1_000, lastMonth = null)))
        val other = FinancialScenario("2", "Outra hipótese", reference.copy(capturedEpochDay = 20_001),
            listOf(ScenarioChange(first, "Entrada", 2_000)))

        assertEquals(listOf(
            ScenarioComparisonMonth(first, 5_000, 4_000, 7_000),
            ScenarioComparisonMonth(next, null, null, null),
        ), original.compareWith(other))
        assertNull(original.compareWith(other.copy(reference = reference.copy(margins = mapOf(first to 5_000L)))))
        assertNull(original.compareWith(other.copy(reference = reference.copy(margins = mapOf(first to 5_100L, next to null)))))
    }
}
