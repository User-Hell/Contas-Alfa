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

internal enum class CalendarProjectionFilter(val label: String) {
    ALL("Tudo"), INCOME("Receitas previstas"), DUE("Todos os vencimentos"),
    FIXED("Contas fixas"), INVOICE("Faturas"), INSTALLMENT("Parcelas avulsas"),
}

internal fun FinancialCalendar.projectedEvents(filter: CalendarProjectionFilter): FinancialCalendar {
    fun visible(event: FinancialCalendarEvent): Boolean {
        val amounts = event.scheduleAmount()
        return when (filter) {
            CalendarProjectionFilter.ALL -> amounts.income > 0L || amounts.due > 0L
            CalendarProjectionFilter.INCOME -> amounts.income > 0L
            CalendarProjectionFilter.DUE -> amounts.due > 0L
            CalendarProjectionFilter.FIXED -> amounts.due > 0L && event.type == CalendarEventType.FIXED_DUE
            CalendarProjectionFilter.INVOICE -> amounts.due > 0L && event.type == CalendarEventType.INVOICE_DUE
            CalendarProjectionFilter.INSTALLMENT -> amounts.due > 0L && event.type == CalendarEventType.INSTALLMENT_DUE
        }
    }
    return copy(weeks = weeks.map { week ->
        week.map { day -> day?.copy(events = day.events.filter(::visible)) }
    }, undated = undated.filter(::visible))
}

internal enum class CalendarAgendaStatus(val label: String) {
    ALL("Todos os estados"), OPEN("Em aberto"), OVERDUE("Atrasados"), REALIZED("Realizados"),
}

internal const val CALENDAR_LEGACY_CARD = "legacy-statement"

internal fun FinancialCalendar.filteredEvents(cardId: String?, status: CalendarAgendaStatus): FinancialCalendar {
    if (cardId == null && status == CalendarAgendaStatus.ALL) return this
    fun visible(event: FinancialCalendarEvent): Boolean {
        val sourceMatches = when (val source = event.source) {
            is CalendarEventSource.CardBill -> source.cardId == cardId
            is CalendarEventSource.Statement -> cardId == CALENDAR_LEGACY_CARD
            else -> false
        }
        if (cardId != null && !sourceMatches) return false
        return when (status) {
            CalendarAgendaStatus.ALL -> true
            CalendarAgendaStatus.OPEN -> event.hasScheduledAmount()
            CalendarAgendaStatus.OVERDUE -> event.hasScheduledAmount() && event.overdue
            CalendarAgendaStatus.REALIZED -> event.type == CalendarEventType.INCOME_RECEIVED || event.type == CalendarEventType.PAYMENT
        }
    }
    return copy(weeks = weeks.map { week -> week.map { day -> day?.copy(events = day.events.filter(::visible)) } },
        undated = undated.filter(::visible))
}
