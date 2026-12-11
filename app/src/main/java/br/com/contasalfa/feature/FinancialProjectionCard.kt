package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.background
import androidx.compose.material3.Surface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import br.com.contasalfa.app.incomeAccent
import br.com.contasalfa.finance.ProjectedBudgetMonth
import br.com.contasalfa.finance.ShoppingProjection
import br.com.contasalfa.finance.formatMoney

@Composable
internal fun FinancialProjectionCard(projection: ShoppingProjection) {
    val horizons = listOf(3, 6, 12)
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    var composition by rememberSaveable { mutableIntStateOf(0) }
    var commitmentMode by rememberSaveable { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Projeção financeira", style = MaterialTheme.typography.titleLarge)
        FilterChipRow(horizons.map { "$it meses" }, setOf(selected), onSelect = {
            selected = it
            expanded = null
        })
        val periods = projection.months(horizons[selected])
        ProjectionHorizon(periods)
        val active = periods.firstOrNull { it.month.toString() == expanded }
            ?: periods.firstOrNull { it.freeMarginCents != null }
        ProjectionPanel("Trajetória prevista") {
            AlfaSegments(listOf("Resultado", "Composição"), composition) { composition = it }
            if (composition == 0) ProjectionMarginChart(periods, expanded) { expanded = it }
            else {
                ProjectionMonthChoices(periods, active) { expanded = it }
                ProjectionSankey(active)
            }
        }
        ProjectionPanel("Liberação de compromissos") {
            val commitments = periods.map { it.budget?.plannedCommitmentsCents?.toDouble() }
            ProjectionSeries(commitments, periods.indexOfFirst { it.month == active?.month },
                stepped = true, reference = null)
            ProjectionMonthChoices(periods, active) { expanded = it }
            val selectedCommitment = active?.budget?.plannedCommitmentsCents
            if (active != null && selectedCommitment != null) {
                Text("${monthLabel(active.month)} · ${formatMoney(selectedCommitment)}")
            }
        }
        ProjectionPanel("Comprometimento da renda") {
            AlfaSegments(listOf("Compromissos", "Plano completo"), commitmentMode) { commitmentMode = it }
            val ratios = periods.map { period ->
                val income = period.incomeCents?.takeIf { it > 0 } ?: return@map null
                val budget = period.budget ?: return@map null
                val total = if (commitmentMode == 0) budget.plannedCommitmentsCents
                    else income - (period.freeMarginCents ?: return@map null)
                total.toDouble() / income * 100
            }
            val index = periods.indexOfFirst { it.month == active?.month }
            ProjectionSeries(ratios, index, stepped = false, reference = 100.0)
            ProjectionMonthChoices(periods, active) { expanded = it }
            val current = ratios.getOrNull(index)
            val last = ratios.lastOrNull()
            Text(current?.let { "${projectionPercentage(it)}% da renda prevista" }
                ?: "Percentual indisponível nesta competência")
            if (current != null && last != null) {
                Text("Até o fim do horizonte: ${projectionPercentage(last - current)} p.p.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        periods.forEach { period ->
            val id = period.month.toString()
            val open = expanded == id
            val source = when {
                period.evidence.explicit && period.evidence.recurring -> "Cadastros e recorrências"
                period.evidence.explicit -> "Cadastros do mês"
                period.evidence.recurring -> "Recorrências cadastradas"
                else -> "Sem dados de planejamento"
            }
            val margin = period.freeMarginCents
            val deficit = period.deficitCents ?: 0
            val amount = when {
                deficit > 0 -> "Déficit de ${formatMoney(deficit)}"
                margin != null -> formatMoney(margin)
                else -> "—"
            }
            Column {
                OverviewLine(monthLabel(period.month), source, amount, total = deficit > 0)
                if (period.budget != null) {
                    TextButton(
                        onClick = { expanded = if (open) null else id },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val month = monthLabel(period.month)
                        Text(if (open) "Ocultar detalhes de $month" else "Detalhes de $month")
                    }
                    if (open) ProjectionMonthDetails(period)
                }
            }
        }
    }
}

@Composable
private fun ProjectionHorizon(periods: List<ProjectedBudgetMonth>) {
    val colors = MaterialTheme.colorScheme
    val values = periods.map { it.freeMarginCents }
    val known = values.filterNotNull()
    val complete = periods.isNotEmpty() && known.size == periods.size
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Horizonte financeiro", style = MaterialTheme.typography.titleMedium)
            if (periods.isNotEmpty()) {
                Text("${monthLabel(periods.first().month)} a ${monthLabel(periods.last().month)}",
                    style = MaterialTheme.typography.labelMedium)
            }
            if (complete) {
                val accumulated = known.runningFold(0L, Long::plus)
                Text("Margem livre acumulada", style = MaterialTheme.typography.labelLarge)
                Text(formatMoney(accumulated.last()), style = MaterialTheme.typography.headlineSmall)
                Canvas(Modifier.fillMaxWidth().height(76.dp)) {
                    val low = accumulated.min().toDouble()
                    val range = (accumulated.max().toDouble() - low).coerceAtLeast(1.0)
                    fun y(value: Long) = size.height * (0.92f - 0.84f * ((value.toDouble() - low) / range).toFloat())
                    val points = accumulated.mapIndexed { index, value ->
                        Offset(size.width * index / accumulated.lastIndex, y(value))
                    }
                    val zero = y(0L)
                    val line = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        points.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    val area = Path().apply {
                        addPath(line)
                        lineTo(points.last().x, zero)
                        lineTo(points.first().x, zero)
                        close()
                    }
                    drawPath(area, colors.onPrimaryContainer.copy(alpha = 0.12f))
                    drawLine(colors.onPrimaryContainer.copy(alpha = 0.32f), Offset(0f, zero), Offset(size.width, zero))
                    drawPath(line, colors.onPrimaryContainer,
                        style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
                }
                Text("Média mensal: ${formatMoney(accumulated.last() / known.size)}")
                Text("${known.count { it < 0 }} meses deficitários", style = MaterialTheme.typography.bodySmall)
            } else {
                Text("Margem acumulada indisponível. ${known.size} de ${periods.size} meses têm base de cálculo.")
            }
            Text("Estimativa do planejamento. Saldo disponível é apurado no mês em curso.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ProjectionMarginChart(
    periods: List<ProjectedBudgetMonth>,
    selectedMonth: String?,
    onSelect: (String) -> Unit,
) {
    val margins = periods.map { period ->
        period.deficitCents?.takeIf { it > 0 }?.let { -it } ?: period.freeMarginCents
    }
    if (margins.all { it == null }) {
        Text("Sem dados de planejamento para o horizonte selecionado.")
        return
    }

    val colors = MaterialTheme.colorScheme
    val positive = incomeAccent()
    val scale = margins.filterNotNull().maxOf { kotlin.math.abs(it.toDouble()) }.coerceAtLeast(1.0)
    Text("Margem livre prevista", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        periods.zip(margins).forEach { (period, margin) ->
            val id = period.month.toString()
            val label = monthLabel(period.month)
            val amount = margin?.let(::formatMoney) ?: "Sem dados"
            val barHeight = (48 * kotlin.math.abs(margin?.toDouble() ?: 0.0) / scale).toFloat().dp
            Column(
                Modifier.width(52.dp).clickable(enabled = margin != null) { onSelect(id) }.semantics {
                    contentDescription = "$label · $amount"
                    selected = id == selectedMonth
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.BottomCenter) {
                    if (margin != null && margin >= 0L) {
                        Box(Modifier.width(18.dp).height(if (margin == 0L) 2.dp else barHeight)
                            .background(if (id == selectedMonth) colors.primary else positive))
                    }
                }
                HorizontalDivider(Modifier.fillMaxWidth())
                Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.TopCenter) {
                    if (margin != null && margin < 0L) {
                        Box(Modifier.width(18.dp).height(barHeight).background(colors.error))
                    }
                }
                Text(label.take(3), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    val index = periods.indexOfFirst { it.month.toString() == selectedMonth }
    if (index >= 0) OverviewLine(monthLabel(periods[index].month), "", margins[index]?.let(::formatMoney) ?: "Sem dados")
}

@Composable
private fun ProjectionMonthDetails(period: ProjectedBudgetMonth) {
    val budget = period.budget ?: return
    OverviewLine("Entradas previstas", "", period.incomeCents?.let(::formatMoney) ?: "Sem dados")
    OverviewLine("Fixos", "", formatMoney(budget.plannedFixedCents))
    OverviewLine("Parcelas existentes", "", formatMoney(period.installmentCents))
    OverviewLine("Demais obrigações", "", formatMoney(period.otherObligationsCents ?: 0))
    OverviewLine("Meta de economia", "", formatMoney(budget.plannedSavingsCents))
    OverviewLine("Limites planejados", "", budget.plannedEverydayLimitCents?.let(::formatMoney) ?: "Sem limite")
    OverviewLine("Margem livre", "", period.freeMarginCents?.let(::formatMoney) ?: "Sem dados", total = true)
    period.deficitCents?.takeIf { it > 0 }?.let {
        Text("Déficit de ${formatMoney(it)}", color = MaterialTheme.colorScheme.error)
    }
    period.evidence.installmentsEnding.distinct().forEach {
        Text("Última parcela de $it", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ProjectionPanel(title: String, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ProjectionMonthChoices(
    periods: List<ProjectedBudgetMonth>,
    active: ProjectedBudgetMonth?,
    onSelect: (String) -> Unit,
) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        periods.forEach { period ->
            TextButton(onClick = { onSelect(period.month.toString()) },
                modifier = Modifier.semantics {
                    selected = period.month == active?.month
                    contentDescription = monthLabel(period.month)
                }) { Text(monthLabel(period.month).take(3)) }
        }
    }
}

private fun projectionPercentage(value: Double): String =
    "%.1f".format(java.util.Locale.forLanguageTag("pt-BR"), value)

@Composable
private fun ProjectionSeries(values: List<Double?>, selectedIndex: Int, stepped: Boolean, reference: Double?) {
    val known = values.filterNotNull()
    if (known.isEmpty()) {
        Text("Sem dados de planejamento para o horizonte selecionado.")
        return
    }
    val colors = MaterialTheme.colorScheme
    val tint = if (stepped) incomeAccent() else colors.primary
    val upper = maxOf(1.0, known.max(), reference ?: 0.0)
    val lower = minOf(0.0, known.min())
    Canvas(Modifier.fillMaxWidth().height(84.dp)) {
        fun y(value: Double) = size.height * (.92f - .84f * ((value - lower) / (upper - lower)).toFloat())
        if (reference != null) drawLine(colors.error, Offset(0f, y(reference)), Offset(size.width, y(reference)),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
        val step = size.width / values.size
        val points = values.mapIndexed { index, value -> value?.let { Offset(step * (index + .5f), y(it)) } }
        points.zipWithNext().forEach { (start, end) ->
            if (start != null && end != null) {
                if (stepped) {
                    val corner = Offset(end.x, start.y)
                    drawLine(tint, start, corner, 3.dp.toPx(), StrokeCap.Round)
                    drawLine(tint, corner, end, 3.dp.toPx(), StrokeCap.Round)
                } else {
                    val area = Path().apply {
                        moveTo(start.x, y(0.0))
                        lineTo(start.x, start.y)
                        lineTo(end.x, end.y)
                        lineTo(end.x, y(0.0))
                        close()
                    }
                    drawPath(area, tint.copy(alpha = .14f))
                    drawLine(tint, start, end, 2.dp.toPx(), StrokeCap.Round)
                }
            }
        }
        points.forEachIndexed { index, point ->
            if (point != null) drawCircle(if (index == selectedIndex) colors.onSurface else tint,
                if (index == selectedIndex) 5.dp.toPx() else 2.dp.toPx(), point)
        }
    }
    if (reference != null) Text("Referência · 100%", style = MaterialTheme.typography.labelSmall)
}

private data class ProjectionFlow(val title: String, val cents: Long, val color: Color)

@Composable
private fun ProjectionSankey(period: ProjectedBudgetMonth?) {
    val budget = period?.budget
    val income = period?.incomeCents
    val margin = period?.freeMarginCents
    if (period == null || budget == null || income == null || margin == null) {
        Text("Composição indisponível sem receita e planejamento na competência.")
        return
    }
    val colors = MaterialTheme.colorScheme
    val positive = incomeAccent()
    val deficit = period.deficitCents ?: 0L
    val supplied = income + deficit
    val flows = listOf(
        ProjectionFlow("Fixos", budget.plannedFixedCents, colors.primary),
        ProjectionFlow("Cartões e parcelas", period.installmentCents, colors.secondary),
        ProjectionFlow("Demais obrigações", period.otherObligationsCents ?: 0L, colors.outline),
        ProjectionFlow("Cotidiano", budget.plannedEverydayLimitCents ?: 0L, colors.tertiary),
        ProjectionFlow("Aportes", budget.plannedSavingsCents, colors.error),
        ProjectionFlow("Margem livre", margin.coerceAtLeast(0), positive),
    ).filter { it.cents > 0 }
    if (supplied <= 0 || income < 0 || flows.sumOf { it.cents } != supplied) {
        Text("A composição proporcional só está disponível quando as fontes e os destinos fecham.")
        ProjectionMonthDetails(period)
        return
    }
    var activeFlow by rememberSaveable(period.month.toString()) { mutableStateOf<String?>(null) }
    Text("Composição (Sankey)", style = MaterialTheme.typography.titleSmall)
    Text("Receita prevista · ${formatMoney(income)}", style = MaterialTheme.typography.labelMedium, color = positive)
    if (deficit > 0L) Text("Déficit sem cobertura · ${formatMoney(deficit)}",
        style = MaterialTheme.typography.labelMedium, color = colors.error)
    Canvas(Modifier.fillMaxWidth().height(136.dp)) {
        val gap = 4.dp.toPx()
        val unit = (size.height - gap * (flows.size - 1)) / supplied.toDouble()
        val startX = 8.dp.toPx()
        val endX = size.width - startX
        var cumulative = 0L
        flows.forEachIndexed { index, flow ->
            val top = (cumulative * unit).toFloat()
            val bottom = ((cumulative + flow.cents) * unit).toFloat()
            val shift = index * gap
            val ribbon = Path().apply {
                moveTo(startX, top)
                cubicTo(size.width * .44f, top, size.width * .56f, top + shift, endX, top + shift)
                lineTo(endX, bottom + shift)
                cubicTo(size.width * .56f, bottom + shift, size.width * .44f, bottom, startX, bottom)
                close()
            }
            val alpha = if (activeFlow == null || activeFlow == flow.title) .72f else .22f
            drawPath(ribbon, flow.color.copy(alpha = alpha))
            drawLine(flow.color.copy(alpha = alpha), Offset(endX, top + shift), Offset(endX, bottom + shift), 7.dp.toPx())
            cumulative += flow.cents
        }
        val incomeHeight = (income * unit).toFloat()
        val sourceHeight = (supplied * unit).toFloat()
        if (incomeHeight > 0f) drawLine(positive, Offset(startX / 2, 0f),
            Offset(startX / 2, incomeHeight), startX)
        if (sourceHeight > incomeHeight) drawLine(colors.error, Offset(startX / 2, incomeHeight),
            Offset(startX / 2, sourceHeight), startX)
    }
    flows.forEach { flow ->
        Row(Modifier.fillMaxWidth().clickable { activeFlow = flow.title.takeUnless { it == activeFlow } }
            .semantics { selected = activeFlow == flow.title }.padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(flow.color))
            Text(flow.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(formatMoney(flow.cents), style = MaterialTheme.typography.labelLarge)
        }
        if (activeFlow == flow.title && income > 0L) Text(
            "${projectionPercentage(flow.cents.toDouble() / income * 100)}% da receita prevista",
            style = MaterialTheme.typography.bodySmall,
        )
    }
    Surface(Modifier.fillMaxWidth(), color = if (deficit > 0L) colors.errorContainer else colors.tertiaryContainer,
        shape = MaterialTheme.shapes.medium) {
        Text(if (deficit > 0L) "Déficit · ${formatMoney(deficit)}" else "Margem · ${formatMoney(margin)}",
            Modifier.padding(10.dp), style = MaterialTheme.typography.labelLarge)
    }
}
