package br.com.contasalfa.finance

import java.time.YearMonth

internal data class ReserveReplenishment(val referenceCents: Long) {
    init {
        require(referenceCents >= 0)
    }

    fun estimatedMonths(balanceCents: Long, monthlyContributionCents: Long): Long? {
        require(monthlyContributionCents >= 0)
        val deficit = deficitCents(balanceCents)
        if (deficit == 0L) return 0L
        if (monthlyContributionCents == 0L) return null
        return (deficit - 1) / monthlyContributionCents + 1
    }

    fun deficitCents(reserveBalanceCents: Long): Long {
        require(reserveBalanceCents >= 0)
        return (referenceCents - reserveBalanceCents).coerceAtLeast(0)
    }
}

internal data class TemporaryReserveContribution(
    val cents: Long,
    val firstMonth: YearMonth,
    val lastMonth: YearMonth,
) {
    init {
        require(cents >= 0 && lastMonth >= firstMonth)
    }
}

internal fun reserveContributionFor(
    month: YearMonth,
    regularCents: Long,
    temporary: TemporaryReserveContribution?,
): Long {
    require(regularCents >= 0)
    return temporary?.takeIf { month in it.firstMonth..it.lastMonth }?.cents ?: regularCents
}

internal fun reserveReferenceAfterWithdrawal(
    balanceBeforeCents: Long,
    existing: ReserveReplenishment?,
): ReserveReplenishment {
    require(balanceBeforeCents >= 0)
    return existing?.takeIf { it.deficitCents(balanceBeforeCents) > 0 }
        ?: ReserveReplenishment(balanceBeforeCents)
}

internal fun reserveCoverageMonths(balanceCents: Long, essentialMonthlyCents: Long?): java.math.BigDecimal? {
    require(balanceCents >= 0 && (essentialMonthlyCents == null || essentialMonthlyCents >= 0))
    val monthly = essentialMonthlyCents?.takeIf { it > 0 } ?: return null
    return java.math.BigDecimal.valueOf(balanceCents)
        .divide(java.math.BigDecimal.valueOf(monthly), 2, java.math.RoundingMode.DOWN)
}
