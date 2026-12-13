package br.com.contasalfa.finance

import java.time.YearMonth
import java.time.LocalDate

internal data class ScenarioReference(
    val capturedEpochDay: Long,
    val margins: Map<YearMonth, Long?>,
    val startDay: Int? = null,
    val cardBills: List<ScenarioBill> = emptyList(),
    val officialSources: List<ScenarioOfficialSource> = emptyList(),
) {
    init {
        require(startDay == null || startDay in 1..31)
        require(cardBills.map { it.id }.distinct().size == cardBills.size)
        require(officialSources.map { it.id }.distinct().size == officialSources.size)
    }

    fun competence(date: LocalDate): YearMonth = startDay?.let { financialCompetence(date, it) } ?: YearMonth.from(date)
    fun firstDay(month: YearMonth): LocalDate = FinancialMonth(month, startDay ?: 1).start
    fun matches(other: ScenarioReference): Boolean = startDay == other.startDay && margins == other.margins &&
        cardBills == other.cardBills && officialSources == other.officialSources
}
internal data class ScenarioChange(
    val month: YearMonth,
    val description: String,
    val deltaCents: Long,
    val lastMonth: YearMonth? = month,
    val enabled: Boolean = true,
    val purchase: ScenarioPurchase? = null,
    val advance: ScenarioAdvance? = null,
    val officialChange: ScenarioOfficialChange? = null,
) {
    init {
        require(lastMonth == null || lastMonth >= month)
        require(purchase == null || (lastMonth == month && deltaCents == 0L && advance == null))
        require(advance == null || (lastMonth == month && deltaCents == 0L))
        require(officialChange == null ||
            (purchase == null && advance == null && deltaCents == 0L &&
                month == officialChange.source.month &&
                officialChange.occurrences.all { lastMonth == null || it.month <= lastMonth }))
    }

    fun appliesTo(target: YearMonth): Boolean =
        enabled && target >= month && (lastMonth == null || target <= lastMonth)
}
internal data class FinancialScenario(
    val id: String,
    val name: String,
    val reference: ScenarioReference,
    val changes: List<ScenarioChange> = emptyList(),
    val previousReferences: List<ScenarioReference> = emptyList(),
    val displayHorizon: Int = 12,
) {
    val referenceVersion: Int get() = previousReferences.size + 1

    fun reviseReference(next: ScenarioReference): FinancialScenario =
        if (reference.matches(next)) this
        else copy(reference = next, previousReferences = previousReferences + reference)
}

internal enum class ScenarioSourceType(val label: String, val isIncome: Boolean = false) {
    INCOME("Receita prevista", true), FIXED("Conta fixa"), INSTALLMENT("Parcela avulsa"), STATEMENT("Fatura"),
    EVERYDAY_LIMIT("Limites do dia a dia"), SAVINGS_PLAN("Economia do plano"),
    GOAL_CONTRIBUTION("Aporte adicional à meta"), RESERVE_CONTRIBUTION("Aporte adicional à Reserva"),
    RESERVE_DRAW("Uso explícito da Reserva");

    val isAdditionalFunding get() = this == GOAL_CONTRIBUTION || this == RESERVE_CONTRIBUTION || this == RESERVE_DRAW
    val releasesCash get() = isIncome || this == RESERVE_DRAW
}

internal data class ScenarioOfficialSource(
    val id: String,
    val title: String,
    val type: ScenarioSourceType,
    val month: YearMonth,
    val due: LocalDate?,
    val cents: Long,
    val seriesId: String? = null,
    val minimumCents: Long = if (type.isIncome || type == ScenarioSourceType.SAVINGS_PLAN) 0L else cents,
    val maximumCents: Long = MAX_AMOUNT_CENTS,
) {
    init {
        require(id.isNotBlank() && title.isNotBlank() && cents in 0..maximumCents)
        require(maximumCents in 1..MAX_AMOUNT_CENTS && minimumCents in 0..cents)
        require(if (type.isAdditionalFunding) cents == 0L && !seriesId.isNullOrBlank() else cents > 0L)
        require(seriesId == null || seriesId.isNotBlank())
    }

    fun accepts(value: Long): Boolean = value in minimumCents..maximumCents
}

internal data class ScenarioOfficialChange(
    val source: ScenarioOfficialSource,
    val remainingCents: Long,
    val following: List<ScenarioOfficialSource> = emptyList(),
) {
    val occurrences get() = listOf(source) + following

    init {
        require(occurrences.all { it.accepts(remainingCents) } && occurrences.any { it.cents != remainingCents })
        require(following.all { source.seriesId != null && it.seriesId == source.seriesId &&
            it.type == source.type && it.month >= source.month })
        require(occurrences.map { it.id }.distinct().size == occurrences.size)
    }

    fun applies(reference: ScenarioReference): Boolean = occurrences.all {
        it in reference.officialSources && reference.margins[it.month] != null
    }

    fun conflictsWith(other: ScenarioOfficialChange): Boolean =
        occurrences.any { occurrence -> other.occurrences.any { it.id == occurrence.id } }

    val impactCents: Long get() = impactByMonth().values.fold(0L, Math::addExact)

    fun impactByMonth(): Map<YearMonth, Long> = occurrences.groupingBy { it.month }.fold(0L) { sum, occurrence ->
        val delta = if (occurrence.type.releasesCash) remainingCents - occurrence.cents else occurrence.cents - remainingCents
        Math.addExact(sum, delta)
    }
}
internal data class ScenarioMonth(val month: YearMonth, val originalCents: Long?, val simulatedCents: Long?)

internal fun FinancialScenario.months(): List<ScenarioMonth> {
    val enabled = changes.activeFor(reference).map { it to it.scheduledImpact(reference) }
    return reference.margins.toSortedMap().map { (month, margin) ->
        val simulated = margin?.let { original ->
            val delta = enabled.fold(0L) { sum, (change, costs) ->
                val amount = if (costs != null) costs.getOrDefault(month, 0L)
                    else if (change.appliesTo(month)) change.deltaCents else 0L
                Math.addExact(sum, amount)
            }
            Math.addExact(original, delta)
        }
        ScenarioMonth(month, margin, simulated)
    }
}

internal data class ScenarioComparisonMonth(
    val month: YearMonth,
    val originalCents: Long?,
    val firstCents: Long?,
    val secondCents: Long?,
)

internal fun FinancialScenario.compareWith(other: FinancialScenario): List<ScenarioComparisonMonth>? {
    if (!reference.matches(other.reference)) return null
    return months().zip(other.months()) { first, second ->
        ScenarioComparisonMonth(first.month, first.originalCents, first.simulatedCents, second.simulatedCents)
    }
}

internal fun List<ScenarioMonth>.accumulatedScenarioMargins(): List<ScenarioMonth> {
    var original: Long? = 0L
    var simulated: Long? = 0L
    fun total(previous: Long?, current: Long?): Long? {
        if (previous == null || current == null) return null
        return try { Math.addExact(previous, current) } catch (_: ArithmeticException) { null }
    }
    return map { month ->
        original = total(original, month.originalCents)
        simulated = total(simulated, month.simulatedCents)
        ScenarioMonth(month.month, original, simulated)
    }
}

internal data class ScenarioContribution(val description: String, val cents: Long)

internal data class ScenarioPressure(val deficitMonths: Int, val lowest: ScenarioMonth?, val missingMonths: Int)

internal fun List<ScenarioMonth>.scenarioPressure(): ScenarioPressure {
    val known = filter { it.simulatedCents != null }
    return ScenarioPressure(
        deficitMonths = known.count { requireNotNull(it.simulatedCents) < 0L },
        lowest = known.minByOrNull { requireNotNull(it.simulatedCents) },
        missingMonths = size - known.size,
    )
}

internal fun FinancialScenario.contributions(months: List<YearMonth>): List<ScenarioContribution> =
    changes.activeFor(reference).mapNotNull { change ->
        val costs = change.scheduledImpact(reference)
        if (costs == null) {
            val occurrences = months.count(change::appliesTo)
            if (occurrences == 0) null
            else ScenarioContribution(change.description, Math.multiplyExact(change.deltaCents, occurrences.toLong()))
        } else {
            val amount = months.fold(0L) { sum, month -> Math.addExact(sum, costs.getOrDefault(month, 0L)) }
            if (amount == 0L) null else ScenarioContribution(change.description, amount)
        }
    }

internal fun ScenarioMonth.impactCents(): Long? {
    val original = originalCents ?: return null
    val simulated = simulatedCents ?: return null
    return try { Math.subtractExact(simulated, original) } catch (_: ArithmeticException) { null }
}

internal data class ScenarioBillPart(val id: String, val title: String, val cents: Long) {
    init { require(id.isNotBlank() && title.isNotBlank() && cents > 0L) }
}

internal data class ScenarioBill(
    val id: String, val title: String, val due: LocalDate, val cents: Long,
    val parts: List<ScenarioBillPart> = emptyList(),
) {
    init {
        require(id.isNotBlank() && title.isNotBlank() && cents > 0L)
        require(parts.map { it.id }.distinct().size == parts.size)
        require(parts.fold(0L) { sum, part -> Math.addExact(sum, part.cents) } <= cents)
    }
}

internal data class ScenarioAdvance(val bill: ScenarioBill, val date: LocalDate, val partId: String? = null) {
    private val part = partId?.let { id -> bill.parts.single { it.id == id } }
    val cents get() = part?.cents ?: bill.cents
    val sourceTitle get() = part?.title ?: bill.title

    init { require(date < bill.due) }

    fun conflictsWith(other: ScenarioAdvance): Boolean =
        bill.id == other.bill.id && (partId == null || other.partId == null || partId == other.partId)

    fun applies(reference: ScenarioReference): Boolean =
        bill in reference.cardBills && reference.margins[reference.competence(date)] != null &&
            reference.margins[reference.competence(bill.due)] != null
}

internal enum class ScenarioChangeStatus(val label: String) {
    ACTIVE("Ativa"), DISABLED("Desativada"), MISSING_SOURCE("Fonte mudou ou ficou fora da referência"),
    CONFLICT("Em conflito com hipótese anterior"), OUTSIDE_CAPACITY("Excede o saldo ou o valor restante congelado"),
    NO_EFFECT("Sem efeito neste horizonte"),
}

internal fun FinancialScenario.changeStatuses(): List<ScenarioChangeStatus> = changes.statuses(reference)

private fun List<ScenarioChange>.activeFor(reference: ScenarioReference): List<ScenarioChange> =
    zip(statuses(reference)).filter { it.second == ScenarioChangeStatus.ACTIVE }.map { it.first }

private fun List<ScenarioChange>.statuses(reference: ScenarioReference): List<ScenarioChangeStatus> {
    val reserved = mutableListOf<ScenarioAdvance>()
    val changedSources = mutableListOf<ScenarioOfficialChange>()
    val fundingUsed = mutableMapOf<String, Long>()
    return map { change ->
        val advance = change.advance
        val adjustment = change.officialChange
        when {
            !change.enabled -> ScenarioChangeStatus.DISABLED
            advance != null && !advance.applies(reference) -> ScenarioChangeStatus.MISSING_SOURCE
            adjustment != null && !adjustment.applies(reference) -> ScenarioChangeStatus.MISSING_SOURCE
            advance != null && reserved.any(advance::conflictsWith) -> ScenarioChangeStatus.CONFLICT
            adjustment != null && changedSources.any(adjustment::conflictsWith) -> ScenarioChangeStatus.CONFLICT
            !change.hasEffect(reference) -> ScenarioChangeStatus.NO_EFFECT
            else -> {
                if (adjustment != null) {
                    val source = adjustment.source
                    if (source.type.isAdditionalFunding) {
                        val key = checkNotNull(source.seriesId)
                        val used = fundingUsed.getOrDefault(key, 0L)
                        val total = Math.multiplyExact(adjustment.remainingCents, adjustment.occurrences.size.toLong())
                        if (total > source.maximumCents - used) return@map ScenarioChangeStatus.OUTSIDE_CAPACITY
                        fundingUsed[key] = used + total
                    }
                    changedSources.add(adjustment)
                }
                if (advance != null) reserved.add(advance)
                ScenarioChangeStatus.ACTIVE
            }
        }
    }
}

private fun ScenarioChange.hasEffect(reference: ScenarioReference): Boolean {
    val scheduled = scheduledImpact(reference)
    return reference.margins.any { (month, margin) ->
        margin != null && if (scheduled == null) appliesTo(month) && deltaCents != 0L
            else scheduled.getOrDefault(month, 0L) != 0L
    }
}

private fun ScenarioChange.scheduledImpact(reference: ScenarioReference): Map<YearMonth, Long>? {
    if (purchase != null) return purchase.monthlyCosts(reference.startDay).mapValues { -it.value }
    if (officialChange != null) return officialChange.impactByMonth()
    val move = advance ?: return null
    val target = reference.competence(move.date)
    val origin = reference.competence(move.bill.due)
    return if (target == origin) emptyMap() else mapOf(target to -move.cents, origin to move.cents)
}
