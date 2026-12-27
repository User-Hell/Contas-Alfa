package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import br.com.contasalfa.app.incomeAccent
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
    var details by rememberSaveable(scenario.id) { mutableStateOf(false) }
    if (!accumulated && comparedWith == null && thirdScenario == null) {
        PanelAction(onClick = { details = !details }) {
            Text(if (details) "Ver trajetória" else "Detalhar impacto mensal")
        }
    }
    if (details && !accumulated && comparedWith == null && thirdScenario == null) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            values.forEachIndexed { index, month ->
                FilterChip(index == selectedIndex, { selectedMonth = month.month.toString() }, { Text(monthLabel(month.month)) })
            }
        }
        val contributions = remember(scenario, selection.month) {
            try { scenario.contributions(listOf(selection.month)) } catch (_: ArithmeticException) { null }
        }
        ScenarioMonthBreakdown(selection.month, selection.originalCents, selection.simulatedCents,
            selection.impactCents(), contributions?.map { it.description to it.cents })
        return
    }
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
    val impact = selection.impactCents()
    OverviewLine(if (accumulated) "Diferença acumulada" else "Diferença no mês", "",
        impact?.let(::signedScenarioMoney) ?: "Indisponível")
    OverviewLine(comparedWith?.let { scenario.name } ?: "Margem original", "", selection.originalCents?.let(::formatMoney) ?: "Sem referência")
    OverviewLine(comparedWith?.name ?: "Margem simulada", "", selection.simulatedCents?.let(::formatMoney) ?: "Sem referência")
    if (thirdScenario != null) OverviewLine(thirdScenario.name, "",
        thirdValues.getOrNull(selectedIndex)?.simulatedCents?.let(::formatMoney) ?: "Sem referência")
    if (impact != null && comparedWith == null) {
        val period = if (accumulated) values.take(selectedIndex + 1).map { it.month } else listOf(selection.month)
        val contributions = remember(scenario, period) {
            try { scenario.contributions(period) } catch (_: ArithmeticException) { null }
        }
        if (contributions == null) Text("Contribuições fora da faixa de cálculo.")
        else contributions.forEach { item -> OverviewLine(item.description, "", signedScenarioMoney(item.cents)) }
    }
}

private data class MarginStep(val label: String, val from: Long, val to: Long, val color: Color)

@Composable
private fun ScenarioMonthBreakdown(
    month: java.time.YearMonth,
    original: Long?,
    simulated: Long?,
    impact: Long?,
    contributions: List<Pair<String, Long>>?,
) {
    if (original == null || simulated == null) {
        Text("Margem indisponível para ${monthLabel(month)}.", style = MaterialTheme.typography.bodyMedium)
        return
    }
    val colors = MaterialTheme.colorScheme
    val positive = incomeAccent()
    val finalColor = if (simulated < 0) colors.error else colors.onSurface
    var showValues by rememberSaveable { mutableStateOf(false) }
    val changes = contributions.orEmpty().filter { it.second != 0L }
    val totals = try {
        changes.runningFold(original) { balance, (_, cents) -> Math.addExact(balance, cents) }
    } catch (_: ArithmeticException) { emptyList() }
    val reconciled = contributions != null && totals.lastOrNull() == simulated
    val effects = if (reconciled) changes else listOfNotNull(impact?.let { "Impacto líquido" to it })
    val steps = buildList {
        add(MarginStep("Base", 0, original, colors.onSurfaceVariant))
        if (reconciled) {
            effects.forEachIndexed { index, (label, cents) ->
                add(MarginStep(label, totals[index], totals[index + 1], if (cents < 0L) colors.error else positive))
            }
        } else {
            add(MarginStep("Impacto líquido", original, simulated, if (simulated < original) colors.error else positive))
        }
        add(MarginStep("Final", 0, simulated, finalColor))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Margem simulada", style = MaterialTheme.typography.labelMedium)
            Text(formatMoney(simulated), style = MaterialTheme.typography.headlineSmall, color = finalColor)
        }
        Column {
            Text("Impacto no mês", style = MaterialTheme.typography.labelMedium)
            Text(impact?.let(::signedScenarioMoney) ?: "Indisponível",
                style = MaterialTheme.typography.titleMedium)
        }
    }
    val low = minOf(0L, steps.minOf { minOf(it.from, it.to) }).toDouble()
    val high = maxOf(0L, steps.maxOf { maxOf(it.from, it.to) }).toDouble()
    val chartWidth = maxOf(256, steps.size * 60).dp
    Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Canvas(Modifier.size(chartWidth, 148.dp)) {
            val padding = 8.dp.toPx()
            val slot = size.width / steps.size
            val bar = slot * .54f
            fun y(cents: Long) = padding + (size.height - 2 * padding) *
                ((high - cents.toDouble()) / (high - low).coerceAtLeast(1.0)).toFloat()
            drawLine(colors.outlineVariant, Offset(0f, y(0)), Offset(size.width, y(0)))
            steps.forEachIndexed { index, step ->
                val x = (index + .5f) * slot
                val from = y(step.from)
                val to = y(step.to)
                val connector = index < steps.lastIndex
                if (connector) drawLine(colors.outline, Offset(x + bar / 2, to), Offset(x + slot - bar / 2, to),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
                drawRect(step.color, Offset(x - bar / 2, minOf(from, to)),
                    androidx.compose.ui.geometry.Size(bar, kotlin.math.abs(from - to).coerceAtLeast(2.dp.toPx())))
            }
        }
        Row(Modifier.size(chartWidth, 32.dp)) {
            steps.forEach { step ->
                Text(step.label, Modifier.weight(1f).padding(horizontal = 3.dp),
                    style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }

    TextButton(onClick = { showValues = !showValues }) {
        Text(if (showValues) "Ocultar valores do mês" else "Ver valores do mês")
    }
    if (showValues) {
        Surface(shape = MaterialTheme.shapes.medium, color = colors.surfaceContainerLow) {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text("Componente", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                    Text("Valor", style = MaterialTheme.typography.labelMedium)
                }
                HorizontalDivider(color = colors.outlineVariant)
                MarginValueRow("Margem de referência", formatMoney(original), colors.onSurface)
                effects.forEach { (label, cents) ->
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = colors.outlineVariant)
                    MarginValueRow(label, signedScenarioMoney(cents), if (cents < 0L) colors.error else positive)
                }
                Surface(color = colors.surfaceContainerHigh) {
                    MarginValueRow("Margem final", formatMoney(simulated), finalColor, total = true)
                }
            }
        }
    }
}

@Composable
private fun MarginValueRow(label: String, amount: String, color: Color, total: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (total) FontWeight.SemiBold else FontWeight.Normal)
        Text(amount, color = color,
            style = if (total) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold)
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
