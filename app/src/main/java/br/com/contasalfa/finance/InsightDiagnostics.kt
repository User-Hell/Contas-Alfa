package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth

internal data class InsightDiagnostics(
    val realizedDeficit: Long?,
    val largestCategory: CategorySpending?,
    val increaseInPaidSpending: Long?,
)

internal fun insightDiagnostics(balance: Long, spendingChange: Long?, categories: List<CategorySpending>): InsightDiagnostics =
    InsightDiagnostics(
        realizedDeficit = balance.takeIf { it < 0 },
        largestCategory = categories.filter { it.cents > 0 }
            .minWithOrNull(compareByDescending<CategorySpending> { it.cents }.thenBy { it.category }),
        increaseInPaidSpending = spendingChange?.takeIf { it > 0 },
    )

internal enum class InsightSignal { REPEATED_DEFICIT, SPENDING_GROWTH, DEFICIT_RECOVERY }

internal data class InsightTrendEvidence(
    val signal: InsightSignal,
    val months: List<RealizedMonth>,
)

/** Uses consecutive, closed competencies and breaks the series when coverage is unknown. */
internal fun insightTrendEvidence(
    month: YearMonth,
    financialMonthStartDay: Int,
    today: LocalDate,
    trend: List<RealizedMonth>,
): List<InsightTrendEvidence> {
    if (FinancialMonth(month, financialMonthStartDay).endExclusive > today) return emptyList()
    val samples = trend.groupBy { it.month }
    fun coveredMonth(offset: Long): RealizedMonth? =
        samples[month.minusMonths(offset)]?.singleOrNull()?.takeIf {
            // Zero-activity aggregates do not establish whether a month is covered.
            it.receivedIncomeCents != 0L || it.cashExpenseCents != 0L
        }

    val current = coveredMonth(0) ?: return emptyList()
    val second = coveredMonth(1) ?: return emptyList()
    val first = coveredMonth(2)
    return buildList {
        if (second.realBalanceCents < 0L && current.realBalanceCents < 0L) {
            add(InsightTrendEvidence(InsightSignal.REPEATED_DEFICIT, listOf(second, current)))
        }
        if (first != null) {
            val months = listOf(first, second, current)
            if (first.cashExpenseCents < second.cashExpenseCents && second.cashExpenseCents < current.cashExpenseCents) {
                add(InsightTrendEvidence(InsightSignal.SPENDING_GROWTH, months))
            }
            if (first.realBalanceCents < 0L && second.realBalanceCents < 0L && current.realBalanceCents >= 0L) {
                add(InsightTrendEvidence(InsightSignal.DEFICIT_RECOVERY, months))
            }
        }
    }
}

internal fun insightEvidenceHistory(
    trend: List<RealizedMonth>,
    financialMonthStartDay: Int,
    today: LocalDate,
): List<InsightTrendEvidence> = trend.map { it.month }.distinct().sortedDescending().flatMap { month ->
    insightTrendEvidence(month, financialMonthStartDay, today, trend)
}
