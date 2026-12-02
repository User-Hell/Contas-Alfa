package br.com.contasalfa.finance

import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.data.isManagedPayment
import br.com.contasalfa.data.isUncategorized

internal data class CategoryLimitSpending(
    val cents: Long,
    val entries: List<TransactionEntity>,
)

internal fun TransactionEntity.isCategorySpending(): Boolean =
    type == TransactionType.EXPENSE && !isManagedPayment && creditGroup == null

internal fun categorySpending(transactions: List<TransactionEntity>, name: String): CategoryLimitSpending {
    val entries = transactions.filter { entry ->
        val categoryMatches = if (isUncategorized(name)) isUncategorized(entry.category)
            else entry.category.equals(name, ignoreCase = true)
        entry.isCategorySpending() && categoryMatches
    }
    return CategoryLimitSpending(entries.sumOf { it.amountCents }, entries)
}

internal fun limitUsageRatio(used: Long, limit: Long?): Float =
    limit?.let { (used.toDouble() / it.coerceAtLeast(1)).toFloat() } ?: 0f

internal data class CategoryLimitUsage(val balanceCents: Long, val percent: Long, val progress: Float)

internal fun categoryLimitUsage(usedCents: Long, effectiveLimitCents: Long): CategoryLimitUsage {
    val ratio = limitUsageRatio(usedCents, effectiveLimitCents)
    val percent = java.math.BigDecimal.valueOf(usedCents).movePointRight(2)
        .divide(java.math.BigDecimal.valueOf(effectiveLimitCents), 0, java.math.RoundingMode.DOWN)
        .coerceAtMost(java.math.BigDecimal.valueOf(Long.MAX_VALUE)).toLong()
    return CategoryLimitUsage(effectiveLimitCents - usedCents, percent, ratio.coerceIn(0f, 1f))
}

internal data class CategoryLimitTotals(val effective: Long, val used: Long, val remaining: Long)

internal fun categoryLimitTotals(categories: List<Pair<Long, Long>>): CategoryLimitTotals =
    CategoryLimitTotals(categories.sumOf { it.first }, categories.sumOf { it.second },
        categories.sumOf { (limit, used) -> (limit - used).coerceAtLeast(0L) })
