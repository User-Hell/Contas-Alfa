package br.com.contasalfa.finance

import org.junit.Assert.*
import org.junit.Test

class LimitWarningsTest {
    @Test fun crossesConfiguredAndFullThresholdsAtTheCentAndDoesNotRetroactivelyAlert() {
        val below = LimitWarningObservation("lazer", "Lazer", 101, 80, 80)
        val crossed = below.copy(used = 81)
        assertFalse(below.reached(80))
        assertTrue(crossed.reached(80))
        assertFalse(crossed.reached(100))
        assertTrue(crossed.copy(used = 101).reached(100))
        assertEquals(setOf(100), below.copy(warning = 100).thresholds)
        assertFalse(crossedLimitThreshold(null, 101, true, 1, 80))
        assertTrue(crossedLimitThreshold("101:false:1:80", 101, true, 1, 80))
        assertFalse(crossedLimitThreshold("100:false:1:80", 101, true, 1, 80))
        assertFalse(crossedLimitThreshold("101:true:1:80", 101, true, 1, 80))
    }

    @Test fun durableBaselineSurvivesObserverRecreationAndRejectsChangedSettings() {
        val stored = "10000:false:26:80"
        assertTrue(crossedLimitThreshold(stored, 10_000, true, 26, 80))
        assertFalse(crossedLimitThreshold(stored, 10_000, true, 25, 80))
        assertFalse(crossedLimitThreshold(stored, 10_000, true, 26, 90))
        assertFalse(crossedLimitThreshold(stored, 10_000, false, 26, 80))
    }
}
