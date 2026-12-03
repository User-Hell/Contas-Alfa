package br.com.contasalfa.finance

import org.junit.Assert.*
import org.junit.Test

class InsightDiagnosticsTest {
    @Test fun usesRealizedInputsAndBreaksCategoryTiesDeterministically() {
        val expenses = listOf(CategorySpending("Z", 500, 1), CategorySpending("A", 500, 2))
        val result = insightDiagnostics(-100L, 150L, expenses)
        assertEquals(-100L, result.realizedDeficit)
        assertEquals(150L, result.increaseInPaidSpending)
        assertEquals("A", result.largestCategory?.category)
        assertEquals(result, insightDiagnostics(-100L, 150L, expenses.reversed()))
        assertEquals(InsightDiagnostics(null, null, null), insightDiagnostics(100L, -10L, emptyList()))
    }
}
