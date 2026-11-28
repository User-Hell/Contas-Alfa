package br.com.contasalfa.finance

import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryLimitCarryoverTest {
    private val december = YearMonth.of(2026, 12)
    private val january = december.plusMonths(1)
    private val february = january.plusMonths(1)

    @Test fun nextMonthPreviewRespectsScheduledChangesAndOverrides() {
        val current = CategoryLimitAllocation(baseCents = 20_000, carriedCents = 5_000)
        assertEquals(35_000L, nextCategoryLimit(current, 10_000, true, null)?.effectiveCents)
        assertEquals(45_000L, nextCategoryLimit(current, 10_000, true,
            ScheduledCategoryLimit(30_000, true))?.effectiveCents)
        assertEquals(30_000L, nextCategoryLimit(current, 10_000, true,
            ScheduledCategoryLimit(30_000, false))?.effectiveCents)
        assertNull(nextCategoryLimit(current, 10_000, true, ScheduledCategoryLimit(null, false)))
        assertEquals(30_000L, nextCategoryLimit(current, 10_000, false,
            ScheduledCategoryLimit(30_000, true))?.effectiveCents)
    }

    @Test fun recomputesTheChainAcrossYearsAfterAHistoricalCorrection() {
        val periods = listOf(
            CategoryLimitPeriod(december, 20_000, 5_000, true),
            CategoryLimitPeriod(january, 20_000, 10_000, true),
            CategoryLimitPeriod(february, 20_000, 0, true),
        )
        val original = categoryLimitAllocations(periods)
        assertEquals(CategoryLimitAllocation(20_000, 15_000), original[january])
        assertEquals(45_000L, original.getValue(february).effectiveCents)
        val corrected = listOf(periods.first().copy(usedCents = 9_000)) + periods.drop(1)
        val recalculated = categoryLimitAllocations(corrected)
        assertEquals(31_000L, recalculated.getValue(january).effectiveCents)
        assertEquals(41_000L, recalculated.getValue(february).effectiveCents)
        assertEquals(recalculated, categoryLimitAllocations(corrected.reversed()))
        assertEquals(original, categoryLimitAllocations(periods))
    }

    @Test fun excessDisabledCarryoverAndGapsDoNotTransferBalances() {
        val overrun = CategoryLimitPeriod(december, 20_000, 30_000, true)
        val disabled = CategoryLimitPeriod(january, 20_000, 0, false)
        val active = CategoryLimitPeriod(february, 20_000, 0, true)
        assertEquals(0L, categoryLimitAllocations(listOf(overrun, disabled.copy(carriesUnused = true)))
            .getValue(january).carriedCents)
        assertEquals(0L, categoryLimitAllocations(listOf(overrun.copy(usedCents = 0), disabled, active))
            .getValue(february).carriedCents)
        assertEquals(0L, categoryLimitAllocations(listOf(overrun.copy(usedCents = 0), active))
            .getValue(february).carriedCents)
    }
}
