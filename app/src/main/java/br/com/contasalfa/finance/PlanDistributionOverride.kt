package br.com.contasalfa.finance

data class PlanDistributionOverride(
    val incomeCents: Long,
    val fixed: Int,
    val cards: Int,
    val limits: Int,
    val savings: Int,
) {
    init {
        require(incomeCents in 1..MAX_AMOUNT_CENTS)
        require(listOf(fixed, cards, limits, savings).all { it in 0..100 })
    }

    internal val fixedCents get() = amount(fixed)
    internal val cardCents get() = amount(cards)
    internal val limitCents get() = amount(limits)
    internal val savingsCents get() = amount(savings)

    private fun amount(percent: Int) = (incomeCents * percent + 50L) / 100L
}
