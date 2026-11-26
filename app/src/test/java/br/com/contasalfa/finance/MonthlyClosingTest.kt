package br.com.contasalfa.finance

import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonthlyClosingTest {
    private val month = YearMonth.of(2026, 11)
    private val today = month.atEndOfMonth()

    @Test fun retroactiveCorrectionChangesActualsWithoutReplacingTheOriginalPlan() {
        val start = MonthlySummary(month, 60_000, 300_000, 75_000).copy(
            plannedFixedCents = 80_000,
            savingsTargetCents = 20_000,
        )
        val original = calculateMonthlyBudget(start, today).planForClosing()
        val revised = start.copy(spentCents = 70_000, plannedFixedCents = 90_000)
        val closing = closeMonth(original, calculateMonthlyBudget(revised, today))
        assertEquals(MonthlyPlan(300_000, 155_000, 20_000), closing.original)
        assertEquals(MonthlyPlan(300_000, 165_000, 20_000), closing.updated)
        assertEquals(MonthlyPlan(300_000, 70_000, 0), closing.realized)
        assertEquals(230_000L, closing.finalBalanceCents)
    }

    @Test fun zeroIncomeAndNegativeBalanceDoNotBecomeAFutureReceipt() {
        val prior = calculateMonthlyBudget(MonthlySummary(month.minusMonths(1), 5_000, 12_000, null), today)
        val current = calculateMonthlyBudget(MonthlySummary(month, 4_000, 0, null).copy(
            pendingFixedCents = 2_000, overdueObligationsCents = 1_000,
        ), today)
        val closing = closeMonth(null, current, prior)
        assertNull(closing.original)
        assertEquals(0L, closing.realized.incomeCents)
        assertEquals(-4_000L, closing.finalBalanceCents)
        assertEquals(7_000L, closing.previousFinalBalanceCents)
        assertEquals(2_000L, closing.openCents)
        assertEquals(1_000L, closing.overdueCents)
    }
}
