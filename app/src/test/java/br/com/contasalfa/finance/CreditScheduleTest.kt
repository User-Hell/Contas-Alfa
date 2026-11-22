package br.com.contasalfa.finance

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class CreditScheduleTest {
    @Test fun splitsByDueMonthWithoutLosingCents() {
        val schedule = creditSchedule(40001, LocalDate.of(2026, 12, 31), 4)
        assertEquals(listOf(10001L, 10000L, 10000L, 10000L), schedule.map { it.second })
        assertEquals(listOf(31, 31, 28, 31), schedule.map { it.first.dayOfMonth })
        assertEquals(listOf(12, 1, 2, 3), schedule.map { it.first.monthValue })
    }

    @Test fun singleChargeUsesTheDueDate() {
        val due = LocalDate.of(2026, 12, 10)
        assertEquals(listOf(due to 40000L), creditSchedule(40000, due, 1))
    }
}
