package br.com.contasalfa.finance

import java.time.YearMonth

data class MonthlySummary(
    val month: YearMonth,
    val spentCents: Long,
    val incomeCents: Long,
    val limitCents: Long?,
)
