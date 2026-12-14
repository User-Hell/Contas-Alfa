package br.com.contasalfa.finance

import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryLimitUsageTest {
    @Test fun legacyIncomeWithAnExpenseCategoryDoesNotEnterTheLimit() {
        val expense = TransactionEntity(5_000, "Compras", TransactionType.EXPENSE, 1, "Mercado")
        val income = TransactionEntity(30_000, "Receita antiga", TransactionType.INCOME, 1, "Mercado")
        assertEquals(CategoryLimitSpending(5_000, listOf(expense)), categorySpending(listOf(income, expense), "Mercado"))
    }

    @Test fun keepsTheRealOverrunWhileCappingVisualProgress() {
        assertEquals(CategoryLimitUsage(-5_000, 150, 1f), categoryLimitUsage(15_000, 10_000))
        assertEquals(CategoryLimitUsage(0, 100, 1f), categoryLimitUsage(10_000, 10_000))
        assertEquals(CategoryLimitUsage(9_999, 0, 0.0001f), categoryLimitUsage(1, 10_000))
        assertEquals(CategoryLimitUsage(10_000, 0, 0f), categoryLimitUsage(0, 10_000))
    }
}
