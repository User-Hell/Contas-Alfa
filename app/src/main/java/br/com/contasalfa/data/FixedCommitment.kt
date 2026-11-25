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
    val details: String = "",
    val dueDay: Int? = null,
)

data class FixedDraft(
    val name: String,
    val cents: Long,
    val income: Boolean,
    val dueDay: Int?,
    val card: String,
    val method: String?,
    val firstInstallment: Int?,
    val totalInstallments: Int?,
    val reminderDays: Int? = null,
)
