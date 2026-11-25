package br.com.contasalfa.finance

import br.com.contasalfa.data.STATEMENT_LEDGER_ID
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType

internal data class CategorySpending(val category: String, val cents: Long, val count: Int)

internal data class WeeklyFlow(
    val firstDay: Int,
    val lastDay: Int,
    val incomeCents: Long,
    val spendingCents: Long,
)

internal data class MonthlyInsights(
    val categories: List<CategorySpending>,
    val weeklyFlow: List<WeeklyFlow>,
    val recordedExpenses: Int,
    val unitemizedCreditCents: Long,
    val previousMonth: MonthlySummary?,
)

internal fun monthlyInsights(
    summary: MonthlySummary,
    transactions: List<TransactionEntity>,
    previous: MonthlySummary?,
): MonthlyInsights {
    val month = summary.month
    val firstEpochDay = month.atDay(1).toEpochDay()
    val days = month.lengthOfMonth()
    val incomeByWeek = LongArray((days + 6) / 7)
    val spendingByWeek = LongArray(incomeByWeek.size)
    val byCategory = mutableMapOf<String, CategorySpending>()
    var expenseCount = 0

    for (item in transactions) {
        // The undetailed part of the statement is reported separately below.
        if (item.id == STATEMENT_LEDGER_ID) continue
        val dayOffset = item.dateEpochDay - firstEpochDay
        if (dayOffset !in 0L until days.toLong()) continue
        val week = dayOffset.toInt() / 7
        when (item.type) {
            TransactionType.INCOME -> incomeByWeek[week] += item.amountCents
            TransactionType.EXPENSE -> {
                spendingByWeek[week] += item.amountCents
                expenseCount++
                val category = byCategory[item.category]
                byCategory[item.category] = CategorySpending(
                    item.category, (category?.cents ?: 0L) + item.amountCents, (category?.count ?: 0) + 1,
                )
            }
        }
    }

    return MonthlyInsights(
        categories = byCategory.values.sortedWith(compareByDescending<CategorySpending> { it.cents }
            .thenBy { it.category }),
        weeklyFlow = incomeByWeek.indices.map { week ->
            WeeklyFlow(week * 7 + 1, minOf(week * 7 + 7, days), incomeByWeek[week], spendingByWeek[week])
        },
        recordedExpenses = expenseCount,
        unitemizedCreditCents = creditRemainder(summary.expectedCreditCents, summary.creditCents),
        previousMonth = previous?.takeIf { it.month == month.minusMonths(1) },
    )
}
