package br.com.contasalfa.backup

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class AutomaticFrequencyTest {
    @Test fun schedulesUsingLocalCalendarIncludingShortMonths() {
        val day = LocalDate.of(2028, 1, 31)
        assertEquals(LocalDate.of(2028, 2, 1), AutomaticFrequency.DAILY.next(day))
        assertEquals(LocalDate.of(2028, 2, 7), AutomaticFrequency.WEEKLY.next(day))
        assertEquals(LocalDate.of(2028, 2, 29), AutomaticFrequency.MONTHLY.next(day))
    }
}
