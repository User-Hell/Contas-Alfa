package br.com.contasalfa.finance

import br.com.contasalfa.mascot.MascotExpression
import br.com.contasalfa.mascot.MascotPresentation
import java.time.LocalDate
import java.time.YearMonth

internal data class MonthlyBudget(
    val receivedIncomeCents: Long,
    val futureIncomeCents: Long,
    val cashExpenseCents: Long,
    val realizedFixedCents: Long,
    val realizedOtherObligationsCents: Long,
    val realBalanceCents: Long,
    val plannedIncomeCents: Long,
    val plannedFixedCents: Long,
    val plannedOtherObligationsCents: Long,
    val plannedSavingsCents: Long,
    val plannedEverydayLimitCents: Long?,
    val plannedBalanceCents: Long,
    val freeMarginCents: Long,
    val planOverrunCents: Long,
    val reservedCents: Long,
    val remainingSavingsCents: Long,
    val statementCents: Long,
    val statementRemainderCents: Long,
    val statementOutstandingCents: Long,
    val statementPaidCents: Long,
    val periodOpenObligationsCents: Long,
    val committedCents: Long,
    val overdueObligationsCents: Long,
    val everydayCents: Long,
    val limitRemainingCents: Long?,
    val availability: SpendingAvailability,
    val paymentCount: Int,
    val paymentsSettled: Int,
    val arc: Float,
    val neutral: Boolean,
    val alert: Boolean,
    val amountLabel: String,
    val amountCents: Long,
    val label: String,
    val mascot: MascotPresentation,
    val netReserveMovementCents: Long = 0,
) {
    val incomeCents: Long get() = plannedIncomeCents
    val plannedCommitmentsCents: Long get() = plannedFixedCents + plannedOtherObligationsCents
    val spendingCents: Long get() = cashExpenseCents + periodOpenObligationsCents
    val realizedSpendingCents: Long get() = cashExpenseCents
    val spareCents: Long get() = plannedBalanceCents
    val canSpendCents: Long get() = availability.nowCents
    val daysLeft: Int get() = availability.daysLeft
}

internal data class SpendingAvailability(
    val nowCents: Long,
    val projectedCents: Long,
    val dailyCents: Long,
    val weeklyCents: Long,
    val projectedDailyCents: Long,
    val projectedWeeklyCents: Long,
    val deficitCents: Long,
    val projectedDeficitCents: Long,
    val daysLeft: Int,
)

internal fun calculateMonthlyBudget(summary: MonthlySummary, today: LocalDate): MonthlyBudget {
    val received = summary.incomeCents
    val plan = summary.planOverride
    val plannedIncome = plan?.incomeCents ?: (received + summary.pendingIncomeCents)
    val statementRemainder = creditRemainder(summary.expectedCreditCents, summary.creditCents)
    val statement = summary.creditCents + statementRemainder
    val oldUnpaidStatement = if (summary.creditPaid) 0L else statement
    val cardInvoices = summary.cardInvoiceCents ?: summary.cardBookedCents
    val cashExpense = summary.cashExpenseCents
        ?: ((summary.spentCents - oldUnpaidStatement).coerceAtLeast(0) + summary.cardRealizedCents)
    val realizedOther = summary.realizedOtherObligationsCents
        ?: (statement - oldUnpaidStatement + summary.cardRealizedCents)
    val paidFixed = summary.fixedSpentCents
    val everyday = summary.cashEverydayCents ?: (cashExpense - paidFixed - realizedOther).coerceAtLeast(0)

    val periodOpen = summary.pendingFixedCents + (summary.openOtherObligationsCents
        ?: (oldUnpaidStatement + remainingObligationCents(cardInvoices, summary.cardRealizedCents, false)))
    val currentMonth = financialCompetence(today, summary.financialMonthStartDay)
    // Carry prior open items into today's reserves only; every historical item remains in its own competence.
    val committed = periodOpen + if (summary.month == currentMonth) summary.priorOpenObligationsCents else 0L
    val plannedFixed = plan?.fixedCents ?: summary.plannedFixedCents ?: (paidFixed + summary.pendingFixedCents)
    val plannedOther = plan?.cardCents ?: summary.plannedOtherObligationsCents ?: (statement + cardInvoices)
    val legacySavings = summary.savingsTargetCents ?: 0L
    val plannedSavings = plan?.savingsCents ?: (legacySavings + summary.plannedReserveContributionCents)
    val remainingSavings = (legacySavings - summary.savedCents).coerceAtLeast(0) +
        (summary.plannedReserveContributionCents - summary.reserveContributionProgressCents.coerceAtLeast(0)).coerceAtLeast(0)
    val plannedLimit = plan?.limitCents ?: summary.categoryLimitBaseCents ?: summary.limitCents
    val freeMargin = plannedIncome - plannedFixed - plannedOther - plannedSavings - (plannedLimit ?: 0L)
    val planOverrun = (-freeMargin).coerceAtLeast(0)
    val realBalance = received - cashExpense
    val plannedBalance = realBalance + summary.pendingIncomeCents - periodOpen
    val limitRemaining = summary.categoryLimitRemainingCents ?: summary.limitCents?.minus(everyday)
    val daysLeft = when {
        summary.month > currentMonth -> summary.month.lengthOfMonth()
        summary.month < currentMonth -> 0
        else -> summary.month.lengthOfMonth() - today.dayOfMonth + 1
    }
    val availability = spendingAvailability(
        realizedUnreservedCash(realBalance, summary.savedCents, summary.netReserveMovementCents) - committed - remainingSavings,
        summary.pendingIncomeCents, limitRemaining, daysLeft, summary.month == currentMonth,
    )

    val neutral = received == 0L && cashExpense == 0L
    val arc = if (received > 0) (realBalance.toDouble() / received).coerceIn(0.0, 1.0) else 0.0
    val elapsed = when {
        summary.month < currentMonth -> 1.0
        summary.month > currentMonth -> 0.0
        else -> today.dayOfMonth.toDouble() / summary.month.lengthOfMonth()
    }
    val paceCapacity = minOf(received - paidFixed - realizedOther, summary.limitCents ?: Long.MAX_VALUE)
    val paceSpending = summary.categoryLimitUsedCents ?: everyday
    val pace = if (paceCapacity > 0) paceSpending.toDouble() / paceCapacity else 0.0
    val paceThreshold = maxOf(elapsed + .10, if (summary.limitCents == null) 0.0 else .30)
    val realDeficit = (-realBalance).coerceAtLeast(0)
    val expression = when {
        realDeficit > received / 2 -> MascotExpression.DISAPPOINTED
        realDeficit > 0 -> MascotExpression.SERIOUS
        neutral -> MascotExpression.CONFIDENT
        realBalance == 0L || limitRemaining != null && limitRemaining <= 0 || summary.overdrawnCategoryCount > 0 ->
            MascotExpression.SIX_EYES
        arc <= .10 -> MascotExpression.HURT
        pace > paceThreshold -> MascotExpression.SIX_EYES
        else -> MascotExpression.CONFIDENT
    }
    val label = when {
        realDeficit > 0 -> "Negativo"
        neutral -> "Começando"
        expression != MascotExpression.CONFIDENT -> "Apertado"
        else -> "No ritmo"
    }
    val message = monthlyComment(
        summary, today, realDeficit, plannedBalance, committed, planOverrun, freeMargin, remainingSavings,
        limitRemaining, availability, neutral, expression,
    )
    return MonthlyBudget(
        receivedIncomeCents = received,
        futureIncomeCents = summary.pendingIncomeCents,
        cashExpenseCents = cashExpense,
        realizedFixedCents = paidFixed,
        realizedOtherObligationsCents = realizedOther,
        realBalanceCents = realBalance,
        plannedIncomeCents = plannedIncome,
        plannedFixedCents = plannedFixed,
        plannedOtherObligationsCents = plannedOther,
        plannedSavingsCents = plannedSavings,
        plannedEverydayLimitCents = plannedLimit,
        plannedBalanceCents = plannedBalance,
        freeMarginCents = freeMargin,
        planOverrunCents = planOverrun,
        reservedCents = summary.savedCents,
        netReserveMovementCents = summary.netReserveMovementCents,
        remainingSavingsCents = remainingSavings,
        statementCents = statement,
        statementRemainderCents = statementRemainder,
        statementOutstandingCents = summary.statementOutstandingCents ?: oldUnpaidStatement,
        statementPaidCents = summary.statementPaidCents ?: (statement - oldUnpaidStatement),
        periodOpenObligationsCents = periodOpen,
        committedCents = committed,
        overdueObligationsCents = summary.overdueObligationsCents,
        everydayCents = everyday,
        limitRemainingCents = limitRemaining,
        availability = availability,
        paymentCount = summary.fixedPaidCount + summary.pendingFixedCount + if (statement > 0) 1 else 0,
        paymentsSettled = summary.fixedPaidCount + if (statement > 0 && summary.creditPaid) 1 else 0,
        arc = arc.toFloat(),
        neutral = neutral,
        alert = !neutral && expression != MascotExpression.CONFIDENT,
        amountLabel = if (realDeficit > 0) "Faltam" else "Saldo real",
        amountCents = if (realDeficit > 0) realDeficit else realBalance,
        label = label,
        mascot = MascotPresentation(expression, message),
    )
}

private fun spendingAvailability(
    cashAfterReservations: Long,
    futureIncome: Long,
    limitRemaining: Long?,
    days: Int,
    currentPeriod: Boolean,
): SpendingAvailability {
    val projectedCash = cashAfterReservations + futureIncome
    fun cap(cents: Long): Long = minOf(cents, limitRemaining ?: cents).coerceAtLeast(0)
    val now = if (currentPeriod && days > 0) cap(cashAfterReservations) else 0L
    val projected = if (days > 0) cap(projectedCash) else 0L
    fun daily(cents: Long): Long = if (days > 0) cents / days else 0L
    fun weekly(cents: Long): Long {
        if (days <= 7) return cents
        return (cents / days) * 7 + (cents % days) * 7 / days
    }
    return SpendingAvailability(
        now, projected, daily(now), weekly(now), daily(projected), weekly(projected),
        (-cashAfterReservations).coerceAtLeast(0), (-projectedCash).coerceAtLeast(0), days,
    )
}

internal fun creditRemainder(expected: Long, detailed: Long): Long =
    remainingObligationCents(expected, detailed, settled = false)

internal enum class ForecastComponent {
    RECEIVED, EXPECTED, FIXED_PAID, OTHER_OBLIGATIONS_PAID, OTHER_EXPENSES, OPEN, BALANCE,
}

internal fun MonthlyBudget.forecastComponents(): List<Pair<ForecastComponent, Long>> = listOf(
    ForecastComponent.RECEIVED to receivedIncomeCents,
    ForecastComponent.EXPECTED to futureIncomeCents,
    ForecastComponent.FIXED_PAID to -realizedFixedCents,
    ForecastComponent.OTHER_OBLIGATIONS_PAID to -realizedOtherObligationsCents,
    ForecastComponent.OTHER_EXPENSES to -(cashExpenseCents - realizedFixedCents - realizedOtherObligationsCents),
    ForecastComponent.OPEN to -periodOpenObligationsCents,
    ForecastComponent.BALANCE to plannedBalanceCents,
)

internal fun realizedUnreservedCash(realized: Long, legacySaved: Long, netReserveMovement: Long): Long =
    realized - legacySaved - netReserveMovement
