package br.com.contasalfa.finance

import java.time.YearMonth

internal data class ScenarioReference(val capturedEpochDay: Long, val margins: Map<YearMonth, Long?>)
internal data class ScenarioChange(val month: YearMonth, val description: String, val deltaCents: Long)
internal data class FinancialScenario(
    val id: String,
    val name: String,
    val reference: ScenarioReference,
    val changes: List<ScenarioChange> = emptyList(),
)
internal data class ScenarioMonth(val month: YearMonth, val originalCents: Long?, val simulatedCents: Long?)

internal fun FinancialScenario.months(): List<ScenarioMonth> {
    val byMonth = changes.groupingBy { it.month }.fold(0L) { sum, change -> Math.addExact(sum, change.deltaCents) }
    return reference.margins.toSortedMap().map { (month, margin) ->
        ScenarioMonth(month, margin, margin?.let { Math.addExact(it, byMonth[month] ?: 0L) })
    }
}
