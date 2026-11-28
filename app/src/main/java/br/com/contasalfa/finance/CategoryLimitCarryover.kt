package br.com.contasalfa.finance

import java.time.YearMonth

/** One category's resolved configuration and eligible spending for a competence. */
internal data class CategoryLimitPeriod(
    val month: YearMonth,
    val baseCents: Long,
    val usedCents: Long,
    val carriesUnused: Boolean,
) {
    init {
        require(baseCents > 0 && usedCents >= 0)
    }
}

internal data class CategoryLimitAllocation(val baseCents: Long, val carriedCents: Long) {
    val effectiveCents: Long get() = Math.addExact(baseCents, carriedCents)
    fun unusedCents(usedCents: Long): Long = (effectiveCents - usedCents).coerceAtLeast(0L)
}

internal data class ScheduledCategoryLimit(val baseCents: Long?, val carriesUnused: Boolean)

internal fun nextCategoryLimit(
    current: CategoryLimitAllocation,
    usedCents: Long,
    carriesUnused: Boolean,
    scheduled: ScheduledCategoryLimit?,
): CategoryLimitAllocation? {
    val base = if (scheduled == null) current.baseCents else scheduled.baseCents ?: return null
    val carried = if (carriesUnused && scheduled?.carriesUnused != false) current.unusedCents(usedCents) else 0L
    return CategoryLimitAllocation(base, carried)
}

/**
 * Derives each month's effective limit from its inputs. Recompute the chain after historical
 * changes; no transaction, notification or accumulated value is written by this operation.
 */
internal fun categoryLimitAllocations(periods: List<CategoryLimitPeriod>): Map<YearMonth, CategoryLimitAllocation> {
    val ordered = periods.sortedBy(CategoryLimitPeriod::month)
    require(ordered.zipWithNext().none { (left, right) -> left.month == right.month })
    return buildMap {
        var previousMonth: YearMonth? = null
        var previousUnused = 0L
        for (period in ordered) {
            val carried = if (period.carriesUnused && previousMonth?.plusMonths(1) == period.month)
                previousUnused else 0L
            val allocation = CategoryLimitAllocation(period.baseCents, carried)
            put(period.month, allocation)
            previousUnused = if (period.carriesUnused)
                allocation.unusedCents(period.usedCents) else 0L
            previousMonth = period.month
        }
    }
}
