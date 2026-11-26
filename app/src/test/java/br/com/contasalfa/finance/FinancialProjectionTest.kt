package br.com.contasalfa.finance

import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialProjectionTest {
    private val month = YearMonth.of(2026, 12)
    private val today = month.atDay(14)
    private val base = MonthlySummary(month, 0, 40_000, null)

    @Test fun usesTheFinancialDomainAndMonthSpecificProvenanceAcrossYears() {
        val january = month.plusMonths(1)
        val february = month.plusMonths(2)
        val march = month.plusMonths(3)
        val summaries = listOf(
            base,
            base.copy(
                month = january, incomeCents = 0, pendingIncomeCents = 100_000,
                plannedFixedCents = 20_000, plannedOtherObligationsCents = 15_000,
                savingsTargetCents = 10_000, limitCents = 30_000,
            ),
            base.copy(month = february, incomeCents = 0, plannedFixedCents = 20_000),
            base.copy(month = march, incomeCents = 0),
        )
        val result = ShoppingProjection(
            summaries, today, mapOf(
                january to ProjectionEvidence(true, true, true, 10_000, listOf("Notebook")),
                february to ProjectionEvidence(true, false, true),
            ),
        )
        val periods = result.months(3)
        assertEquals(listOf(january, february, march), periods.map { it.month })
        assertEquals(6, result.months(6).size)
        assertEquals(12, result.months(12).size)
        assertEquals(100_000L, periods[0].incomeCents)
        assertEquals(10_000L, periods[0].installmentCents)
        assertEquals(5_000L, periods[0].otherObligationsCents)
        assertEquals(25_000L, periods[0].freeMarginCents)
        assertEquals(listOf("Notebook"), periods[0].evidence.installmentsEnding)
        assertTrue(periods[0].evidence.explicit)
        assertTrue(periods[0].evidence.recurring)
        assertEquals(0L, periods[1].incomeCents)
        assertEquals(20_000L, periods[1].deficitCents)
        assertNull(periods[2].budget)
        assertNull(periods[2].freeMarginCents)
    }

    @Test fun recurringBillsRemainVisibleWithoutBorrowingIncomeFromAnotherMonth() {
        val january = month.plusMonths(1)
        val february = month.plusMonths(2)
        val projection = ShoppingProjection(
            listOf(base, base.copy(month = january, incomeCents = 0, plannedFixedCents = 20_000),
                base.copy(month = february, incomeCents = 90_000)),
            today,
            mapOf(
                january to ProjectionEvidence(false, true, false),
                february to ProjectionEvidence(true, false, true),
            ),
        )

        val (partialPlan, fullPlan) = projection.months(3)
        assertEquals(20_000L, partialPlan.budget?.plannedFixedCents)
        assertNull(partialPlan.incomeCents)
        assertNull(partialPlan.freeMarginCents)
        assertEquals(90_000L, fullPlan.freeMarginCents)
        assertTrue(projection.future.isEmpty())
        assertEquals("Planejamento futuro insuficiente", projection.label(45_000))
        val installments = projection.installments(60_000, 3)
        assertTrue(installments[0].hasPlanning)
        assertFalse(installments[1].hasPlanning)
        assertTrue(installments[2].hasPlanning)
        assertEquals(70_000L, installments[2].remainingCents)
    }

    @Test fun scenarioUsesKnownMarginsOnlyAndDoesNotChangeTheStoredProjection() {
        val january = month.plusMonths(1)
        val february = month.plusMonths(2)
        val projection = ShoppingProjection(
            listOf(base, base.copy(month = january, incomeCents = 30_000, limitCents = 20_000),
                base.copy(month = february, incomeCents = 0)), today,
            mapOf(january to ProjectionEvidence(true, false, true)),
        )
        val quote = quotePurchase(30_000, january, PurchaseTerms.NoInterest(2))
        val before = projection.months(3)
        val impact = projection.impact(quote)
        assertEquals(10_000L, impact[0].freeMarginBeforeCents)
        assertEquals(-5_000L, impact[0].freeMarginAfterCents)
        assertNull(impact[1].freeMarginBeforeCents)
        assertNull(impact[1].freeMarginAfterCents)
        assertEquals(before, projection.months(3))
    }
}
