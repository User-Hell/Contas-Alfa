package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import br.com.contasalfa.finance.FinancialScenario
import br.com.contasalfa.finance.ScenarioMonth
import br.com.contasalfa.finance.contributions
import br.com.contasalfa.finance.impactCents
import br.com.contasalfa.finance.scenarioPressure
import kotlin.math.roundToInt
import br.com.contasalfa.finance.accumulatedScenarioMargins
import br.com.contasalfa.finance.formatMoney

@Composable
internal fun ScenarioImpactChart(
    scenario: FinancialScenario,
    months: List<ScenarioMonth>,
    comparedWith: FinancialScenario? = null,
    thirdScenario: FinancialScenario? = null,
    thirdMonths: List<ScenarioMonth> = emptyList(),
) {
    if (months.isEmpty()) return
    var accumulated by rememberSaveable(scenario.id, comparedWith?.id) { mutableStateOf(false) }
    var selectedMonth by rememberSaveable(scenario.id, comparedWith?.id) { mutableStateOf(months.first().month.toString()) }
    val values = remember(months, accumulated) {
        if (accumulated) months.accumulatedScenarioMargins() else months
    }
    AlfaSegments(listOf("Mensal", "Acumulado"), if (accumulated) 1 else 0) {
        accumulated = it == 1
    }
    if (accumulated) {
        Text("Soma das margens desde o início. Uma referência ausente interrompe a série acumulada.",
            style = MaterialTheme.typography.bodySmall)
    }
    val selectedIndex = values.indexOfFirst { it.month.toString() == selectedMonth }.coerceAtLeast(0)
    val selection = values[selectedIndex]
    val thirdValues = remember(thirdMonths, accumulated) {
        if (accumulated) thirdMonths.accumulatedScenarioMargins() else thirdMonths
    }
    val colors = MaterialTheme.colorScheme
    val samples = values.flatMap { listOfNotNull(it.originalCents, it.simulatedCents) } + thirdValues.mapNotNull { it.simulatedCents }
    if (samples.isNotEmpty()) {
        val firstName = comparedWith?.let { scenario.name } ?: "Original"
        val secondName = comparedWith?.name ?: "Simulado"
        val legend = "$firstName · tracejada / $secondName · contínua" +
            (thirdScenario?.let { " / ${it.name} · pontilhada" } ?: "")
        Text(legend,
            style = MaterialTheme.typography.bodySmall)
        val lower = minOf(0.0, samples.min().toDouble())
        val upper = maxOf(0.0, samples.max().toDouble())
        Canvas(
            Modifier.fillMaxWidth().height(136.dp).pointerInput(values) {
                detectTapGestures { point ->
                    val pad = 6.dp.toPx()
                    val width = (size.width - 2 * pad).coerceAtLeast(1f)
                    val index = (((point.x - pad) / width) * values.lastIndex).roundToInt().coerceIn(0, values.lastIndex)
                    selectedMonth = values[index].month.toString()
                }
            },
        ) {
            val pad = 6.dp.toPx()
            val span = (upper - lower).coerceAtLeast(1.0)
            fun point(index: Int, cents: Long): Offset {
                val x = if (values.size == 1) size.width / 2
                    else pad + (size.width - 2 * pad) * index / values.lastIndex
                val y = pad + (size.height - 2 * pad) * ((upper - cents.toDouble()) / span).toFloat()
                return Offset(x, y)
            }
            val zeroY = point(0, 0L).y
            drawLine(colors.outlineVariant, Offset(0f, zeroY), Offset(size.width, zeroY))
            val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
            val original = values.mapIndexed { index, month -> month.originalCents?.let { point(index, it) } }
            val simulated = values.mapIndexed { index, month -> month.simulatedCents?.let { point(index, it) } }
            val third = thirdValues.mapIndexed { index, month -> month.simulatedCents?.let { point(index, it) } }
            val markerX = point(selectedIndex, 0L).x
            drawLine(colors.outline, Offset(markerX, pad), Offset(markerX, size.height - pad))
            for (index in 0 until values.lastIndex) {
                val visible = listOf(original, simulated) + if (thirdScenario == null) emptyList() else listOf(third)
                val segments = visible.mapNotNull { series ->
                    val start = series.getOrNull(index) ?: return@mapNotNull null
                    val end = series.getOrNull(index + 1) ?: return@mapNotNull null
                    start to end
                }
                if (segments.size != visible.size) continue
                val steps = mutableSetOf(0f, 1f)
                segments.forEachIndexed { i, (start, end) ->
                    segments.drop(i + 1).forEach { (otherStart, otherEnd) ->
                        val startGap = start.y - otherStart.y
                        val gapChange = end.y - otherEnd.y - startGap
                        if (gapChange != 0f) (-startGap / gapChange).takeIf { it > 0f && it < 1f }?.let(steps::add)
                    }
                }
                val xStart = segments.first().first.x
                val xEnd = segments.first().second.x
                val envelope = steps.sorted().map { fraction ->
                    val heights = segments.map { (a, b) -> a.y + (b.y - a.y) * fraction }
                    Triple(xStart + (xEnd - xStart) * fraction, heights.min(), heights.max())
                }
                drawPath(Path().apply {
                    val first = envelope.first()
                    moveTo(first.first, first.second)
                    envelope.drop(1).forEach { (x, high, _) -> lineTo(x, high) }
                    envelope.asReversed().forEach { (x, _, low) -> lineTo(x, low) }
                    close()
                }, colors.primary.copy(alpha = .14f))
            }
            original.zipWithNext().forEach { (start, end) ->
                if (start != null && end != null) drawLine(colors.secondary, start, end, 2.dp.toPx(), pathEffect = dash)
            }
            simulated.zipWithNext().forEach { (start, end) ->
                if (start != null && end != null) drawLine(colors.primary, start, end, 2.dp.toPx())
            }
            val dots = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx()))
            third.zipWithNext().forEach { (start, end) ->
                if (start != null && end != null) drawLine(colors.tertiary, start, end, 2.dp.toPx(), pathEffect = dots)
            }
            third.filterNotNull().forEach { drawCircle(colors.tertiary, 2.dp.toPx(), it) }
            original.filterNotNull().forEach { drawCircle(colors.secondary, 3.dp.toPx(), it) }
            simulated.filterNotNull().forEach { drawCircle(colors.primary, 2.dp.toPx(), it) }
        }
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        values.forEachIndexed { index, month ->
            FilterChip(index == selectedIndex, { selectedMonth = month.month.toString() }, { Text(monthLabel(month.month)) })
        }
    }
    OverviewLine(comparedWith?.let { scenario.name } ?: "Margem original", "", selection.originalCents?.let(::formatMoney) ?: "Sem referência")
    OverviewLine(comparedWith?.name ?: "Margem simulada", "", selection.simulatedCents?.let(::formatMoney) ?: "Sem referência")
    if (thirdScenario != null) OverviewLine(thirdScenario.name, "",
        thirdValues.getOrNull(selectedIndex)?.simulatedCents?.let(::formatMoney) ?: "Sem referência")
    val impact = selection.impactCents()
    OverviewLine(if (accumulated) "Diferença acumulada" else "Diferença no mês", "",
        impact?.let(::signedScenarioMoney) ?: "Indisponível")
    if (impact != null && comparedWith == null) {
        val period = if (accumulated) values.take(selectedIndex + 1).map { it.month } else listOf(selection.month)
        val contributions = remember(scenario, period) {
            try { scenario.contributions(period) } catch (_: ArithmeticException) { null }
        }
        if (contributions == null) Text("Contribuições fora da faixa de cálculo.")
        else contributions.forEach { item -> OverviewLine(item.description, "", signedScenarioMoney(item.cents)) }
    }
}

@Composable
internal fun ScenarioBudgetPressure(months: List<ScenarioMonth>) {
    val pressure = remember(months) { months.scenarioPressure() }
    SectionCard {
        Text("Pressão sobre o orçamento", style = MaterialTheme.typography.titleMedium)
        if (pressure.lowest == null) Text("Margem simulada indisponível no horizonte.")
        else {
            OverviewLine("Meses em déficit", "", pressure.deficitMonths.toString())
            OverviewLine("Menor margem", monthLabel(pressure.lowest.month), formatMoney(checkNotNull(pressure.lowest.simulatedCents)))
        }
        if (pressure.missingMonths > 0) {
            Text("${pressure.missingMonths} mês(es) sem referência", style = MaterialTheme.typography.bodySmall)
        }
        val colors = MaterialTheme.colorScheme
        months.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { month ->
                    val cents = month.simulatedCents
                    val container = when {
                        cents == null -> colors.surfaceContainerLow
                        cents < 0L -> colors.errorContainer
                        cents > 0L -> colors.tertiaryContainer
                        else -> colors.surfaceContainerHigh
                    }
                    Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.medium, color = container) {
                        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Text(monthLabel(month.month), style = MaterialTheme.typography.labelSmall)
                            Text(cents?.let(::formatMoney) ?: "Sem referência",
                                style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                if (row.size == 1) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            }
        }
    }
}

private fun signedScenarioMoney(cents: Long) = (if (cents > 0L) "+" else "") + formatMoney(cents)
