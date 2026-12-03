package br.com.contasalfa.finance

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
