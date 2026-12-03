package br.com.contasalfa.finance

import java.time.LocalDate

internal data class CalendarScheduleAmount(val income: Long, val due: Long)

internal data class CalendarConcentration(
    val start: LocalDate,
    val end: LocalDate,
    val events: List<FinancialCalendarEvent>,
) {
    val income = events.sumOf { it.scheduleAmount().income }
    val due = events.sumOf { it.scheduleAmount().due }
    val difference = income - due
}

internal fun FinancialCalendarEvent.scheduleAmount(): CalendarScheduleAmount {
    val remaining = remainingCents ?: return CalendarScheduleAmount(0, 0)
    if (includedInInvoice || remaining <= 0L) return CalendarScheduleAmount(0, 0)
    return when (type) {
        CalendarEventType.EXPECTED_INCOME -> CalendarScheduleAmount(remaining, 0)
        CalendarEventType.FIXED_DUE, CalendarEventType.INSTALLMENT_DUE, CalendarEventType.INVOICE_DUE ->
            CalendarScheduleAmount(0, remaining)
        CalendarEventType.INCOME_RECEIVED, CalendarEventType.PAYMENT -> CalendarScheduleAmount(0, 0)
    }
}

internal fun FinancialCalendarEvent.hasScheduledAmount(): Boolean =
    scheduleAmount().let { it.income > 0L || it.due > 0L }

internal fun calendarConcentration(
    start: LocalDate,
    endExclusive: LocalDate,
    events: List<FinancialCalendarEvent>,
): List<CalendarConcentration> {
    val byDate = events.filter { it.hasScheduledAmount() }.groupBy { it.date }
    return generateSequence(start) { it.plusDays(7) }.takeWhile { it < endExclusive }.map { begin ->
        val end = minOf(begin.plusDays(6), endExclusive.minusDays(1))
        val rows = generateSequence(begin) { it.plusDays(1) }.takeWhile { it <= end }
            .flatMap { byDate[it].orEmpty().asSequence() }.toList()
        CalendarConcentration(begin, end, rows)
    }.toList()
}

internal enum class CalendarProjectionFilter { ALL, INCOME, DUE }

internal fun FinancialCalendar.projectedEvents(filter: CalendarProjectionFilter): FinancialCalendar {
    fun visible(event: FinancialCalendarEvent): Boolean {
        val amounts = event.scheduleAmount()
        return when (filter) {
            CalendarProjectionFilter.ALL -> amounts.income > 0L || amounts.due > 0L
            CalendarProjectionFilter.INCOME -> amounts.income > 0L
            CalendarProjectionFilter.DUE -> amounts.due > 0L
        }
    }
    return copy(weeks = weeks.map { week ->
        week.map { day -> day?.copy(events = day.events.filter(::visible)) }
    }, undated = undated.filter(::visible))
}
