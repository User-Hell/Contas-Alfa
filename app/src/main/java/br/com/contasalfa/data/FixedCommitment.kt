package br.com.contasalfa.data

import java.time.LocalDate
import java.time.YearMonth

data class ObligationPayment(val date: LocalDate, val cents: Long, val settled: Boolean, val note: String? = null)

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
    val competence: YearMonth = starts,
    val remainingCents: Long = if (settled) 0 else cents,
    val paidCents: Long = 0,
    val due: LocalDate? = null,
    val overdue: Boolean = false,
    val paymentDate: LocalDate? = null,
    val plannedCents: Long = cents,
    val payments: List<ObligationPayment> = emptyList(),
    val transactionId: Long? = null,
    val recurring: Boolean = false,
    val category: String? = null,
    val seriesId: String = id,
    val displayCompetence: YearMonth = competence,
    val variableAmount: Boolean = false,
    val note: String? = null,
    val symbol: LimitIcon? = null,
    val colorRgb: Int? = null,
)

internal data class FixedRateHistory(
    val rates: List<Pair<YearMonth, Long>>,
    val year: Int,
    val realizedCents: Long,
    val futureOpenCents: Long?,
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
    val intervalMonths: Int = 1,
    val subscription: Boolean = false,
    val category: String? = null,
    val starts: YearMonth? = null,
    val intervalDays: Int? = null,
    val firstDue: LocalDate? = null,
    val variableAmount: Boolean = false,
    val note: String? = null,
    val symbol: LimitIcon? = null,
    val colorRgb: Int? = null,
)

internal data class FixedSubscription(
    val id: String,
    val name: String,
    val intervalMonths: Int,
    val occurrenceCents: Long,
    val endsBefore: YearMonth?,
    val next: FixedCommitment?,
    val category: String?,
    val intervalDays: Int? = null,
) {
    val annualCents: Long get() = occurrenceCents * fixedOccurrencesPerYear(intervalMonths, intervalDays)
    val monthlyCents: Long get() = (annualCents + 6) / 12
}

internal fun fixedOccurrencesPerYear(intervalMonths: Int, intervalDays: Int?): Int =
    if (intervalDays == null) 12 / intervalMonths else 364 / intervalDays
