package br.com.contasalfa.finance

import br.com.contasalfa.mascot.MascotExpression
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeStatusTest {
    private val month = YearMonth.of(2026, 11)
    private val today = month.atDay(25)
    private val base = MonthlySummary(month, 60_000, 300_000, null)
    private val exampleA = base.copy(pendingFixedCents = 80_000, plannedFixedCents = 80_000, pendingFixedCount = 1)

    @Test fun reserveProgressDoesNotChargeTheSameContributionTwice() {
        val summary = MonthlySummary(month, 20_000, 80_000, null, cashExpenseCents = 20_000,
            savingsTargetCents = 5_000, plannedReserveContributionCents = 9_000)
        val before = calculateMonthlyBudget(summary, today)
        val after = calculateMonthlyBudget(summary.copy(
            netReserveMovementCents = 4_000, reserveContributionProgressCents = 4_000,
        ), today)
        assertEquals(14_000L, before.plannedSavingsCents)
        assertEquals(46_000L, before.availability.nowCents)
        assertEquals(before.availability.nowCents, after.availability.nowCents)
        assertEquals(before.realBalanceCents, after.realBalanceCents)
    }

    @Test fun internalReserveMovementChangesAvailabilityWithoutChangingTheCashLedger() {
        val summary = MonthlySummary(month, 20_000, 80_000, null,
            cashExpenseCents = 20_000, netReserveMovementCents = 15_000)
        val funded = calculateMonthlyBudget(summary, today)
        val released = calculateMonthlyBudget(summary.copy(netReserveMovementCents = -5_000), today)
        assertEquals(60_000L, funded.realBalanceCents)
        assertEquals(funded.realBalanceCents, released.realBalanceCents)
        assertEquals(funded.cashExpenseCents, released.cashExpenseCents)
        assertEquals(funded.plannedBalanceCents, released.plannedBalanceCents)
        assertEquals(45_000L, funded.availability.nowCents)
        assertEquals(65_000L, released.availability.nowCents)
    }

    @Test fun categoryOverrunRaisesTheHomeAlertWhileCashCapsTheOtherCategorysHeadroom() {
        val summary = MonthlySummary(month, 14_000, 22_000, 25_000,
            categoryLimitBaseCents = 20_000,
            categoryLimitUsedCents = 14_000,
            categoryLimitRemainingCents = 13_000,
        )
        val budget = calculateMonthlyBudget(summary.copy(overdrawnCategoryCount = 1), today)
        assertFalse(calculateMonthlyBudget(summary, today).alert)
        assertTrue(budget.alert)
        assertEquals(13_000L, checkNotNull(budget.limitRemainingCents))
        assertEquals(8_000L, budget.realBalanceCents)
        assertEquals(8_000L, budget.availability.nowCents)
        assertEquals(0L, budget.planOverrunCents)
    }

    @Test fun carryoverReconcilesCategoryHeadroomWithoutChangingCashOrPlannedMargin() {
        val summary = MonthlySummary(month, 10_000, 30_000, 35_000,
            categoryLimitBaseCents = 20_000,
            categoryLimitUsedCents = 10_000,
            categoryLimitRemainingCents = 25_000,
        )
        val withCarry = calculateMonthlyBudget(summary, today)
        val withoutCarry = calculateMonthlyBudget(summary.copy(limitCents = 20_000,
            categoryLimitRemainingCents = 10_000), today)

        assertEquals(summary.limitCents, summary.categoryLimitUsedCents!! + withCarry.limitRemainingCents!!)
        assertEquals(20_000L, withCarry.plannedEverydayLimitCents!!)
        assertEquals(withoutCarry.freeMarginCents, withCarry.freeMarginCents)
        assertEquals(withoutCarry.realBalanceCents, withCarry.realBalanceCents)
        assertEquals(20_000L, withCarry.availability.nowCents)
        assertEquals(10_000L, withoutCarry.availability.nowCents)
    }

    @Test fun exampleAKeepsForecastOnPaymentAndReversal() {
        val initial = calculateMonthlyBudget(exampleA, today)
        val paid = calculateMonthlyBudget(payFixed(exampleA, 80_000), today)
        val reversed = calculateMonthlyBudget(exampleA, today)
        assertBalances(initial, 240_000, 80_000, 160_000, .8f)
        assertBalances(paid, 160_000, 0, 160_000, .5333333f)
        assertBalances(reversed, 240_000, 80_000, 160_000, .8f)
        assertEquals(MascotExpression.CONFIDENT, initial.mascot.expression)
        assertNotEquals(calculateMonthlyBudget(base, today).mascot.message, initial.mascot.message)
        assertEquals(initial.mascot.expression, calculateMonthlyBudget(base, today).mascot.expression)
    }

    @Test fun exampleBLeavesTheOtherFixedObligationOpen() {
        val twoFixed = exampleA.copy(pendingFixedCents = 120_000, plannedFixedCents = 120_000)
        assertBalances(calculateMonthlyBudget(twoFixed, today), 240_000, 120_000, 120_000, .8f)
        assertBalances(
            calculateMonthlyBudget(payFixed(twoFixed, 80_000, stillOpen = 40_000), today),
            160_000, 40_000, 120_000, .5333333f,
        )
    }

    @Test fun exampleCReceivingAndPayingInEitherOrderKeepsTheForecast() {
        val pending = exampleA.copy(pendingIncomeCents = 50_000)
        val received = pending.copy(incomeCents = 350_000, pendingIncomeCents = 0)
        val paidFirst = payFixed(pending, 80_000)
        val both = payFixed(received, 80_000)
        val receivedAfterPaying = paidFirst.copy(incomeCents = 350_000, pendingIncomeCents = 0)
        assertBalances(calculateMonthlyBudget(pending, today), 240_000, 80_000, 210_000, .8f)
        assertBalances(calculateMonthlyBudget(received, today), 290_000, 80_000, 210_000, .8285714f)
        assertBalances(calculateMonthlyBudget(paidFirst, today), 160_000, 0, 210_000, .5333333f)
        assertBalances(calculateMonthlyBudget(both, today), 210_000, 0, 210_000, .6f)
        assertEquals(calculateMonthlyBudget(both, today), calculateMonthlyBudget(receivedAfterPaying, today))
        val reversedIncome = both.copy(incomeCents = 300_000, pendingIncomeCents = 50_000)
        val reversedPayment = both.copy(spentCents = base.spentCents, fixedSpentCents = 0, pendingFixedCents = 80_000)
        assertBalances(calculateMonthlyBudget(reversedIncome, today), 160_000, 0, 210_000, .5333333f)
        assertBalances(calculateMonthlyBudget(reversedPayment, today), 290_000, 80_000, 210_000, .8285714f)
        assertEquals(350_000L, calculateMonthlyBudget(pending, today).plannedIncomeCents)
        assertEquals(350_000L, calculateMonthlyBudget(received, today).plannedIncomeCents)
    }

    @Test fun partialDiscountAndSurchargePreserveTheOriginalPlan() {
        val partial = calculateMonthlyBudget(payFixed(exampleA, 30_000, stillOpen = 50_000), today)
        val discounted = calculateMonthlyBudget(payFixed(exampleA, 70_000), today)
        val surcharged = calculateMonthlyBudget(payFixed(exampleA, 85_000), today)
        assertBalances(partial, 210_000, 50_000, 160_000, .7f)
        assertBalances(discounted, 170_000, 0, 170_000, .5666667f)
        assertBalances(surcharged, 155_000, 0, 155_000, .5166667f)
        listOf(partial, discounted, surcharged).forEach { assertEquals(80_000L, it.plannedFixedCents) }
        assertEquals(50_000L, remainingObligationCents(80_000, 30_000, settled = false))
        assertEquals(0L, remainingObligationCents(80_000, 70_000, settled = true))
        assertEquals(0L, remainingObligationCents(80_000, 85_000, settled = true))
    }

    @Test fun payingALateObligationMovesOnlyCashToTheCurrentPeriod() {
        val past = month.minusMonths(1)
        val original = MonthlySummary(past, 0, 100_000, null, pendingFixedCents = 80_000, plannedFixedCents = 80_000)
        val before = calculateMonthlyBudget(base.copy(priorOpenObligationsCents = 80_000, overdueObligationsCents = 80_000), today)
        val after = calculateMonthlyBudget(base.copy(spentCents = 140_000, fixedSpentCents = 80_000, plannedFixedCents = 0), today)
        val pastUnpaid = calculateMonthlyBudget(original, today)
        val pastPaidLater = calculateMonthlyBudget(original.copy(pendingFixedCents = 0), today)
        assertBalances(before, 240_000, 80_000, 240_000, .8f)
        assertBalances(after, 160_000, 0, 160_000, .5333333f)
        assertEquals(160_000L, before.availability.nowCents)
        assertEquals(before.availability.nowCents, after.availability.nowCents)
        assertEquals(20_000L, pastUnpaid.plannedBalanceCents)
        assertEquals(100_000L, pastPaidLater.realBalanceCents)
        assertEquals(80_000L, pastPaidLater.plannedFixedCents)
        assertEquals(ObligationStatus.PENDING, obligationStatus(false, today, today))
        assertEquals(ObligationStatus.OVERDUE, obligationStatus(false, today.minusDays(1), today))
        assertEquals(ObligationStatus.PAID, obligationStatus(true, today.minusDays(1), today))
    }

    @Test fun emptyMonthIsNeutralAndUnreceivedIncomeIsOnlyProjected() {
        val empty = calculateMonthlyBudget(MonthlySummary(month, 0, 0, null), today)
        assertTrue(empty.neutral)
        assertFalse(empty.alert)
        assertEquals("Começando", empty.label)
        assertEquals(MascotExpression.CONFIDENT, empty.mascot.expression)
        assertTrue(empty.mascot.message.contains("Lance"))
        val future = calculateMonthlyBudget(MonthlySummary(month, 0, 0, null, pendingIncomeCents = 50_000), today)
        assertEquals(0L, future.availability.nowCents)
        assertEquals(50_000L, future.availability.projectedCents)
        assertEquals(0f, future.arc, 0f)
        assertEquals(empty.mascot.expression, future.mascot.expression)
    }

    @Test fun deficitUsesRealCashAndFutureIncomeOnlyCoversTheForecast() {
        val summary = MonthlySummary(month, 30_000, 20_000, 100_000, pendingIncomeCents = 40_000)
        val result = calculateMonthlyBudget(summary, today)
        assertEquals(-10_000L, result.realBalanceCents)
        assertEquals(10_000L, result.amountCents)
        assertEquals("Faltam", result.amountLabel)
        assertEquals("Negativo", result.label)
        assertEquals(MascotExpression.SERIOUS, result.mascot.expression)
        assertEquals(0L, result.availability.nowCents)
        assertEquals(10_000L, result.availability.deficitCents)
        assertEquals(30_000L, result.availability.projectedCents)
        assertEquals(0L, result.availability.projectedDeficitCents)
        assertEquals(MascotExpression.DISAPPOINTED,
            calculateMonthlyBudget(summary.copy(spentCents = 30_001), today).mascot.expression)
    }

    @Test fun earlyRealizedSpendingAndCategoryOverrunsAffectMood() {
        val summary = MonthlySummary(month, 200_000, 500_000, null)
        val early = calculateMonthlyBudget(summary, month.atDay(2))
        assertEquals(MascotExpression.SIX_EYES, early.mascot.expression)
        assertEquals(MascotExpression.HURT,
            calculateMonthlyBudget(summary.copy(spentCents = 480_000), today).mascot.expression)
        val categories = base.copy(limitCents = 400_000, categoryLimitRemainingCents = 10_000, overdrawnCategoryCount = 1)
        val result = calculateMonthlyBudget(categories, today)
        assertEquals(MascotExpression.SIX_EYES, result.mascot.expression)
        assertEquals(10_000L, result.availability.nowCents)
        assertEquals(240_000L, result.realBalanceCents)
    }

    @Test fun savingsAreReservedOnceAndNeverLowerTheRealBalanceOrArc() {
        val open = base.copy(savingsTargetCents = 80_000, savedCents = 40_000, pendingFixedCents = 80_000)
        val result = calculateMonthlyBudget(open, today)
        val completed = calculateMonthlyBudget(open.copy(savedCents = 80_000), today)
        assertEquals(240_000L, result.realBalanceCents)
        assertEquals(80_000L, result.plannedSavingsCents)
        assertEquals(40_000L, result.remainingSavingsCents)
        assertEquals(0L, completed.remainingSavingsCents)
        assertEquals(80_000L, result.availability.nowCents)
        assertEquals(result.availability.nowCents, completed.availability.nowCents)
        assertEquals(result.arc, completed.arc)
        assertEquals(140_000L, calculateMonthlyBudget(base.copy(savedCents = 100_000), today).availability.nowCents)
    }

    @Test fun planOverrunIsSeparateFromExhaustedLimitsAndCashDeficit() {
        val plan = MonthlySummary(month, 10_000, 100_000, 90_000, pendingFixedCents = 70_000, savingsTargetCents = 50_000)
        val budget = calculateMonthlyBudget(plan, today)
        assertEquals(-110_000L, budget.freeMarginCents)
        assertEquals(110_000L, budget.planOverrunCents)
        assertEquals(0L, budget.availability.nowCents)
        assertEquals(30_000L, budget.availability.deficitCents)
        assertEquals(MascotExpression.CONFIDENT, budget.mascot.expression)
        val outOfLimit = calculateMonthlyBudget(base.copy(limitCents = 20_000), today)
        assertEquals(-40_000L, outOfLimit.limitRemainingCents)
        assertEquals(0L, outOfLimit.availability.nowCents)
        assertEquals(0L, outOfLimit.availability.deficitCents)
    }

    @Test fun dailyAndWeeklyPaceRoundDownAndRespectMonthEndAndYearRollover() {
        val available = MonthlySummary(month, 0, 25_003, null)
        val withEightDays = calculateMonthlyBudget(available, month.atDay(23)).availability
        assertEquals(8, withEightDays.daysLeft)
        assertEquals(3_125L, withEightDays.dailyCents)
        assertEquals(21_877L, withEightDays.weeklyCents)
        val lastDayOfYear = month.plusMonths(1).atEndOfMonth()
        val december = available.copy(month = YearMonth.from(lastDayOfYear))
        val last = calculateMonthlyBudget(december, lastDayOfYear).availability
        assertEquals(1, last.daysLeft)
        assertEquals(25_003L, last.dailyCents)
        assertEquals(last.dailyCents, last.weeklyCents)
        val january = lastDayOfYear.plusDays(1)
        assertEquals(0L, calculateMonthlyBudget(december, january).availability.nowCents)
        val next = MonthlySummary(YearMonth.from(january), 0, 0, null, pendingIncomeCents = 31_000)
        assertEquals(1_000L, calculateMonthlyBudget(next, january).availability.projectedDailyCents)
        assertEquals(7_000L, calculateMonthlyBudget(next, january).availability.projectedWeeklyCents)
    }

    @Test fun installmentsIncludedInTheInvoiceDoNotBecomeSeparateCashExpenses() {
        val pending = base.copy(
            creditCents = 60_000,
            expectedCreditCents = 70_000,
            spentCents = 130_000,
            cashExpenseCents = 60_000,
            cashEverydayCents = 60_000,
            plannedOtherObligationsCents = 70_000,
            openOtherObligationsCents = 70_000,
            statementOutstandingCents = 70_000,
            statementPaidCents = 0,
        )
        val paid = pending.copy(cashExpenseCents = 130_000, openOtherObligationsCents = 0,
            realizedOtherObligationsCents = 70_000, statementPaidCents = 70_000, statementOutstandingCents = 0)
        val before = calculateMonthlyBudget(pending, today)
        val after = calculateMonthlyBudget(paid, today)
        assertBalances(before, 240_000, 70_000, 170_000, .8f)
        assertBalances(after, 170_000, 0, 170_000, .5666667f)
        assertEquals(70_000L, before.statementOutstandingCents)
        assertEquals(70_000L, after.statementPaidCents)
        assertEquals(60_000L, after.everydayCents)
        assertEquals(10_000L, before.statementRemainderCents)
    }

    @Test fun commentaryCanAddressAnOverdueBillWithoutChangingMood() {
        val open = exampleA.copy(overdueObligationsCents = 80_000)
        val first = calculateMonthlyBudget(open, today).mascot
        val repeat = calculateMonthlyBudget(open, today).mascot
        val next = calculateMonthlyBudget(open, today.plusDays(1)).mascot
        assertEquals(MascotExpression.CONFIDENT, first.expression)
        assertEquals(first.expression, next.expression)
        assertEquals(first, repeat)
        assertTrue(first.message.contains("atrasadas"))
        assertNotEquals(first.message, next.message)
    }

    private fun assertBalances(budget: MonthlyBudget, real: Long, committed: Long, planned: Long, arc: Float) {
        assertEquals(real, budget.realBalanceCents)
        assertEquals(committed, budget.committedCents)
        assertEquals(planned, budget.plannedBalanceCents)
        assertEquals(arc, budget.arc, .00001f)
    }

    private fun payFixed(summary: MonthlySummary, amount: Long, stillOpen: Long = 0) = summary.copy(
        spentCents = summary.spentCents + amount,
        fixedSpentCents = amount,
        pendingFixedCents = stillOpen,
        fixedPaidCount = if (stillOpen == 0L) 1 else 0,
        pendingFixedCount = if (stillOpen > 0) 1 else 0,
    )
}
