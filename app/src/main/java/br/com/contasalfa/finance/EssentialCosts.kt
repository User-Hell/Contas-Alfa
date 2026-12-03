package br.com.contasalfa.finance

internal data class EssentialCost(val name: String, val cents: Long)

internal fun essentialMonthlyTotal(costs: List<EssentialCost>): Long {
    require(costs.all { it.name.isNotBlank() && it.name.length <= 80 && it.cents in 1..MAX_AMOUNT_CENTS })
    return costs.fold(0L) { sum, cost -> Math.addExact(sum, cost.cents) }.also { require(it <= MAX_AMOUNT_CENTS) }
}

internal fun isDesiredMonth(value: String): Boolean =
    value.matches(Regex("[0-9]{4}-(0[1-9]|1[0-2])"))
