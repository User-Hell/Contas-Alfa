package br.com.contasalfa.finance

import org.junit.Assert.assertEquals
import org.junit.Test

class ReserveMonthlyTotalsTest {
    @Test fun depositsAndWithdrawalsStayVisibleWhenNetIsZeroOrNegative() {
        val balanced = reserveMonthlyTotals(listOf(20_000, -20_000))
        assertEquals(20_000L, balanced.deposits)
        assertEquals(20_000L, balanced.withdrawals)
        assertEquals(0L, balanced.net)
        assertEquals(-1L, reserveMonthlyTotals(listOf(20_000, -20_001)).net)
    }
}
