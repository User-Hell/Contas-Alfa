package br.com.contasalfa.finance

internal data class MonthlyPlan(
    val incomeCents: Long,
    val expenseCents: Long,
    val savingsCents: Long,
)

internal data class CategoryOverrun(val name: String, val excessCents: Long)

internal data class MonthlyClosing(
    val original: MonthlyPlan?,
    val updated: MonthlyPlan,
    val realized: MonthlyPlan,
    val openCents: Long,
    val overdueCents: Long,
    val finalBalanceCents: Long,
    val previousFinalBalanceCents: Long?,
    val categoryOverruns: List<CategoryOverrun>,
)

internal fun MonthlyBudget.planForClosing() = MonthlyPlan(
    incomeCents = plannedIncomeCents,
    expenseCents = plannedCommitmentsCents + (plannedEverydayLimitCents ?: 0),
    savingsCents = plannedSavingsCents,
)

internal fun closeMonth(
    original: MonthlyPlan?,
    budget: MonthlyBudget,
    previous: MonthlyBudget? = null,
    categoryOverruns: List<CategoryOverrun> = emptyList(),
) = MonthlyClosing(
    original = original,
    updated = budget.planForClosing(),
    realized = MonthlyPlan(budget.receivedIncomeCents, budget.cashExpenseCents, budget.reservedCents),
    openCents = budget.committedCents,
    overdueCents = budget.overdueObligationsCents,
    finalBalanceCents = budget.realBalanceCents,
    previousFinalBalanceCents = previous?.realBalanceCents,
    categoryOverruns = categoryOverruns,
)
