package br.com.contasalfa.finance

import br.com.contasalfa.mascot.MascotExpression
import br.com.contasalfa.mascot.MascotPresentation
import java.time.LocalDate
import java.time.YearMonth

internal data class MonthlyBudget(
    val incomeCents: Long,
    val plannedCommitmentsCents: Long,
    val plannedSavingsCents: Long,
    val planOverrunCents: Long,
    val statementCents: Long,
    val statementRemainderCents: Long,
    val committedCents: Long,
    val everydayCents: Long,
    val spendingCents: Long,
    val realizedSpendingCents: Long,
    val spareCents: Long,
    val limitRemainingCents: Long?,
    val canSpendCents: Long,
    val paymentCount: Int,
    val paymentsSettled: Int,
    val daysLeft: Int,
    val arc: Float,
    val neutral: Boolean,
    val alert: Boolean,
    val amountLabel: String,
    val amountCents: Long,
    val label: String,
    val mascot: MascotPresentation,
)

internal fun calculateMonthlyBudget(summary: MonthlySummary, today: LocalDate): MonthlyBudget {
    val income = summary.incomeCents + summary.pendingIncomeCents
    val unreserved = income - summary.savedCents
    val statementRemainder = creditRemainder(summary.expectedCreditCents, summary.creditCents)
    val statement = summary.creditCents + statementRemainder
    val committed = summary.fixedSpentCents + statement + summary.manualScheduleAdjustment + summary.cardBookedCents
    val plannedCommitments = summary.fixedSpentCents + summary.pendingFixedCents + statement +
        (summary.cardInvoiceCents ?: summary.cardBookedCents)
    val plannedSavings = maxOf(summary.savedCents, summary.savingsTargetCents ?: 0L)
    val everyday = (summary.spentCents - summary.fixedSpentCents - statement).coerceAtLeast(0)
    val spending = committed + everyday
    val spare = unreserved - spending
    val limitRemaining = summary.limitCents?.minus(everyday + summary.cardFirstCents + summary.manualFirstCents)
    val canSpend = minOf(spare, limitRemaining ?: spare).coerceAtLeast(0)
    val deficit = (-spare).coerceAtLeast(0)
    val neutral = income == 0L && spending == 0L && summary.savedCents == 0L
    val arc = if (unreserved > 0) (spare.toDouble() / unreserved).coerceIn(0.0, 1.0) else 0.0
    val currentMonth = YearMonth.from(today)
    val daysLeft = when {
        summary.month > currentMonth -> summary.month.lengthOfMonth()
        summary.month < currentMonth -> 0
        else -> summary.month.lengthOfMonth() - today.dayOfMonth + 1
    }
    val elapsed = when {
        summary.month < currentMonth -> 1.0
        summary.month > currentMonth -> 0.0
        else -> today.dayOfMonth.toDouble() / summary.month.lengthOfMonth()
    }
    val discretionaryCapacity = minOf(unreserved - committed, summary.limitCents ?: Long.MAX_VALUE)
    val pace = if (discretionaryCapacity > 0) everyday.toDouble() / discretionaryCapacity else 0.0
    val paceThreshold = maxOf(elapsed + .10, if (summary.limitCents == null) 0.0 else .30)
    val expression = when {
        deficit > 0 && deficit > income / 2 -> MascotExpression.DISAPPOINTED
        deficit > 0 -> MascotExpression.SERIOUS
        neutral -> MascotExpression.CONFIDENT
        canSpend == 0L -> MascotExpression.SIX_EYES
        arc <= .10 -> MascotExpression.HURT
        pace > paceThreshold -> MascotExpression.SIX_EYES
        else -> MascotExpression.CONFIDENT
    }
    val label = when {
        deficit > 0 -> "Negativo"
        neutral -> "Começando"
        expression != MascotExpression.CONFIDENT -> "Apertado"
        else -> "No ritmo"
    }
    val message = when {
        deficit > 0 -> "Faltam ${formatMoney(deficit)} pra fechar o mês."
        neutral -> "Lance uma entrada ou um gasto pra começar o mês."
        limitRemaining != null && limitRemaining <= 0 -> "O limite do dia a dia acabou. A sobra do mês é ${formatMoney(spare)}."
        canSpend == 0L -> "Você chegou ao fim do dinheiro disponível para este mês."
        expression == MascotExpression.HURT -> "Só dá pra gastar mais ${formatMoney(canSpend)}. Fica de olho no mês."
        expression == MascotExpression.SIX_EYES -> "Ainda dá pra gastar ${formatMoney(canSpend)}. Tô de olho nesse ritmo."
        else -> "Você ainda pode gastar ${formatMoney(canSpend)} neste mês."
    }
    return MonthlyBudget(
        incomeCents = income,
        plannedCommitmentsCents = plannedCommitments,
        plannedSavingsCents = plannedSavings,
        planOverrunCents = (plannedCommitments + plannedSavings + (summary.limitCents ?: 0L) - income).coerceAtLeast(0),
        statementCents = statement,
        statementRemainderCents = statementRemainder,
        committedCents = committed,
        everydayCents = everyday,
        spendingCents = spending,
        realizedSpendingCents = summary.spentCents + summary.cardRealizedCents -
            if (summary.creditPaid) 0L else statementRemainder,
        spareCents = spare,
        limitRemainingCents = limitRemaining,
        canSpendCents = canSpend,
        paymentCount = summary.fixedPaidCount + summary.pendingFixedCount + if (statement > 0) 1 else 0,
        paymentsSettled = summary.fixedPaidCount + if (statement > 0 && summary.creditPaid) 1 else 0,
        daysLeft = daysLeft,
        arc = arc.toFloat(),
        neutral = neutral,
        alert = !neutral && expression != MascotExpression.CONFIDENT,
        amountLabel = if (deficit > 0) "Faltam" else "Pode gastar",
        amountCents = if (deficit > 0) deficit else canSpend,
        label = label,
        mascot = MascotPresentation(expression, message),
    )
}

internal fun creditRemainder(expected: Long, detailed: Long): Long =
    (expected - detailed).coerceAtLeast(0)
