package br.com.contasalfa.finance

import java.time.LocalDate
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
    val pendingFixedCents: Long = 0,
    val pendingIncomeCents: Long = 0,
    val fixedPaidCount: Int = 0,
    val pendingFixedCount: Int = 0,
    val cardBookedCents: Long = 0,
    val cardFirstCents: Long = 0,
    val manualFirstCents: Long = 0,
    val manualScheduleAdjustment: Long = 0,
    val cardRealizedCents: Long = 0,
    val cardInvoiceCents: Long? = null,
) {
    val availableCents: Long get() = calculateMonthlyBudget(this, LocalDate.now()).spareCents
    val goalDifferenceCents: Long? get() = calculateMonthlyBudget(this, LocalDate.now()).limitRemainingCents
}
