package br.com.contasalfa.finance

import java.time.YearMonth
import java.time.LocalDate

internal data class ScenarioReference(
    val capturedEpochDay: Long,
    val margins: Map<YearMonth, Long?>,
    val startDay: Int? = null,
    val cardBills: List<ScenarioBill> = emptyList(),
) {
    init {
        require(startDay == null || startDay in 1..31)
        require(cardBills.map { it.id }.distinct().size == cardBills.size)
    }

    fun competence(date: LocalDate): YearMonth = startDay?.let { financialCompetence(date, it) } ?: YearMonth.from(date)
    fun firstDay(month: YearMonth): LocalDate = FinancialMonth(month, startDay ?: 1).start
    fun matches(other: ScenarioReference): Boolean = startDay == other.startDay && margins == other.margins && cardBills == other.cardBills
}
internal data class ScenarioChange(
    val month: YearMonth,
    val description: String,
    val deltaCents: Long,
    val lastMonth: YearMonth? = month,
    val enabled: Boolean = true,
    val purchase: ScenarioPurchase? = null,
    val advance: ScenarioAdvance? = null,
) {
    init {
        require(lastMonth == null || lastMonth >= month)
        require(purchase == null || (lastMonth == month && deltaCents == 0L && advance == null))
        require(advance == null || (lastMonth == month && deltaCents == 0L))
    }

    fun appliesTo(target: YearMonth): Boolean =
        enabled && target >= month && (lastMonth == null || target <= lastMonth)
}
internal data class FinancialScenario(
    val id: String,
    val name: String,
    val reference: ScenarioReference,
    val changes: List<ScenarioChange> = emptyList(),
)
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

private fun List<ScenarioChange>.activeFor(reference: ScenarioReference): List<ScenarioChange> {
    val reserved = mutableListOf<ScenarioAdvance>()
    return filter { change ->
        change.enabled && (change.advance?.let { move ->
            if (!move.applies(reference) || reserved.any(move::conflictsWith)) false
            else reserved.add(move)
        } ?: true)
    }
}

private fun ScenarioChange.scheduledImpact(reference: ScenarioReference): Map<YearMonth, Long>? {
    if (purchase != null) return purchase.monthlyCosts(reference.startDay).mapValues { -it.value }
    val move = advance ?: return null
    val target = reference.competence(move.date)
    val origin = reference.competence(move.bill.due)
    return if (target == origin) emptyMap() else mapOf(target to -move.cents, origin to move.cents)
}
