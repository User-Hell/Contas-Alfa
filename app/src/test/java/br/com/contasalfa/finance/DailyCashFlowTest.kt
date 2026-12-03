package br.com.contasalfa.finance

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyCashFlowTest {
    @Test
    fun reconcilesBothDirectionsAndKeepsIdleDaysInALeapMonth() {
        val first = LocalDate.of(2024, 2, 27)
        val movements = listOf(
            CalendarDay(first, emptyList(), 500L, 700L),
            CalendarDay(first.plusDays(1), emptyList(), 0L, 0L),
            CalendarDay(first.plusDays(2), emptyList(), 500L, 10L),
        )

        val points = dailyCashFlow(movements, first.plusDays(2))

        assertEquals(listOf(0L, -200L, -200L), points.map { it.previousCents })
        assertEquals(listOf(-200L, 0L, 490L), points.map { it.netCents })
        assertEquals(listOf(-200L, -200L, 290L), points.map { it.accumulatedCents })
        assertEquals(29, points.last().date.dayOfMonth)
    }

    @Test
    fun excludesFutureAndPreservesZeroForAnObservedDayWithoutMovements() {
        val today = LocalDate.of(2024, 12, 31)
        val movements = listOf(
            CalendarDay(today, emptyList(), 0L, 0L),
            CalendarDay(today.plusDays(1), emptyList(), 100L, 0L),
        )

        assertEquals(listOf(CashFlowPoint(today, 0L, 0L)), dailyCashFlow(movements, today))
        assertTrue(dailyCashFlow(movements, today.minusDays(1)).isEmpty())
    }
}
