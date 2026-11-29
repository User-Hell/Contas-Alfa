package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialMonthTest {
    @Test fun financialMonthIncludesItsStartAndExcludesTheNextClampedStart() {
        val february = FinancialMonth(YearMonth.of(2027, 2), 31)
        assertEquals(LocalDate.of(2027, 2, 28), february.start)
        assertEquals(LocalDate.of(2027, 3, 31), february.endExclusive)
        assertFalse(february.start.minusDays(1) in february)
        assertTrue(february.start in february)
        assertTrue(february.endExclusive.minusDays(1) in february)
        assertFalse(february.endExclusive in february)
    }
}
