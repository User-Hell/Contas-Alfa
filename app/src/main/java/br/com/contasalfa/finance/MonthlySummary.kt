package br.com.contasalfa.finance

import java.time.YearMonth

data class MonthlySummary(
    val month: YearMonth,
    val spentCents: Long,
    val incomeCents: Long,
    val limitCents: Long?,
    val creditCents: Long = 0,
    val expectedCreditCents: Long = 0,
    val creditPaid: Boolean = false,
    val savingsTargetCents: Long? = null,
    val savedCents: Long = 0,
    val recurringStatement: Boolean = false,
    val fixedSpentCents: Long = 0,
) {
    val availableCents: Long get() = incomeCents - spentCents - savedCents
    val goalDifferenceCents: Long? get() = limitCents?.minus(spentCents)
}
