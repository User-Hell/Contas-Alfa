package br.com.contasalfa.finance

import br.com.contasalfa.data.TransactionType
import java.time.YearMonth

internal fun FinancialCalendarEvent.scenarioOfficialSource(month: YearMonth): ScenarioOfficialSource? {
    val amount = scheduleAmount()
    val kind = when (type) {
        CalendarEventType.EXPECTED_INCOME -> ScenarioSourceType.INCOME
        CalendarEventType.FIXED_DUE -> ScenarioSourceType.FIXED
        CalendarEventType.INSTALLMENT_DUE -> ScenarioSourceType.INSTALLMENT
        CalendarEventType.INVOICE_DUE -> ScenarioSourceType.STATEMENT
        else -> return null
    }
    val cents = if (kind.isIncome) amount.income else amount.due
    if (cents !in 1..MAX_AMOUNT_CENTS) return null
    val key = when (val origin = source) {
        is CalendarEventSource.Commitment -> "fixed:${origin.item.id}:${origin.item.competence}"
        is CalendarEventSource.Statement -> "statement:${origin.month}"
        else -> return null
    }
    return ScenarioOfficialSource(key, title, kind, month, date, cents)
}

internal fun scenarioPeriodMargin(
    budget: MonthlyBudget,
    calendar: FinancialCalendar,
): Long? {
    val days = calendar.weeks.flatten().filterNotNull()
    val events = days.flatMap { it.events } + calendar.undated
    val incomeObserved = days.any { day -> day.ledger.entries.any { it.type == TransactionType.INCOME } }
    if (!incomeObserved && events.none { it.type == CalendarEventType.EXPECTED_INCOME }) return null
    val scheduled = CalendarConcentration(calendar.period.start, calendar.period.endExclusive.minusDays(1), events)
    // The reference is a cash projection. Realized and open amounts belong to the
    // competence of the payment or due date. Other planning deductions stay canonical.
    return budget.freeMarginCents - budget.plannedIncomeCents + budget.plannedCommitmentsCents +
        budget.receivedIncomeCents + scheduled.income - budget.cashExpenseCents + budget.everydayCents - scheduled.due
}
