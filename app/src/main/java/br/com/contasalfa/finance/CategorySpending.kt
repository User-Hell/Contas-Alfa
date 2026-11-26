package br.com.contasalfa.finance

import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.data.isManagedPayment
import br.com.contasalfa.data.isUncategorized

internal data class CategoryLimitSpending(
    val cents: Long,
    val entries: List<TransactionEntity>,
)

internal fun categorySpending(transactions: List<TransactionEntity>, name: String): CategoryLimitSpending {
    val entries = transactions.filter { entry ->
        val categoryMatches = if (isUncategorized(name)) isUncategorized(entry.category)
            else entry.category.equals(name, ignoreCase = true)
        entry.type == TransactionType.EXPENSE && !entry.isManagedPayment &&
            entry.creditGroup == null && categoryMatches
    }
    return CategoryLimitSpending(entries.sumOf { it.amountCents }, entries)
}

internal fun limitUsageRatio(used: Long, limit: Long?): Float =
    limit?.let { (used.toDouble() / it.coerceAtLeast(1)).toFloat() } ?: 0f
