package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

internal data class ProjectionInstallmentItem(val id: String, val name: String, val cents: Long)

internal data class ProjectionInstallmentTimeline(val name: String, val amounts: Map<YearMonth, Long>, val lastMonth: YearMonth)

internal data class ProjectionEvidence(
    val explicit: Boolean,
    val recurring: Boolean,
    val incomeKnown: Boolean,
    val installmentCents: Long = 0,
    val installmentsEnding: List<String> = emptyList(),
    val installmentItems: List<ProjectionInstallmentItem> = emptyList(),
)

internal data class ProjectedBudgetMonth(
    val month: YearMonth,
    val budget: MonthlyBudget?,
    val evidence: ProjectionEvidence,
) {
    val incomeCents: Long? get() = budget?.plannedIncomeCents?.takeIf { evidence.incomeKnown }
    val installmentCents: Long get() = evidence.installmentCents
        .coerceIn(0, budget?.plannedOtherObligationsCents ?: 0)
    val otherObligationsCents: Long? get() = budget?.plannedOtherObligationsCents?.minus(installmentCents)
    val freeMarginCents: Long? get() = budget?.freeMarginCents?.takeIf { evidence.incomeKnown }
    // The adjusted budget belongs exclusively to the projection screen.
    fun withAssumptions(changes: Map<ProjectionAssumption, Long>): ProjectedBudgetMonth {
        val original = budget ?: return this
        if (changes.isEmpty()) return this
        val income = changes[ProjectionAssumption.INCOME] ?: original.plannedIncomeCents
        val fixed = changes[ProjectionAssumption.FIXED] ?: original.plannedFixedCents
        val installments = changes[ProjectionAssumption.INSTALLMENTS] ?: installmentCents
        val other = (otherObligationsCents ?: 0L) + installments
        val everyday = changes[ProjectionAssumption.EVERYDAY] ?: original.plannedEverydayLimitCents
        val savings = changes[ProjectionAssumption.SAVINGS] ?: original.plannedSavingsCents
        return copy(budget = original.copy(
            plannedIncomeCents = income,
            plannedFixedCents = fixed,
            plannedOtherObligationsCents = other,
            plannedEverydayLimitCents = everyday,
            plannedSavingsCents = savings,
            freeMarginCents = income - fixed - other - (everyday ?: 0L) - savings,
        ), evidence = evidence.copy(
            incomeKnown = evidence.incomeKnown || ProjectionAssumption.INCOME in changes,
            installmentCents = installments,
        ))
    }

    fun assumptionAmount(kind: ProjectionAssumption): Long? = when (kind) {
        ProjectionAssumption.INCOME -> incomeCents
        ProjectionAssumption.FIXED -> budget?.plannedFixedCents
        ProjectionAssumption.INSTALLMENTS -> installmentCents.takeIf { budget != null }
        ProjectionAssumption.EVERYDAY -> budget?.plannedEverydayLimitCents
        ProjectionAssumption.SAVINGS -> budget?.plannedSavingsCents
    }

    fun commitmentPercentage(fullPlan: Boolean): Double? {
        val income = incomeCents?.takeIf { it > 0 } ?: return null
        val commitments = budget?.plannedCommitmentsCents ?: return null
        val total = if (fullPlan) income - (freeMarginCents ?: return null) else commitments
        return total.toDouble() / income * 100
    }

    fun scenarioMargins(savingCents: Long, contingencyCents: Long): ProjectionScenarioMargins? {
        require(savingCents >= 0 && contingencyCents >= 0)
        val planned = freeMarginCents ?: return null
        val everyday = budget?.plannedEverydayLimitCents
        return ProjectionScenarioMargins(
            economical = if (savingCents == 0L) planned else everyday?.let { planned + savingCents.coerceAtMost(it.coerceAtLeast(0)) },
            planned = planned,
            prudent = planned - contingencyCents,
        )
    }

    val deficitCents: Long? get() = freeMarginCents?.let { (-it).coerceAtLeast(0) }
}

internal enum class ProjectionAssumption { INCOME, FIXED, INSTALLMENTS, EVERYDAY, SAVINGS }

internal data class ProjectionScenarioMargins(val economical: Long?, val planned: Long, val prudent: Long)

internal class ShoppingProjection(
    summaries: List<MonthlySummary>,
    today: LocalDate,
    private val evidenceByMonth: Map<YearMonth, ProjectionEvidence> = summaries.associate { summary ->
        summary.month to ProjectionEvidence(explicit = true, recurring = false, incomeKnown = true)
    },
) {
    private val month = YearMonth.from(today)
    private val budgets = summaries.associate { it.month to calculateMonthlyBudget(it, today) }
    val spare = budgets[month]?.availability?.nowCents ?: 0L
    private val runningCosts = (1L..3).sumOf { budgets[month.minusMonths(it)]?.everydayCents ?: 0L } / 3

    private fun period(period: YearMonth): ProjectedBudgetMonth {
        val evidence = evidenceByMonth[period] ?: ProjectionEvidence(false, false, false)
        val budget = budgets[period]?.takeIf { evidence.explicit || evidence.recurring || period == month }
        return ProjectedBudgetMonth(period, budget, evidence)
    }

    fun months(horizon: Int): List<ProjectedBudgetMonth> {
        require(horizon in setOf(3, 6, 12))
        return (1L..horizon.toLong()).map { period(month.plusMonths(it)) }
    }

    fun installmentTimeline(horizon: Int): List<ProjectionInstallmentTimeline> {
        val shown = months(horizon).map { it.month }.toSet()
        return evidenceByMonth.flatMap { (period, evidence) ->
            evidence.installmentItems.map { period to it }
        }.groupBy { it.second.id }.values.mapNotNull { items ->
            val amounts = items.groupBy { it.first }.mapValues { (_, rows) -> rows.sumOf { it.second.cents } }
            if (amounts.keys.none { it in shown }) return@mapNotNull null
            ProjectionInstallmentTimeline(items.first().second.name, amounts, amounts.keys.max())
        }.sortedWith(compareBy({ it.lastMonth }, { it.name }))
    }

    fun impact(quote: PurchaseQuote): List<PurchaseMonthImpact> {
        val margins = quote.impactByMonth.keys.mapNotNull { period ->
            period(period).freeMarginCents?.let { period to it }
        }.toMap()
        return projectPurchase(quote, margins)
    }

    private fun affordability(period: YearMonth): Long? {
        val projection = period(period)
        val budget = projection.budget ?: return null
        val income = projection.incomeCents ?: return null
        return income - budget.plannedCommitmentsCents - budget.plannedSavingsCents - runningCosts
    }

    // An unknown month prevents a chronological estimate of when savings will add up.
    val future = (1L..24).asSequence().map { month.plusMonths(it) }
        .map { it to affordability(it) }.takeWhile { it.second != null }
        .map { (period, cents) -> period to checkNotNull(cents) }.toList()

    fun label(price: Long): String {
        if (price <= spare) return "Cabe agora (sobra ${formatMoney(spare - price)})"
        var saved = spare
        for ((period, change) in future) {
            saved += change
            if (saved >= price) return "A partir de ${period.atDay(1).format(toolDateFormat)}"
        }
        return if (future.size < 24) "Planejamento futuro insuficiente" else "Não cabe no ritmo atual"
    }

    fun installments(price: Long, count: Int): List<ProjectedInstallment> =
        creditSchedule(price, month.atDay(1), count).map { (date, amount) ->
            val period = YearMonth.from(date)
            val available = if (period == month) spare else affordability(period)
            ProjectedInstallment(period, amount, available?.minus(amount) ?: 0L, available != null)
        }
}

internal data class ProjectedInstallment(
    val month: YearMonth,
    val amountCents: Long,
    val remainingCents: Long,
    val hasPlanning: Boolean = true,
)

internal val toolDateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy")
