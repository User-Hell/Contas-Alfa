package br.com.contasalfa.finance

import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import java.time.LocalDate
import java.time.YearMonth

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
    val dailySpending: List<InsightSpendingDay>,
)

internal fun monthlyInsights(
    summary: MonthlySummary,
    transactions: List<TransactionEntity>,
    previous: MonthlySummary?,
): MonthlyInsights {
    val month = summary.month
    val period = FinancialMonth(month, summary.financialMonthStartDay)
    val firstEpochDay = period.start.toEpochDay()
    val days = (period.endExclusive.toEpochDay() - firstEpochDay).toInt()
    val incomeByWeek = LongArray((days + 6) / 7)
    val spendingByWeek = LongArray(incomeByWeek.size)
    val expenses = linkedMapOf<String, CategorySpending>()
    var expenseCount = 0
    val daily = Array(days) { linkedMapOf<String, CategorySpending>() }

    for (item in transactions) {
        val dayOffset = item.dateEpochDay - firstEpochDay
        if (dayOffset !in 0L until days.toLong()) continue
        val week = dayOffset.toInt() / 7
        when (item.type) {
            TransactionType.INCOME -> incomeByWeek[week] += item.amountCents
            TransactionType.EXPENSE -> {
                spendingByWeek[week] += item.amountCents
                expenses.addExpense(item)
                expenseCount++
                daily[dayOffset.toInt()].addExpense(item)
            }
        }
    }

    return MonthlyInsights(
        categories = expenses.sortedSpending(),
        weeklyFlow = incomeByWeek.indices.map { week ->
            WeeklyFlow(week * 7 + 1, minOf(week * 7 + 7, days), incomeByWeek[week], spendingByWeek[week])
        },
        recordedExpenses = expenseCount,
        unitemizedCreditCents = creditRemainder(summary.expectedCreditCents, summary.creditCents),
        previousMonth = previous?.takeIf { it.month == month.minusMonths(1) },
        dailySpending = daily.mapIndexed { offset, categories ->
            InsightSpendingDay(period.start.plusDays(offset.toLong()), categories.sortedSpending())
        },
    )
}


internal fun realizedExpenseCategories(transactions: List<TransactionEntity>): List<CategorySpending> {
    val categories = mutableMapOf<String, CategorySpending>()
    transactions.forEach { item ->
        if (item.type == TransactionType.EXPENSE) {
            categories.addExpense(item)
        }
    }
    return categories.sortedSpending()
}

private fun MutableMap<String, CategorySpending>.addExpense(item: TransactionEntity) {
    val previous = this[item.category]
    this[item.category] = CategorySpending(
        item.category, (previous?.cents ?: 0L) + item.amountCents, (previous?.count ?: 0) + 1,
    )
}

private fun Map<String, CategorySpending>.sortedSpending(): List<CategorySpending> =
    values.sortedWith(compareByDescending<CategorySpending> { it.cents }.thenBy { it.category })


internal fun summaryFromRealizedLedger(month: YearMonth, transactions: List<TransactionEntity>): MonthlySummary {
    val start = month.atDay(1).toEpochDay()
    val end = month.plusMonths(1).atDay(1).toEpochDay()
    var income = 0L
    var expenses = 0L
    transactions.forEach { item ->
        if (item.dateEpochDay in start until end) {
            when (item.type) {
                TransactionType.INCOME -> income += item.amountCents
                TransactionType.EXPENSE -> expenses += item.amountCents
            }
        }
    }
    return MonthlySummary(month, expenses, income, limitCents = null, cashExpenseCents = expenses)
}

internal data class PaidSpendingComparison(val previousCents: Long, val differenceCents: Long)

internal fun comparePaidSpending(
    current: MonthlyBudget, previous: MonthlySummary, today: LocalDate,
): PaidSpendingComparison {
    val earlier = calculateMonthlyBudget(previous, today).cashExpenseCents
    return PaidSpendingComparison(earlier, current.cashExpenseCents - earlier)
}

internal data class RealizedMonth(
    val month: YearMonth,
    val receivedIncomeCents: Long,
    val cashExpenseCents: Long,
    val realBalanceCents: Long,
)

internal fun realizedMonth(summary: MonthlySummary, today: LocalDate): RealizedMonth {
    val budget = calculateMonthlyBudget(summary, today)
    return RealizedMonth(summary.month, budget.receivedIncomeCents, budget.cashExpenseCents, budget.realBalanceCents)
}
