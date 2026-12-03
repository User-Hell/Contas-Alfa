package br.com.contasalfa.finance

import br.com.contasalfa.data.TransactionEntity
import java.time.LocalDate
import kotlin.math.abs

internal data class InsightSpendingDay(val date: LocalDate, val categories: List<CategorySpending>) {
    val cents = categories.sumOf { it.cents }
    val count = categories.sumOf { it.count }
}

internal data class SpendingCategoryChange(val category: String, val previous: Long, val current: Long) {
    val difference = current - previous
    val percentage = if (previous > 0L) difference.toDouble() / previous * 100 else null
}

internal data class RecordedSpendingComparison(
    val current: MonthlyInsights,
    val previous: MonthlyInsights,
    val categories: List<SpendingCategoryChange>,
) {
    val currentTotal = current.categories.sumOf { it.cents }
    val previousTotal = previous.categories.sumOf { it.cents }
    val difference = currentTotal - previousTotal
    val percentage = if (previousTotal > 0L) difference.toDouble() / previousTotal * 100 else null
    val currentAverage = if (current.recordedExpenses > 0) currentTotal / current.recordedExpenses else null
    val previousAverage = if (previous.recordedExpenses > 0) previousTotal / previous.recordedExpenses else null
}

internal fun recordedSpendingComparison(
    currentSummary: MonthlySummary,
    current: MonthlyInsights,
    previous: MonthlySummary?,
    previousTransactions: List<TransactionEntity>?,
    today: LocalDate,
): RecordedSpendingComparison? {
    if (previous == null || previousTransactions == null ||
        previous.month != currentSummary.month.minusMonths(1) ||
        previous.financialMonthStartDay != currentSummary.financialMonthStartDay ||
        FinancialMonth(currentSummary.month, currentSummary.financialMonthStartDay).endExclusive > today
    ) return null

    val earlier = monthlyInsights(previous, previousTransactions, null)
    fun MonthlyInsights.hasActivity() = recordedExpenses > 0 || weeklyFlow.any { it.incomeCents != 0L }
    if (!current.hasActivity() || !earlier.hasActivity()) return null

    val before = earlier.categories.associate { it.category to it.cents }
    val after = current.categories.associate { it.category to it.cents }
    val changes = (before.keys + after.keys).map { category ->
        SpendingCategoryChange(category, before[category] ?: 0L, after[category] ?: 0L)
    }.sortedWith(compareByDescending<SpendingCategoryChange> { abs(it.difference.toDouble()) }.thenBy { it.category })
    return RecordedSpendingComparison(current, earlier, changes)
}
