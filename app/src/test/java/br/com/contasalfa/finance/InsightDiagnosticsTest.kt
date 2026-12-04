package br.com.contasalfa.finance

import org.junit.Assert.*
import org.junit.Test

class InsightDiagnosticsTest {
    @Test fun dependencyReconcilesWithReceiptsAndProtectionUsesItsOwnSnapshot() {
        val month = java.time.YearMonth.of(2027, 1)
        val day = month.atDay(26)
        val summary = MonthlySummary(month, spentCents = 850, incomeCents = 1_000, limitCents = null,
            cashExpenseCents = 850, pendingIncomeCents = 500, plannedFixedCents = 600, plannedOtherObligationsCents = 300)
        val budget = calculateMonthlyBudget(summary, day)
        val sources = listOf(InsightIncomeSource("payroll", "Salário", 800, scheduled = true),
            InsightIncomeSource("one-off", "Venda", 200, scheduled = false))
        val details = insightDiagnosticDetails(budget, sources, InsightProtection(day, 3_000, 1_200))
        assertEquals("payroll", details.income?.largest?.id)
        assertEquals(200L, details.income?.unscheduledCents)
        assertEquals(650L, details.income?.paidShortfallWithoutLargestCents)
        assertEquals(InsightCommitmentRigidity(900, 1_500), details.commitments)
        assertEquals("2.5", details.protection?.coverage?.stripTrailingZeros()?.toPlainString())
        assertNull(insightDiagnosticDetails(budget, sources.dropLast(1), null).income)
        assertNull(InsightProtection(day, 3_000, 0).coverage)
    }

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
