package br.com.contasalfa.finance

import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LedgerCalendarTest {
    @Test
    fun alignsLeapMonthAndTotalsOnlyTheSelectedDates() {
        val month = YearMonth.of(2024, 2)
        val first = month.atDay(1)
        val records = listOf(
            entry(first, 15000, TransactionType.INCOME),
            entry(first, 2500, TransactionType.EXPENSE),
            entry(first, 500, TransactionType.EXPENSE),
            entry(month.atEndOfMonth(), 700, TransactionType.EXPENSE),
            entry(month.plusMonths(1).atDay(1), 999, TransactionType.EXPENSE),
        )
        val weeks = ledgerCalendar(month, records)
        assertEquals(5, weeks.size)
        assertEquals(29, weeks.flatten().count { it != null })
        assertNull(weeks.first()[2])
        val start = checkNotNull(weeks.first()[3])
        assertEquals(first, start.date)
        assertEquals(15000L, start.incomeCents)
        assertEquals(3000L, start.expenseCents)
        assertEquals(3, start.entries.size)
        assertEquals(700L, weeks.flatten().filterNotNull().last().expenseCents)
    }

    @Test
    fun calendarAllowsAnEmptyFourWeekMonth() {
        val weeks = ledgerCalendar(YearMonth.of(2027, 2), emptyList())
        assertEquals(4, weeks.size)
        assertEquals(28, weeks.flatten().filterNotNull().size)
        assertEquals(0L, weeks.flatten().filterNotNull().sumOf { it.expenseCents })
    }

    private fun entry(day: LocalDate, cents: Long, type: TransactionType) =
        TransactionEntity(cents, "", type, day.toEpochDay(), "Outros")
}
