package br.com.contasalfa.finance

import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScenarioSimulationTest {
    @Test fun pressureAndContributionsReconcileAcrossSelectedMonths() {
        val first = YearMonth.of(2026, 12)
        val next = first.plusMonths(1)
        val unknown = next.plusMonths(1)
        val scenario = FinancialScenario("s", "Teste", ScenarioReference(0, mapOf(first to 500L, next to 100L, unknown to null)),
            listOf(ScenarioChange(first, "Despesa mensal", -200L, lastMonth = null),
                ScenarioChange(next, "Entrada pontual", 50L),
                ScenarioChange(first, "Desativada", 999L, enabled = false)))
        val months = scenario.months()
        val pressure = months.scenarioPressure()
        assertEquals(1, pressure.deficitMonths)
        assertEquals(1, pressure.missingMonths)
        assertEquals(next, pressure.lowest?.month)
        assertEquals(-50L, pressure.lowest?.simulatedCents)
        val interval = listOf(first, next)
        assertEquals(listOf(-400L, 50L), scenario.contributions(interval).map { it.cents })
        assertEquals(scenario.contributions(interval).sumOf { it.cents }, months.accumulatedScenarioMargins()[1].impactCents())
        assertEquals(null, months.last().impactCents())
    }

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
