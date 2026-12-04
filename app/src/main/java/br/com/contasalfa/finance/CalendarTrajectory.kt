package br.com.contasalfa.finance

import java.time.LocalDate

internal data class CalendarProjectionBase(val date: LocalDate, val cents: Long, val hasConfirmedOpening: Boolean = false)

internal fun calendarProjectionBase(period: FinancialMonth, today: LocalDate, opening: Long?, realized: Long?): CalendarProjectionBase? = when {
    today >= period.endExclusive -> null
    today < period.start -> opening?.let { CalendarProjectionBase(period.start, it, hasConfirmedOpening = true) }
    opening == null && realized == null -> null
    else -> CalendarProjectionBase(today, Math.addExact(opening ?: 0L, realized ?: 0L), opening != null)
}

internal data class CalendarTrajectory(
    val base: CalendarProjectionBase,
    val points: List<CashFlowPoint>,
    val byDay: Map<LocalDate, CalendarConcentration>,
    val pastDueCents: Long,
    val undatedCount: Int,
)

internal fun FinancialCalendar.projectedTrajectory(): CalendarTrajectory? {
    val base = projectionBase ?: return null
    if (base.date !in period) return null
    val days = weeks.flatten().filterNotNull()
    val future = days.filter { it.date >= base.date }.associate { day ->
        day.date to CalendarConcentration(day.date, day.date, day.events)
    }
    var opening = base.cents
    val points = future.values.map { day ->
        CashFlowPoint(day.start, opening, day.difference).also { opening = it.accumulatedCents }
    }
    val pastDue = days.filter { it.date < base.date }.sumOf { day ->
        day.events.sumOf { it.scheduleAmount().due }
    }
    return CalendarTrajectory(base, points, future, pastDue, undated.count { it.hasScheduledAmount() })
}
