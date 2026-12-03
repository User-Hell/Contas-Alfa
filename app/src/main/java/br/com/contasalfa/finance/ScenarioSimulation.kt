package br.com.contasalfa.finance

import java.time.YearMonth

internal data class ScenarioReference(val capturedEpochDay: Long, val margins: Map<YearMonth, Long?>)
internal data class ScenarioChange(
    val month: YearMonth,
    val description: String,
    val deltaCents: Long,
    val lastMonth: YearMonth? = month,
    val enabled: Boolean = true,
) {
    init {
        require(lastMonth == null || lastMonth >= month)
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
    return reference.margins.toSortedMap().map { (month, margin) ->
        val simulated = margin?.let { original ->
            val delta = changes.asSequence()
                .filter { it.appliesTo(month) }
                .fold(0L) { sum, change -> Math.addExact(sum, change.deltaCents) }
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
    if (reference.margins != other.reference.margins) return null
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
