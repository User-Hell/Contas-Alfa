package br.com.contasalfa.finance

import br.com.contasalfa.mascot.MascotExpression
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class HomeStatusTest {
    private val month = YearMonth.of(2026, 11)
    private val today = month.atDay(22)

    @Test fun emptyInvitesFirstEntry() {
        val result = MonthlySummary(month, 0, 0, null).homeStatus(today)
        assertEquals(MascotExpression.CONFIDENT, result.mascot.expression)
        assertTrue(result.mascot.message.contains("Lance"))
    }

    @Test fun deficitWithoutGoalShowsSeriousFullAlertAndAmount() {
        val result = MonthlySummary(month, 30000, 18000, null).homeStatus(today)
        assertEquals(-12000L, result.balance)
        assertEquals(MascotExpression.SERIOUS, result.mascot.expression)
        assertEquals(1f, result.arc, 0f)
        assertTrue(result.alert)
        assertEquals("Negativo", result.label)
        assertTrue(result.mascot.message.contains("120,00"))
    }

    @Test fun generousGoalCannotHideDeficit() {
        val result = MonthlySummary(month, 30000, 18000, 100000).homeStatus(today)
        assertEquals(MascotExpression.SERIOUS, result.mascot.expression)
    }

    @Test fun healthyAndEarlySpendingUsePace() {
        val summary = MonthlySummary(month, 50000, 500000, null)
        assertEquals(MascotExpression.CONFIDENT, summary.homeStatus(today).mascot.expression)
        assertEquals(.9f, summary.homeStatus(today).arc, .001f)
        assertEquals(MascotExpression.SIX_EYES,
            summary.copy(spentCents = 200000).homeStatus(month.atDay(2)).mascot.expression)
        assertEquals(MascotExpression.HURT,
            summary.copy(spentCents = 480000).homeStatus(today).mascot.expression)
    }

    @Test fun positiveBalanceRemainsPositiveWhenSpendingExceedsGoal() {
        val summary = MonthlySummary(month, 200000, 300000, 20000)
        assertEquals(100000L, summary.homeStatus(today).balance)
        assertEquals(summary.copy(limitCents = null).homeStatus(today), summary.homeStatus(today))
        assertEquals(-180000L, summary.goalDifferenceCents)
        assertEquals(-180000L, summary.copy(incomeCents = 400000).goalDifferenceCents)
        assertEquals(-8000L, summary.copy(spentCents = 28000).goalDifferenceCents)
    }

    @Test fun savingMoneyDoesNotCountAsSpending() {
        val summary = MonthlySummary(month, 200000, 300000, 250000,
            savingsTargetCents = 80000, savedCents = 40000)
        assertEquals(100000L, summary.homeStatus(today).balance)
        assertEquals(60000L, summary.availableCents)
        assertEquals(50000L, summary.goalDifferenceCents)
    }

    @Test fun monthRolloverAndOverrunDoNotDoubleCharge() {
        val next = month.plusMonths(1)
        val schedule = creditSchedule(60000, next.atDay(1), 1)
        assertEquals(next, YearMonth.from(schedule.single().first))
        val actual = schedule.single().second
        val total = actual + creditRemainder(50000, actual)
        assertEquals(60000L, total)
        assertEquals(40000L, MonthlySummary(next, total, 100000, null)
            .homeStatus(LocalDate.of(2026, 12, 1)).balance)
        assertEquals(10000L, creditRemainder(50000, 40000))
    }
}
