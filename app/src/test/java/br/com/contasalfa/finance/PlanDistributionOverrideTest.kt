package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class PlanDistributionOverrideTest {
    @Test
    fun overridesPlannedDistributionWithoutChangingCashOrObligations() {
        val day = LocalDate.of(2026, 12, 13)
        val summary = MonthlySummary(YearMonth.from(day), 15_000, 40_000, 10_000,
            pendingFixedCents = 5_000, pendingIncomeCents = 60_000)
        val original = calculateMonthlyBudget(summary, day)
        val planned = calculateMonthlyBudget(summary.copy(
            planOverride = PlanDistributionOverride(120_000, 30, 16, 32, 10)), day)

        assertEquals(120_000L, planned.plannedIncomeCents)
        assertEquals(36_000L, planned.plannedFixedCents)
        assertEquals(19_200L, planned.plannedOtherObligationsCents)
        assertEquals(38_400L, planned.plannedEverydayLimitCents)
        assertEquals(12_000L, planned.plannedSavingsCents)
        assertEquals(14_400L, planned.freeMarginCents)
        assertEquals(original.realBalanceCents, planned.realBalanceCents)
        assertEquals(original.committedCents, planned.committedCents)
        assertEquals(original.availability, planned.availability)
        assertEquals(original.arc, planned.arc)
    }
}
