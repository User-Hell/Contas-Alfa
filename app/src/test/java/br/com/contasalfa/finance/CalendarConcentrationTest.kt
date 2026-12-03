package br.com.contasalfa.finance

import java.time.YearMonth
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarConcentrationTest {
    @Test fun projectionFiltersApplyToDatedAndUndatedEventsWithoutChangingTheLedger() {
        val month = YearMonth.of(2025, 12)
        val date = month.atDay(1)
        val source = CalendarEventSource.Statement(month)
        val income = FinancialCalendarEvent(CalendarEventType.EXPECTED_INCOME, "Receita", date, 2000, source, 1200)
        val due = FinancialCalendarEvent(CalendarEventType.INVOICE_DUE, "Fatura", date, 900, source, 600)
        val ledger = CalendarDay(date, emptyList(), 400, 300)
        val calendar = FinancialCalendar(listOf(listOf(FinancialCalendarDay(ledger, listOf(income, due)))),
            listOf(income.copy(date = null), due.copy(date = null)), FinancialMonth(month))
        val onlyIncome = calendar.projectedEvents(CalendarProjectionFilter.INCOME)
        val onlyDue = calendar.projectedEvents(CalendarProjectionFilter.DUE)
        assertEquals(listOf(income), onlyIncome.weeks.single().single()?.events)
        assertEquals(listOf(due), onlyDue.weeks.single().single()?.events)
        assertEquals(listOf(income.copy(date = null)), onlyIncome.undated)
        assertEquals(listOf(due.copy(date = null)), onlyDue.undated)
        assertEquals(ledger, onlyDue.weeks.single().single()?.ledger)
    }

    @Test
    fun dividesCivilMonthsIntoUpToFiveIntervals() {
        listOf(YearMonth.of(2023, 2), YearMonth.of(2024, 2), YearMonth.of(2024, 4), YearMonth.of(2024, 12))
            .forEach { month ->
                val groups = calendarConcentration(month.atDay(1), month.plusMonths(1).atDay(1), emptyList())
                assertEquals((month.lengthOfMonth() + 6) / 7, groups.size)
                assertEquals((1..month.lengthOfMonth() step 7).toList(), groups.map { it.start.dayOfMonth })
                assertEquals(month.atEndOfMonth(), groups.last().end)
                assertTrue(groups.all { it.events.isEmpty() && it.difference == 0L })
            }
    }

    @Test
    fun countsRemainingAmountsWithoutCountingPaymentsOrInstallmentsAlreadyInInvoices() {
        val month = YearMonth.of(2024, 12)
        val date = month.atDay(8)
        fun event(type: CalendarEventType, remaining: Long, included: Boolean = false) =
            FinancialCalendarEvent(type, type.name, date, 1000L, CalendarEventSource.Statement(month),
                remainingCents = remaining, overdue = true, includedInInvoice = included)

        val groups = calendarConcentration(
            month.atDay(1), month.plusMonths(1).atDay(1),
            listOf(
                event(CalendarEventType.EXPECTED_INCOME, 800L),
                event(CalendarEventType.INCOME_RECEIVED, 200L),
                event(CalendarEventType.PAYMENT, 200L),
                event(CalendarEventType.INVOICE_DUE, 600L),
                event(CalendarEventType.INSTALLMENT_DUE, 300L, included = true),
                event(CalendarEventType.FIXED_DUE, 0L),
            ),
        )
        assertTrue(groups[0].events.isEmpty())
        assertEquals(800L, groups[1].income)
        assertEquals(600L, groups[1].due)
        assertEquals(200L, groups[1].difference)
        assertEquals(2, groups[1].events.size)
    }

    @Test
    fun groupsOnlyDatedEventsInTheSelectedCompetenceAcrossTheYearBoundary() {
        val start = LocalDate.of(2024, 12, 28)
        val end = LocalDate.of(2025, 1, 28)
        fun due(date: LocalDate?) = FinancialCalendarEvent(
            CalendarEventType.FIXED_DUE, "Fixo", date, 1000L,
            CalendarEventSource.Statement(YearMonth.from(start)), remainingCents = 250L,
        )

        val groups = calendarConcentration(start, end, listOf(
            due(start.minusDays(1)), due(start), due(LocalDate.of(2025, 1, 3)),
            due(LocalDate.of(2025, 1, 4)), due(end.minusDays(1)), due(end), due(null),
        ))

        assertEquals(start, groups.first().start)
        assertEquals(LocalDate.of(2025, 1, 3), groups.first().end)
        assertEquals(end.minusDays(1), groups.last().end)
        assertEquals(listOf(500L, 250L, 0L, 0L, 250L), groups.map { it.due })
    }
}
