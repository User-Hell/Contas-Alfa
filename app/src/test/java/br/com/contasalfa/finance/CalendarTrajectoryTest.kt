package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarTrajectoryTest {
    @Test fun confirmedOpeningStartsFutureTrajectoryAndRealizedIsAppliedOnce() {
        val period = FinancialMonth(YearMonth.of(2027, 1), 30)
        assertNull(calendarProjectionBase(period, period.start.minusDays(1), null, null))
        assertEquals(CalendarProjectionBase(period.start, 250, true),
            calendarProjectionBase(period, period.start.minusDays(1), 250, null))
        val current = period.start.plusDays(1)
        assertEquals(CalendarProjectionBase(current, -100, true), calendarProjectionBase(period, current, 250, -350))
        assertEquals(CalendarProjectionBase(current, -350), calendarProjectionBase(period, current, null, -350))
        assertNull(calendarProjectionBase(period, period.endExclusive, 250, 100))
    }

    @Test fun appliesOnlyRemainingScheduledCashOnKnownDates() {
        val month = YearMonth.of(2027, 1)
        val start = month.atDay(30)
        val source = CalendarEventSource.Statement(month)
        fun event(type: CalendarEventType, date: LocalDate?, remaining: Long, nested: Boolean = false) =
            FinancialCalendarEvent(type, type.name, date, 500, source, remaining, includedInInvoice = nested)
        fun day(date: LocalDate, vararg events: FinancialCalendarEvent) =
            FinancialCalendarDay(CalendarDay(date, emptyList(), 0, 0), events.toList())
        val calendar = FinancialCalendar(listOf(listOf(
            day(start.minusDays(1), event(CalendarEventType.FIXED_DUE, start.minusDays(1), 120)),
            day(start, event(CalendarEventType.EXPECTED_INCOME, start, 300),
                event(CalendarEventType.INVOICE_DUE, start, 100), event(CalendarEventType.INSTALLMENT_DUE, start, 100, true)),
            day(start.plusDays(1), event(CalendarEventType.FIXED_DUE, start.plusDays(1), 0),
                event(CalendarEventType.PAYMENT, start.plusDays(1), 400)),
        )), listOf(event(CalendarEventType.FIXED_DUE, null, 90)), FinancialMonth(month), CalendarProjectionBase(start, -50))
        val trajectory = checkNotNull(calendar.projectedTrajectory())
        assertEquals(listOf(CashFlowPoint(start, -50, 200), CashFlowPoint(start.plusDays(1), 150, 0)), trajectory.points)
        val events = calendar.weeks.flatten().filterNotNull().filter { it.date >= start }.flatMap { it.events }
        val totals = calendarConcentration(start, calendar.period.endExclusive, events)
        assertEquals(totals.sumOf { it.difference }, trajectory.points.sumOf { it.netCents })
        val selectors = listOf(CalendarProjectionFilter.INCOME, CalendarProjectionFilter.FIXED,
            CalendarProjectionFilter.INVOICE, CalendarProjectionFilter.INSTALLMENT)
        val amounts = selectors.map { kind ->
            val rows = calendar.projectedEvents(kind).weeks.flatten().filterNotNull()
                .filter { it.date >= start }.flatMap { it.events }
            calendarConcentration(start, calendar.period.endExclusive, rows).sumOf { it.difference }
        }
        assertEquals(trajectory.points.sumOf { it.netCents }, amounts.sum())
        assertEquals(120L, trajectory.pastDueCents)
        assertEquals(1, trajectory.undatedCount)
        assertNull(calendar.copy(projectionBase = null).projectedTrajectory())
        assertEquals(700L, realizedUnreservedCash(1_000, 100, 200))
    }
}
