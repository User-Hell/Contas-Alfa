package br.com.contasalfa.finance

internal data class EssentialCost(val name: String, val cents: Long, val fixedId: String? = null)

internal fun essentialMonthlyTotal(costs: List<EssentialCost>): Long {
    require(costs.all { it.name.isNotBlank() && it.name.length <= 80 && it.cents in 1..MAX_AMOUNT_CENTS })
    val sources = costs.mapNotNull { it.fixedId }
    require(sources.all { it.isNotBlank() } && sources.size == sources.toSet().size)
    return costs.fold(0L) { sum, cost -> Math.addExact(sum, cost.cents) }.also { require(it <= MAX_AMOUNT_CENTS) }
}

internal fun isDesiredMonth(value: String): Boolean =
    value.matches(Regex("[0-9]{4}-(0[1-9]|1[0-2])"))

internal fun compareGoalDeadline(current: java.time.YearMonth, desired: String?, months: Long?): Long? {
    if (desired == null || months == null || !isDesiredMonth(desired)) return null
    val available = java.time.temporal.ChronoUnit.MONTHS.between(current, java.time.YearMonth.parse(desired))
    return months - available
}

internal data class EssentialFixedSource(
    val id: String,
    val name: String,
    val occurrenceCents: Long,
    val intervalMonths: Int,
) {
    val monthlyCents: Long = essentialMonthlyEquivalent(occurrenceCents, intervalMonths)
}

internal fun essentialMonthlyEquivalent(cents: Long, intervalMonths: Int): Long {
    require(cents in 1..MAX_AMOUNT_CENTS && intervalMonths in fixedMonthlyIntervals)
    return cents / intervalMonths + if ((cents % intervalMonths) * 2 >= intervalMonths) 1 else 0
}
