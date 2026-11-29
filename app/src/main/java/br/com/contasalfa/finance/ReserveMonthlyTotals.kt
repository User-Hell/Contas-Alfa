package br.com.contasalfa.finance

internal data class ReserveMonthlyTotals(val deposits: Long, val withdrawals: Long) {
    val net: Long get() = deposits - withdrawals
}

internal fun reserveMonthlyTotals(signedCents: Iterable<Long>): ReserveMonthlyTotals {
    var deposits = 0L
    var withdrawals = 0L
    signedCents.forEach { cents ->
        if (cents >= 0) deposits = Math.addExact(deposits, cents)
        else withdrawals = Math.subtractExact(withdrawals, cents)
    }
    return ReserveMonthlyTotals(deposits, withdrawals)
}
