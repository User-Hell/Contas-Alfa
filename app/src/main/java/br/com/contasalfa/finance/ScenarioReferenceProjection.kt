package br.com.contasalfa.finance

import br.com.contasalfa.data.TransactionType

internal fun scenarioPeriodMargin(
    budget: MonthlyBudget,
    calendar: FinancialCalendar,
    hasExplicitIncomeBase: Boolean,
): Long? {
    val days = calendar.weeks.flatten().filterNotNull()
    val events = days.flatMap { it.events } + calendar.undated
    val incomeObserved = days.any { day -> day.ledger.entries.any { it.type == TransactionType.INCOME } }
    if (!incomeObserved && !hasExplicitIncomeBase && events.none { it.type == CalendarEventType.EXPECTED_INCOME }) return null
    val scheduled = CalendarConcentration(calendar.period.start, calendar.period.endExclusive.minusDays(1), events)
    // The reference is a cash projection. Realized and open amounts belong to the
    // competence of the payment or due date. Other planning deductions stay canonical.
    return budget.freeMarginCents - budget.plannedIncomeCents + budget.plannedCommitmentsCents +
        budget.receivedIncomeCents + scheduled.income - budget.cashExpenseCents + budget.everydayCents - scheduled.due
}
