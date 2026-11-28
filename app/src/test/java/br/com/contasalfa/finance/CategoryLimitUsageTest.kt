package br.com.contasalfa.finance

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryLimitUsageTest {
    @Test fun keepsTheRealOverrunWhileCappingVisualProgress() {
        assertEquals(CategoryLimitUsage(-5_000, 150, 1f), categoryLimitUsage(15_000, 10_000))
        assertEquals(CategoryLimitUsage(0, 100, 1f), categoryLimitUsage(10_000, 10_000))
        assertEquals(CategoryLimitUsage(9_999, 0, 0.0001f), categoryLimitUsage(1, 10_000))
        assertEquals(CategoryLimitUsage(10_000, 0, 0f), categoryLimitUsage(0, 10_000))
    }
}
