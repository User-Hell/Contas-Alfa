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
    val cashExpenseCents: Long? = null,
    val cashEverydayCents: Long? = null,
    val plannedFixedCents: Long? = null,
    val plannedOtherObligationsCents: Long? = null,
    val openOtherObligationsCents: Long? = null,
    val realizedOtherObligationsCents: Long? = null,
    val statementPaidCents: Long? = null,
    val statementOutstandingCents: Long? = null,
    val overdueObligationsCents: Long = 0,
    val priorOpenObligationsCents: Long = 0,
    val upcomingObligationCount: Int = 0,
    val futureInstallmentCount: Int = 0,
    val categoryLimitRemainingCents: Long? = null,
    val overdrawnCategoryCount: Int = 0,
    val categoryLimitBaseCents: Long? = null,
    val categoryLimitUsedCents: Long? = null,
    val financialMonthStartDay: Int = 1,
    val plannedReserveContributionCents: Long = 0L,
    val reserveContributionProgressCents: Long = 0L,
    val netReserveMovementCents: Long = 0,
    val planOverride: PlanDistributionOverride? = null,
) {
    val availableCents: Long get() = calculateMonthlyBudget(this, br.com.contasalfa.DemoEnvironment.today()).plannedBalanceCents
    val goalDifferenceCents: Long? get() = calculateMonthlyBudget(this, br.com.contasalfa.DemoEnvironment.today()).limitRemainingCents
}
