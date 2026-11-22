package br.com.contasalfa.data

import java.time.YearMonth

data class FixedCommitment(
    val id: String,
    val name: String,
    val cents: Long,
    val income: Boolean,
    val starts: YearMonth,
    val settled: Boolean,
    val installment: String? = null,
)
