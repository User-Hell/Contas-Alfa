package br.com.contasalfa.data

import br.com.contasalfa.finance.CategoryLimitPeriod
import br.com.contasalfa.finance.FinancialMonth
import br.com.contasalfa.finance.financialCompetence
import br.com.contasalfa.finance.categoryLimitAllocations
import br.com.contasalfa.finance.isCategorySpending
import java.time.LocalDate
import java.time.YearMonth

internal suspend fun resolvedCategoryLimits(planning: PlanningDao, finance: FinanceDao, month: YearMonth, startDay: Int = 1): List<CategoryLimit> {
    val target = month.toString()
    val rules = planning.limitRulesThrough(target)
    if (rules.isEmpty()) return planning.monthLimits(target)
    val first = YearMonth.parse(rules.first().month)
    val overrides = planning.limitOverrides(first.toString(), target)
        .filterNot { isUncategorized(it.name) }.groupBy { limitCategoryKey(it.name) }
    val spending = if (rules.any { it.carry }) {
        finance.cashTransactions(FinancialMonth(first, startDay).start.toEpochDay(), FinancialMonth(month, startDay).start.toEpochDay())
            .asSequence().filter(TransactionEntity::isCategorySpending)
            .groupingBy { financialCompetence(LocalDate.ofEpochDay(it.dateEpochDay), startDay) to limitCategoryKey(it.category) }
            .fold(0L) { cents, row -> cents + row.amountCents }
    } else emptyMap()
    val resolved = rules.groupBy { limitCategoryKey(it.name) }.mapNotNull { (key, timeline) ->
        val active = timeline.last()
        val base = active.cents ?: return@mapNotNull null
        if (overrides[key].orEmpty().any { it.month == target }) return@mapNotNull null
        val byMonth = timeline.associateBy { YearMonth.parse(it.month) }
        val overridesByMonth = overrides[key].orEmpty().associateBy { YearMonth.parse(it.month) }
        var rule: CategoryLimitRule? = null
        val periods = generateSequence(YearMonth.parse(timeline.first().month)) { it.plusMonths(1) }
            .takeWhile { it <= month }.mapNotNull { period ->
                byMonth[period]?.let { rule = it }
                val monthly = overridesByMonth[period]
                val amount = monthly?.cents ?: rule?.cents ?: return@mapNotNull null
                if (amount <= 0) return@mapNotNull null
                CategoryLimitPeriod(period, amount, spending[period to key] ?: 0L, monthly == null && rule?.carry == true)
            }.toList()
        val allocation = categoryLimitAllocations(periods).getValue(month)
        CategoryLimit(target, active.name, allocation.effectiveCents, active.icon).apply {
            baseCents = base
            recurring = true
            carry = active.carry
        }
    }
    return (overrides.values.flatten().filter { it.month == target } + resolved)
        .sortedBy { limitCategoryKey(it.name) }
}
