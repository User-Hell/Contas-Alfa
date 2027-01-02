package br.com.contasalfa.feature

import br.com.contasalfa.finance.ScenarioReference
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenarioCoverageTest {
    private val start = YearMonth.of(2026, 12)

    @Test fun shorterThanRequested() {
        val window = ScenarioReference(0, (0L..5L).associate { start.plusMonths(it) to 100L }).coverageFor(12)
        assertEquals(6, window.shortfall)
        assertEquals(0, window.gaps)
        assertEquals("6 de 12 meses com base", window.count)
    }

    @Test fun sortedWindowCountsZeroButNotMissingMargins() {
        val ref = ScenarioReference(0, mapOf(start.plusMonths(3) to 400L, start.plusMonths(2) to null,
            start to 0L, start.plusMonths(1) to -100L))
        val window = ref.coverageFor(3)
        assertEquals(0, window.shortfall)
        assertEquals(1, window.gaps)
        assertEquals(2, window.known)
        assertTrue(window.span.contains("2026") && window.span.contains("2027"))
    }

    @Test fun emptyAndSingleMonth() {
        assertEquals(12, ScenarioReference(0, emptyMap()).coverageFor(12).shortfall)
        val window = ScenarioReference(0, mapOf(start to null)).coverageFor(6)
        assertEquals(5, window.shortfall)
        assertEquals(1, window.gaps)
        assertEquals(0, window.known)
    }
}
