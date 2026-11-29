package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class ReserveBalanceHistoryTest {
    private val end = YearMonth.of(2026, 4)
    private val entries = listOf(
        LocalDate.of(2026, 4, 19) to -300L,
        LocalDate.of(2026, 1, 20) to 900L,
        LocalDate.of(2026, 5, 20) to 1200L,
        LocalDate.of(2026, 4, 20) to 50L,
    )

    @Test fun windowCarriesOpeningBalanceAcrossAnEmptyMonth() {
        val series = reserveBalanceHistory(entries, end, 20, 3)
        assertEquals(listOf(900L, 600L, 650L), series.map { it.balance })
        assertEquals(listOf(0L, -300L, 50L), series.map { it.net })
        assertEquals(end.minusMonths(2), series.first().month)
    }

    @Test fun fullHistoryStartsAtFirstEffectiveMovement() {
        assertEquals(4, reserveBalanceHistory(entries, end, 20, null).size)
        assertEquals(emptyList<ReserveBalancePoint>(), reserveBalanceHistory(entries, end.minusYears(1), 20, null))
    }
}
