package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth
import java.math.BigInteger

internal data class InsightDiagnostics(
    val realizedDeficit: Long?,
    val largestCategory: CategorySpending?,
    val increaseInPaidSpending: Long?,
)

internal fun insightDiagnostics(balance: Long, spendingChange: Long?, categories: List<CategorySpending>): InsightDiagnostics =
    InsightDiagnostics(
        realizedDeficit = balance.takeIf { it < 0 },
        largestCategory = categories.filter { it.cents > 0 }
            .minWithOrNull(compareByDescending<CategorySpending> { it.cents }.thenBy { it.category }),
        increaseInPaidSpending = spendingChange?.takeIf { it > 0 },
    )

internal const val INSIGHT_SENSITIVITY_KEY = "insight_sensitivity"

internal data class InsightSensitivity(
    val minimumGrowthCents: Long = 0L,
    val minimumGrowthBasisPoints: Int = 0,
    val growthMonths: Int = 3,
    val minimumDeficitCents: Long = 0L,
    val deficitMonths: Int = 2,
    val minimumMarginDropBasisPoints: Int = 0,
) {
    init {
        require(minimumGrowthCents in 0..MAX_AMOUNT_CENTS)
        require(minimumGrowthBasisPoints in 0..100_000)
        require(growthMonths in 3..6)
        require(minimumDeficitCents in 0..MAX_AMOUNT_CENTS && deficitMonths in 2..5)
        require(minimumMarginDropBasisPoints in 0..10_000)
    }

    fun matches(previous: Long, current: Long): Boolean {
        if (previous < 0L || current <= previous) return false
        val difference = current - previous
        if (difference < minimumGrowthCents) return false
        if (minimumGrowthBasisPoints == 0) return true
        if (previous == 0L) return false
        return BigInteger.valueOf(difference) * BigInteger.valueOf(10_000L) >=
            BigInteger.valueOf(previous) * BigInteger.valueOf(minimumGrowthBasisPoints.toLong())
    }

    fun isDeficit(balance: Long): Boolean = balance < 0L && balance <= -minimumDeficitCents

    fun encode(): String =
        "$minimumGrowthCents|$minimumGrowthBasisPoints|$growthMonths|$minimumDeficitCents|$deficitMonths|$minimumMarginDropBasisPoints"

    companion object {
        fun decode(encoded: String): InsightSensitivity? = runCatching {
            val values = encoded.split('|')
            require(values.size == 3 || values.size == 6)
            val growth = InsightSensitivity(values[0].toLong(), values[1].toInt(), values[2].toInt())
            if (values.size == 3) growth else growth.copy(minimumDeficitCents = values[3].toLong(),
                deficitMonths = values[4].toInt(), minimumMarginDropBasisPoints = values[5].toInt())
        }.getOrNull()
    }
}

internal enum class InsightSignal { REPEATED_DEFICIT, SPENDING_GROWTH, DEFICIT_RECOVERY, MARGIN_EROSION }

internal data class InsightTrendEvidence(
    val signal: InsightSignal,
    val months: List<RealizedMonth>,
)

/** Uses consecutive, closed competencies and breaks the series when coverage is unknown. */
internal fun insightTrendEvidence(
    month: YearMonth,
    financialMonthStartDay: Int,
    today: LocalDate,
    trend: List<RealizedMonth>,
    sensitivity: InsightSensitivity = InsightSensitivity(),
): List<InsightTrendEvidence> = insightTrendEvidence(month, financialMonthStartDay, today, trend.groupBy { it.month }, sensitivity)

private fun insightTrendEvidence(
    month: YearMonth,
    financialMonthStartDay: Int,
    today: LocalDate,
    samples: Map<YearMonth, List<RealizedMonth>>,
    sensitivity: InsightSensitivity,
): List<InsightTrendEvidence> {
    if (FinancialMonth(month, financialMonthStartDay).endExclusive > today) return emptyList()
    fun coveredMonth(offset: Long): RealizedMonth? =
        samples[month.minusMonths(offset)]?.singleOrNull()?.takeIf {
            // Zero-activity aggregates do not establish whether a month is covered.
            it.receivedIncomeCents != 0L || it.cashExpenseCents != 0L
        }

    val current = coveredMonth(0) ?: return emptyList()
    val second = coveredMonth(1) ?: return emptyList()
    val first = coveredMonth(2)
    return buildList {
        val deficit = (sensitivity.deficitMonths - 1 downTo 0).mapNotNull { coveredMonth(it.toLong()) }
        if (deficit.size == sensitivity.deficitMonths && deficit.all { sensitivity.isDeficit(it.realBalanceCents) }) {
            add(InsightTrendEvidence(InsightSignal.REPEATED_DEFICIT, deficit))
        }
        val growth = (sensitivity.growthMonths - 1 downTo 0).mapNotNull { coveredMonth(it.toLong()) }
        if (growth.size == sensitivity.growthMonths && growth.zipWithNext().all { (a, b) ->
                sensitivity.matches(a.cashExpenseCents, b.cashExpenseCents)
            }) {
            add(InsightTrendEvidence(InsightSignal.SPENDING_GROWTH, growth))
        }
        val previousDeficit = (sensitivity.deficitMonths downTo 1).mapNotNull { coveredMonth(it.toLong()) }
        if (previousDeficit.size == sensitivity.deficitMonths && current.realBalanceCents >= 0L &&
            previousDeficit.all { sensitivity.isDeficit(it.realBalanceCents) }) {
            add(InsightTrendEvidence(InsightSignal.DEFICIT_RECOVERY, previousDeficit + current))
        }
        if (first != null) {
            val months = listOf(first, second, current)
            val margins = months.map { it.realizedMarginBasisPoints() }
            if (margins.all { it != null && it > 0L } &&
                margins.zipWithNext().all { (from, to) ->
                    val drop = checkNotNull(from) - checkNotNull(to)
                    drop > 0L && drop >= sensitivity.minimumMarginDropBasisPoints
                }) {
                add(InsightTrendEvidence(InsightSignal.MARGIN_EROSION, months))
            }
        }
    }
}

internal fun insightEvidenceHistory(
    trend: List<RealizedMonth>,
    financialMonthStartDay: Int,
    today: LocalDate,
    sensitivity: InsightSensitivity = InsightSensitivity(),
): List<InsightTrendEvidence> {
    val samples = trend.groupBy { it.month }
    return samples.keys.sortedDescending().flatMap { month ->
        insightTrendEvidence(month, financialMonthStartDay, today, samples, sensitivity)
    }
}

internal fun RealizedMonth.realizedMarginBasisPoints(): Long? =
    realizedMarginBasisPoints(realBalanceCents, receivedIncomeCents)

internal fun realizedMarginBasisPoints(realBalanceCents: Long, receivedIncomeCents: Long): Long? =
    receivedIncomeCents.takeIf { it > 0L }?.let { income ->
        BigInteger.valueOf(realBalanceCents).multiply(BigInteger.valueOf(10_000L))
            .divide(BigInteger.valueOf(income)).max(BigInteger.valueOf(Long.MIN_VALUE))
            .min(BigInteger.valueOf(Long.MAX_VALUE)).toLong()
    }

internal data class InsightIncomeSource(val id: String, val title: String, val cents: Long, val scheduled: Boolean)

internal data class InsightIncomeDependence(
    val largest: InsightIncomeSource,
    val receivedCents: Long,
    val unscheduledCents: Long,
    val paidShortfallWithoutLargestCents: Long,
)

internal data class InsightCommitmentRigidity(val commitmentsCents: Long, val forecastIncomeCents: Long)

internal data class InsightProtection(val date: LocalDate, val balanceCents: Long, val essentialCents: Long?) {
    val coverage get() = reserveCoverageMonths(balanceCents, essentialCents)
}

internal data class InsightDiagnosticDetails(
    val income: InsightIncomeDependence?,
    val commitments: InsightCommitmentRigidity?,
    val protection: InsightProtection?,
    val previousProtection: InsightProtection? = null,
) {
    val protectionChange get() = protection?.coverage?.let { current ->
        previousProtection?.coverage?.let { current.compareTo(it) }
    }
}

internal fun insightDiagnosticDetails(
    budget: MonthlyBudget,
    income: List<InsightIncomeSource>,
    protection: InsightProtection?,
    previousProtection: InsightProtection? = null,
): InsightDiagnosticDetails {
    val validSources = income.filter { it.cents > 0L }
    val largest = validSources.minWithOrNull(compareByDescending<InsightIncomeSource> { it.cents }.thenBy { it.id })
    val received = validSources.sumOf { it.cents }
    val dependence = largest?.takeIf { received == budget.receivedIncomeCents }?.let { source ->
        InsightIncomeDependence(source, received, validSources.filterNot { it.scheduled }.sumOf { it.cents },
            (budget.cashExpenseCents - (received - source.cents)).coerceAtLeast(0L))
    }
    val commitments = budget.plannedCommitmentsCents.takeIf { it > 0L }?.let {
        InsightCommitmentRigidity(it, budget.plannedIncomeCents)
    }
    return InsightDiagnosticDetails(dependence, commitments, protection, previousProtection)
}
