package br.com.contasalfa.finance

internal data class EssentialCost(
    val name: String,
    val cents: Long,
    val fixedId: String? = null,
    val lastDue: java.time.LocalDate? = null,
) {
    init {
        require(lastDue == null || (fixedId?.startsWith("installment:") == true && lastDue.year in 1..9999))
    }
}

internal fun List<EssentialCost>.activeIn(period: FinancialMonth): List<EssentialCost> =
    filter { cost -> cost.lastDue?.let { it >= period.start } ?: true }

internal fun essentialMonthlyTotal(costs: List<EssentialCost>): Long {
    require(costs.all { it.name.isNotBlank() && it.name.length <= 80 && it.cents in 1..MAX_AMOUNT_CENTS })
    val sources = costs.mapNotNull { it.fixedId?.let(::essentialSourceIdentity) }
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
    val historyMonths: Int? = null,
    val observedMonths: Int? = null,
    val intervalDays: Int? = null,
    val lastDue: java.time.LocalDate? = null,
) {
    val monthlyCents: Long = if (intervalDays == null) essentialMonthlyEquivalent(occurrenceCents, intervalMonths)
        else (occurrenceCents * br.com.contasalfa.data.fixedOccurrencesPerYear(intervalMonths, intervalDays) + 6) / 12
}

private const val CATEGORY_SOURCE = "category-average:"

internal fun essentialSourceIdentity(id: String): String =
    if (id.startsWith(CATEGORY_SOURCE)) CATEGORY_SOURCE + id.removePrefix(CATEGORY_SOURCE).substringAfter(':') else id

internal fun essentialCategorySources(competences: List<List<br.com.contasalfa.data.TransactionEntity>>): List<EssentialFixedSource> {
    return listOf(3, 6, 12).flatMap { window ->
        val observed = competences.takeLast(window).filter { it.isNotEmpty() }
        val byCategory = observed.flatten().filter { it.isCategorySpending() }.groupBy { it.category.trim().lowercase() }
        byCategory.mapNotNull { (key, entries) ->
            if (key.isBlank()) return@mapNotNull null
            val total = entries.fold(java.math.BigInteger.ZERO) { sum, entry -> sum + entry.amountCents.toBigInteger() }
            val divisor = observed.size.toBigInteger()
            val average = (total + divisor / 2.toBigInteger()) / divisor
            if (average < 1.toBigInteger() || average > MAX_AMOUNT_CENTS.toBigInteger()) return@mapNotNull null
            EssentialFixedSource("$CATEGORY_SOURCE$window:$key", entries.last().category.trim(),
                average.toLong(), 1, historyMonths = window, observedMonths = observed.size)
        }.sortedBy { it.name.lowercase() }
    }
}

internal fun essentialMonthlyEquivalent(cents: Long, intervalMonths: Int): Long {
    require(cents in 1..MAX_AMOUNT_CENTS && intervalMonths in fixedMonthlyIntervals)
    return cents / intervalMonths + if ((cents % intervalMonths) * 2 >= intervalMonths) 1 else 0
}
