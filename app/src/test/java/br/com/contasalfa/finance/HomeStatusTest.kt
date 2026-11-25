package br.com.contasalfa.finance

import br.com.contasalfa.mascot.MascotExpression
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class HomeStatusTest {
    private val month = YearMonth.of(2026, 11)
    private val today = month.atDay(25)
    private val withPendingFixed = MonthlySummary(
        month, 0, 5_000, 70_000, pendingFixedCents = 30_000, pendingFixedCount = 1,
    )
    private val withPaidFixed = withPendingFixed.copy(
        spentCents = 30_000, fixedSpentCents = 30_000, pendingFixedCents = 0,
        fixedPaidCount = 1, pendingFixedCount = 0,
    )

    @Test fun pendingFixedCreatesDeficitOf250AndAlertsTheWholeHome() {
        val result = calculateMonthlyBudget(withPendingFixed, today)
        assertEquals(30_000L, result.committedCents)
        assertEquals(0L, result.everydayCents)
        assertEquals(-25_000L, result.spareCents)
        assertEquals(0L, result.canSpendCents)
        assertEquals("Faltam", result.amountLabel)
        assertEquals(25_000L, result.amountCents)
        assertEquals("Negativo", result.label)
        assertEquals(MascotExpression.DISAPPOINTED, result.mascot.expression)
        assertTrue(result.mascot.message.contains(formatMoney(25_000)))
        assertTrue(result.alert)
        assertEquals(0f, result.arc, 0f)
    }

    @Test fun payingTheFixedKeepsTheSameDeficitAndMovesItToRealizedSpending() {
        val pending = calculateMonthlyBudget(withPendingFixed, today)
        val paid = calculateMonthlyBudget(withPaidFixed, today)
        assertEquals(0L, pending.realizedSpendingCents)
        assertEquals(30_000L, paid.realizedSpendingCents)
        assertEquals(1, paid.paymentsSettled)
        assertEquals(pending, paid.copy(realizedSpendingCents = 0, paymentsSettled = 0))
    }

    @Test fun lowerLimitAllows500OutOf4500WithOnPaceStatus() {
        val summary = MonthlySummary(month, 20_000, 500_000, 70_000, pendingFixedCents = 30_000)
        for (day in listOf(month.atDay(1), today)) {
            val result = calculateMonthlyBudget(summary, day)
            assertEquals(450_000L, result.spareCents)
            assertEquals(50_000L, result.limitRemainingCents)
            assertEquals(50_000L, result.canSpendCents)
            assertEquals("No ritmo", result.label)
            assertEquals(.9f, result.arc, .001f)
        }
    }

    @Test fun emptyMonthIsNeutralAndInvitesTheFirstEntry() {
        val result = calculateMonthlyBudget(MonthlySummary(month, 0, 0, null), today)
        assertTrue(result.neutral)
        assertFalse(result.alert)
        assertEquals("Começando", result.label)
        assertEquals(MascotExpression.CONFIDENT, result.mascot.expression)
        assertTrue(result.mascot.message.contains("Lance"))
        assertEquals(0L, result.canSpendCents)
    }

    @Test fun oneHundredOfEverydaySpendingLeavesThreeHundredOfTheLimit() {
        val result = calculateMonthlyBudget(MonthlySummary(month, 10_000, 100_000, 40_000,
            pendingFixedCents = 30_000), today)
        assertEquals(60_000L, result.spareCents)
        assertEquals(30_000L, result.canSpendCents)
        assertEquals(.6f, result.arc, .001f)
    }

    @Test fun halfOfIncomeIsSeriousAndAnythingAboveIsDisappointed() {
        val summary = MonthlySummary(month, 30_000, 20_000, 100_000)
        val result = calculateMonthlyBudget(summary, today)
        assertEquals(-10_000L, result.spareCents)
        assertEquals(MascotExpression.SERIOUS, result.mascot.expression)
        assertEquals(MascotExpression.DISAPPOINTED,
            calculateMonthlyBudget(summary.copy(spentCents = 30_001), today).mascot.expression)
    }

    @Test fun earlySpendingUsesPaceWhenThereIsNoLimit() {
        val summary = MonthlySummary(month, 200_000, 500_000, null)
        val early = calculateMonthlyBudget(summary, month.atDay(2))
        assertEquals(MascotExpression.SIX_EYES, early.mascot.expression)
        assertEquals(300_000L, early.canSpendCents)
        assertEquals(MascotExpression.HURT,
            calculateMonthlyBudget(summary.copy(spentCents = 480_000), today).mascot.expression)
    }

    @Test fun spendingPastTheLimitLeavesTheMonthlySpareIntact() {
        val summary = MonthlySummary(month, 200_000, 300_000, 20_000)
        val result = calculateMonthlyBudget(summary, today)
        assertEquals(100_000L, result.spareCents)
        assertEquals(0L, result.canSpendCents)
        assertEquals(-180_000L, result.limitRemainingCents)
    }

    @Test fun moneyAlreadySavedIsExcludedFromAvailableIncomeAndNotTreatedAsSpending() {
        val summary = MonthlySummary(month, 200_000, 300_000, 250_000,
            savingsTargetCents = 80_000, savedCents = 40_000)
        val result = calculateMonthlyBudget(summary, today)
        assertEquals(60_000L, result.spareCents)
        assertEquals(50_000L, result.canSpendCents)
        assertEquals(200_000L, result.everydayCents)
    }

    @Test fun statementForecastAndInstallmentsAreCountedOnceAndInTheirDueMonth() {
        val next = month.plusMonths(1)
        val installment = creditSchedule(60_000, next.atDay(1), 1).single()
        assertEquals(next, YearMonth.from(installment.first))
        val result = calculateMonthlyBudget(MonthlySummary(next, installment.second, 100_000, null,
            creditCents = installment.second, expectedCreditCents = 50_000), next.atDay(1))
        assertEquals(60_000L, result.committedCents)
        assertEquals(0L, result.everydayCents)
        assertEquals(40_000L, result.spareCents)
        assertEquals(10_000L, creditRemainder(50_000, 40_000))
    }
}
