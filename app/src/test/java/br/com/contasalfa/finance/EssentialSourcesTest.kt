package br.com.contasalfa.finance

import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class EssentialSourcesTest {
    @Test fun fixedIdentityCannotBeCountedTwiceButManualItemsMayShareAName() {
        val fixed = EssentialCost("Energia", 1000, "fixo-1")
        assertEquals(2000L, essentialMonthlyTotal(listOf(fixed, fixed.copy(fixedId = null))))
        assertTrue(runCatching { essentialMonthlyTotal(listOf(fixed, fixed.copy(name = "Outro nome"))) }.isFailure)
    }

    @Test fun doesNotCountTheSameCategoryAcrossDifferentAverageWindows() {
        val threeMonths = EssentialCost("Mercado", 1_000, "category-average:3:mercado")
        val twelveMonths = EssentialCost("Mercado", 900, "category-average:12:mercado")
        val fixed = EssentialCost("Mercado", 1_500, "existing-fixed")
        assertEquals(2_500L, essentialMonthlyTotal(listOf(threeMonths, fixed)))
        assertTrue(runCatching { essentialMonthlyTotal(listOf(threeMonths, twelveMonths)) }.isFailure)
    }

    @Test fun comparesForecastAgainstDesiredMonthAcrossYears() {
        val now = YearMonth.of(2026, 12)
        assertEquals(1L, compareGoalDeadline(now, "2027-02", 3))
        assertEquals(-1L, compareGoalDeadline(now, "2027-02", 1))
        assertNull(compareGoalDeadline(now, "2027-02", null))
    }
}
