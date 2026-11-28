package br.com.contasalfa.finance

import br.com.contasalfa.data.FixedCommitment
import java.time.LocalDate
import java.time.YearMonth

internal fun remainingObligationCents(plannedCents: Long, paidCents: Long, settled: Boolean): Long =
    if (settled) 0L else (plannedCents - paidCents).coerceAtLeast(0L)

internal enum class ObligationStatus { PENDING, OVERDUE, PAID }

internal fun obligationStatus(settled: Boolean, due: LocalDate?, today: LocalDate): ObligationStatus = when {
    settled -> ObligationStatus.PAID
    due != null && due.isBefore(today) -> ObligationStatus.OVERDUE
    else -> ObligationStatus.PENDING
}

internal val fixedMonthlyIntervals = listOf(1, 2, 3, 6, 12)

internal fun isScheduledFixedMonth(start: YearMonth, month: YearMonth, intervalMonths: Int): Boolean {
    require(intervalMonths in fixedMonthlyIntervals)
    val offset = java.time.temporal.ChronoUnit.MONTHS.between(start, month)
    return offset >= 0 && offset % intervalMonths == 0L
}

internal fun obligationDueDate(competence: YearMonth, dueDay: Int?): LocalDate? =
    dueDay?.let { competence.atDay(it.coerceIn(1, competence.lengthOfMonth())) }

internal data class FixedMonthlyTotals(val incomeCents: Long, val expenseCents: Long)

internal fun fixedMonthlyTotals(
    items: List<FixedCommitment>,
    statementCents: Long,
    competence: YearMonth? = items.maxOfOrNull { it.competence },
): FixedMonthlyTotals {
    var income = 0L
    var expense = statementCents
    items.forEach { item ->
        if (item.transactionId == null && item.installment == null && item.competence == competence) {
            if (item.income) income += item.cents else expense += item.cents
        }
    }
    return FixedMonthlyTotals(income, expense)
}
