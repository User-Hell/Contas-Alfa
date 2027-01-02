package br.com.contasalfa.feature

import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.background
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import br.com.contasalfa.finance.parseSettlementMoney
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import br.com.contasalfa.app.incomeAccent
import br.com.contasalfa.finance.ProjectedBudgetMonth
import br.com.contasalfa.finance.ProjectionAssumption
import androidx.compose.material3.Switch
import androidx.compose.material3.LinearProgressIndicator
import br.com.contasalfa.finance.ShoppingProjection
import br.com.contasalfa.finance.formatMoney

@Composable
internal fun FinancialProjectionCard(projection: ShoppingProjection, horizonPage: Boolean = false) {
    val horizons = listOf(3, 6, 12)
    var selected by rememberSaveable { mutableIntStateOf(if (horizonPage) 1 else 0) }
    var showCompetences by rememberSaveable { mutableStateOf(true) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    var composition by rememberSaveable { mutableIntStateOf(0) }
    var commitmentMode by rememberSaveable { mutableIntStateOf(0) }

    var assumptionMonth by rememberSaveable { mutableStateOf<String?>(null) }
    var assumptionValues by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var editMonth by rememberSaveable { mutableStateOf<String?>(null) }
    val originals = projection.months(horizons[selected])

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AlfaSegments(horizons.map { "$it meses" }, selected) { index ->
            selected = index
            expanded = null
        }
        val changes = ProjectionAssumption.entries.mapNotNull { kind ->
            assumptionValues.getOrNull(kind.ordinal)?.let(::projectionMarginInput)?.let { kind to it }
        }.toMap()
        val periods = originals.map { original ->
            if (original.month.toString() == assumptionMonth) original.withAssumptions(changes) else original
        }
        if (horizonPage) {
            val margins = periods.mapNotNull { it.freeMarginCents }
            FinanceCard {
                PanelTitle("Resultado livre projetado (${periods.size}m)",br.com.contasalfa.app.ArcanumLineIcons.Trend)
                if (margins.isNotEmpty() && margins.size == periods.size) {
                    val sum = margins.sum()
                    Text(formatMoney(sum),color=if(sum<0L)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,style=MaterialTheme.typography.titleLarge)
                    Text("Média ${formatMoney(sum / margins.size)}/mês · Não equivale a saldo disponível",
                        style = MaterialTheme.typography.bodySmall)
                } else Text("Sem base para todo o período.")
            }
        } else FinanceCard { ProjectionHorizon(periods) }
        val active = periods.firstOrNull { it.month.toString() == expanded }
            ?: periods.firstOrNull { it.freeMarginCents != null }
        val editable = active ?: originals.firstOrNull { it.budget != null }
        if (editable?.budget != null) ArcanumActionRow("Premissas da projeção") { editMonth = editable.month.toString() }
        if (assumptionMonth != null && changes.isNotEmpty()) {
            Text("Hipóteses locais · ${monthLabel(java.time.YearMonth.parse(checkNotNull(assumptionMonth)))}",
                style = MaterialTheme.typography.bodySmall)
            ContextAction(onClick = { assumptionMonth = null; assumptionValues = arrayListOf() }) { Text("Restaurar base") }
        }
        ProjectionPanel("Trajetória prevista") {
            AlfaSegments(listOf("Resultado", "Composição"), composition) { composition = it }
            if (composition == 0) ProjectionMarginChart(periods, expanded) { expanded = it }
            else {
                ProjectionMonthChoices(periods, active) { expanded = it }
                ProjectionSankey(active)
            }
        }
        originals.firstOrNull { it.month.toString() == editMonth }?.let { original ->
            ProjectionAssumptionsSheet(original, if (assumptionMonth == editMonth) assumptionValues else emptyList(),
                onDismiss = { editMonth = null },
                onApply = { values ->
                    assumptionMonth = original.month.toString()
                    assumptionValues = ArrayList(values)
                    editMonth = null
                })
        }
        ProjectionCorridor(periods, active) { expanded = it }
        if (horizonPage) FinanceCard { ProjectionHorizon(periods) }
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
        ProjectionPanel("Parcelas por compromisso") {
            val timeline = projection.installmentTimeline(horizons[selected])
            var expandedRow by rememberSaveable { mutableIntStateOf(-1) }
            if (timeline.isEmpty()) Text("Nenhuma parcela individual no horizonte.")
            timeline.forEachIndexed { index, item ->
                Column(Modifier.fillMaxWidth().clickable { expandedRow = if (expandedRow == index) -1 else index }
                    .padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val shown = periods.mapNotNull { item.amounts[it.month] }
                    Text(item.name, style = MaterialTheme.typography.titleSmall)
                    Text(if (shown.distinct().size == 1) "${formatMoney(shown.first())}/mês" else "Parcelas com valores variáveis",
                        style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        periods.forEach { period ->
                            val colors = MaterialTheme.colorScheme
                            val tint = when {
                                period.month == item.lastMonth -> colors.onSurface
                                period.month in item.amounts -> colors.primary
                                else -> colors.surfaceContainerHighest
                            }
                            Box(Modifier.weight(1f).height(7.dp).background(tint))
                        }
                    }
                    Text("Última parcela na agenda · ${monthLabel(item.lastMonth)}",
                        style = MaterialTheme.typography.labelSmall)
                    if (expandedRow == index) {
                        periods.forEach { period ->
                            item.amounts[period.month]?.let { OverviewLine(monthLabel(period.month), "", formatMoney(it)) }
                        }
                        Text("Liberação desta parcela a partir de ${monthLabel(item.lastMonth.plusMonths(1))}.",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        ProjectionPanel("Comprometimento da renda") {
            AlfaSegments(listOf("Compromissos", "Plano completo"), commitmentMode) { commitmentMode = it }
            val ratios = periods.map { it.commitmentPercentage(fullPlan = commitmentMode == 1) }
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
        ProjectionSavingsPanel(projection, periods, active) { expanded = it }
        SectionCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Detalhamento por competência", Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium)
                androidx.compose.material3.OutlinedButton(onClick = { showCompetences = !showCompetences }) {
                    Text(if (showCompetences) "Ocultar" else "Mostrar")
                }
            }
            if (showCompetences) {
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
                            ContextAction(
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
    }
}

@Composable
private fun ProjectionHorizon(periods: List<ProjectedBudgetMonth>) {
    val colors = MaterialTheme.colorScheme
    val values = periods.map { it.freeMarginCents }
    val known = values.filterNotNull()
    val complete = periods.isNotEmpty() && known.size == periods.size
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Seu orçamento ao longo do tempo", style = MaterialTheme.typography.titleMedium)
        if (periods.isNotEmpty()) {
            Text("${monthLabel(periods.first().month)} a ${monthLabel(periods.last().month)}",
                style = MaterialTheme.typography.labelMedium)
        }
        if (complete) {
            val accumulated = known.runningFold(0L, Long::plus)
            Text("Margem livre acumulada", style = MaterialTheme.typography.labelLarge)
            Text(formatMoney(accumulated.last()), style = MaterialTheme.typography.headlineLarge,
                color = if (accumulated.last() < 0L) colors.error else colors.onSurface)
            FinanceCard {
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
                    drawPath(area, colors.onSurface.copy(alpha = 0.12f))
                    drawLine(colors.onSurface.copy(alpha = 0.32f), Offset(0f, zero), Offset(size.width, zero))
                    drawPath(line, colors.onSurface,
                        style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
                }
                HorizontalDivider()
                AmountLine("Média mensal",formatMoney(accumulated.last()/known.size))
                Text("${known.count { it < 0 }} meses deficitários", style = MaterialTheme.typography.bodySmall)
            }
        } else {
            Text("Margem acumulada indisponível. ${known.size} de ${periods.size} meses têm base de cálculo.")
        }
        Text("Estimativa do planejamento. Saldo disponível é apurado no mês em curso.",
            style = MaterialTheme.typography.bodySmall)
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
    Text("Margem livre prevista", style = MaterialTheme.typography.titleSmall)
    val hasLoss = margins.any { it != null && it < 0L }
    val hasGain = margins.any { it != null && it >= 0L }
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("margin-grid")) {
        val width = maxOf(48.dp, 38.dp * LocalDensity.current.fontScale)
        val count = ((maxWidth + 4.dp) / (width + 4.dp)).toInt().coerceAtLeast(1)
        val columns = (1..count.coerceAtMost(periods.size)).last { periods.size % it == 0 }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            periods.zip(margins).chunked(columns).forEach { group ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    group.forEach { (period, margin) ->
                        val id = period.month.toString()
                        val label = monthLabel(period.month)
                        val amount = margin?.let(::formatMoney) ?: "Sem dados"
                        val barHeight = (48 * kotlin.math.abs(margin?.toDouble() ?: 0.0) / scale).toFloat().dp
                        Column(
                            Modifier.weight(1f).testTag("margin-$id").clickable(enabled = margin != null) { onSelect(id) }.semantics {
                                contentDescription = "$label · $amount"
                                selected = id == selectedMonth
                            },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (hasGain) Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.BottomCenter) {
                                if (margin != null && margin >= 0L) {
                                    Box(Modifier.width(18.dp).height(if (margin == 0L) 2.dp else barHeight)
                                        .background(if (id == selectedMonth) colors.primary else positive))
                                }
                            }
                            HorizontalDivider(Modifier.fillMaxWidth())
                            if (hasLoss) Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.TopCenter) {
                                if (margin != null && margin < 0L) {
                                    Box(Modifier.width(18.dp).height(barHeight).background(colors.error))
                                }
                            }
                            Text(label.take(3), style = MaterialTheme.typography.labelSmall,
                                color = if (id == selectedMonth) colors.primary else colors.onSurfaceVariant)
                            if (margin == null) Text("—", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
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
    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        periods.forEach { period ->
            val colors = MaterialTheme.colorScheme
            val activeMonth = period.month == active?.month
            ContextAction(onClick = { onSelect(period.month.toString()) },
                colors = ButtonDefaults.textButtonColors(
                    containerColor = if (activeMonth) colors.primaryContainer else colors.surfaceContainerHigh,
                    contentColor = if (activeMonth) colors.onPrimaryContainer else colors.onSurface,
                ),
                modifier = Modifier.heightIn(min = 48.dp).semantics {
                    selected = period.month == active?.month
                    contentDescription = monthLabel(period.month)
                }) {
                    val crossesYear = periods.first().month.year != periods.last().month.year
                    val suffix = if (crossesYear) "/${period.month.year.toString().takeLast(2)}" else ""
                    Text(monthLabel(period.month).take(3) + suffix, style = MaterialTheme.typography.labelLarge)
                }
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
        ReadingNote("A composição proporcional só está disponível quando as fontes e os destinos fecham.")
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

@Composable
private fun ProjectionCorridor(
    periods: List<ProjectedBudgetMonth>,
    active: ProjectedBudgetMonth?,
    onSelect: (String) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var saving by rememberSaveable { mutableStateOf("0") }
    var reserve by rememberSaveable { mutableStateOf("0") }
    var draftSaving by rememberSaveable { mutableStateOf("") }
    var draftReserve by rememberSaveable { mutableStateOf("") }
    val scenarios = periods.map { it.scenarioMargins(projectionMarginInput(saving) ?: 0L,
        projectionMarginInput(reserve) ?: 0L) }
    val colors = MaterialTheme.colorScheme
    val economicalColor = incomeAccent()
    val prudentColor = colors.tertiary
    val plannedColor = colors.primary
    val names = listOf("Econômico", "Planejado", "Prudente")
    val inks = listOf(economicalColor, plannedColor, prudentColor)
    val lines = listOf(
        scenarios.map { it?.economical },
        scenarios.map { it?.planned },
        scenarios.map { it?.prudent },
    )
    val activeIndex = periods.indexOfFirst { it.month == active?.month }
    ProjectionPanel("Corredor de cenários") {
        androidx.compose.material3.FilledTonalButton(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            onClick = { open = !open }) { Text(if (open) "Recolher comparação" else "Comparar cenários") }
        if (open) {
            val samples = lines.flatten().filterNotNull()
            if (samples.isEmpty()) Text("Receita ou planejamento indisponível no horizonte.")
            else {
                val low = minOf(0L, samples.min()).toDouble()
                val high = maxOf(0L, samples.max()).toDouble()
                val select by androidx.compose.runtime.rememberUpdatedState(onSelect)
                Canvas(Modifier.fillMaxWidth().height(126.dp).pointerInput(periods) {
                    detectTapGestures { point ->
                        val index = kotlin.math.round(point.x / size.width * periods.lastIndex).toInt()
                            .coerceIn(periods.indices)
                        select(periods[index].month.toString())
                    }
                }) {
                    fun x(i: Int) = size.width * i / periods.lastIndex.coerceAtLeast(1)
                    fun y(cents: Long) = size.height * (.94f - .88f *
                        ((cents.toDouble() - low) / (high - low).coerceAtLeast(1.0)).toFloat())
                    drawLine(colors.outlineVariant, Offset(0f, y(0)), Offset(size.width, y(0)))
                    if (activeIndex >= 0) drawLine(colors.outline,
                        Offset(x(activeIndex), 0f), Offset(x(activeIndex), size.height))
                    for (i in 0 until periods.lastIndex) {
                        val top = lines[0][i]
                        val nextTop = lines[0][i + 1]
                        val bottom = lines[2][i]
                        val nextBottom = lines[2][i + 1]
                        if (top != null && nextTop != null && bottom != null && nextBottom != null) {
                            drawPath(Path().apply {
                                moveTo(x(i), y(top))
                                lineTo(x(i + 1), y(nextTop))
                                lineTo(x(i + 1), y(nextBottom))
                                lineTo(x(i), y(bottom))
                                close()
                            }, plannedColor.copy(alpha = .14f))
                        }
                    }
                    lines.forEachIndexed { series, values ->
                        values.zipWithNext().forEachIndexed { i, (first, last) ->
                            if (first != null && last != null) drawLine(inks[series],
                                Offset(x(i), y(first)), Offset(x(i + 1), y(last)), 2.dp.toPx())
                        }
                        values.getOrNull(activeIndex)?.let {
                            drawCircle(inks[series], 4.dp.toPx(), Offset(x(activeIndex), y(it)))
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().testTag("corridor-months")) {
                ProjectionMonthChoices(periods, active, onSelect)
            }
            active?.let {
                val top = lines.first().getOrNull(activeIndex)
                val bottom = lines.last().getOrNull(activeIndex)
                AmountLine("Distância entre cenários",
                    if (top != null && bottom != null) formatMoney(top - bottom) else "Sem base",
                    monthLabel(it.month), strong = true, ink = colors.primary)
            }
            names.forEachIndexed { i, name ->
                val values = lines[i]
                val amount = values.getOrNull(activeIndex)?.let(::formatMoney) ?: "Sem base"
                Row(Modifier.fillMaxWidth().testTag("corridor-line-$i").semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.padding(top = 6.dp).size(10.dp).background(inks[i], androidx.compose.foundation.shape.CircleShape))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(name, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                        Text(amount, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = if ((values.getOrNull(activeIndex) ?: 0L) < 0L) colors.error else colors.onSurface)
                        Text("${values.count { it != null && it < 0L }} em déficit · ${values.count { it == null }} sem base",
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
                HorizontalDivider()
            }
            ReadingNote("Economia mensal de até ${formatMoney(projectionMarginInput(saving) ?: 0L)} no cotidiano. " +
                "Imprevistos de ${formatMoney(projectionMarginInput(reserve) ?: 0L)} por mês.")
            ContextAction(modifier = Modifier.fillMaxWidth(), onClick = {
                draftSaving = saving
                draftReserve = reserve
                editing = true
            }) { Text("Ajustar margens do corredor") }
        }
    }
    if (editing) ArcanumSheet(
        onDismissRequest = { editing = false },
        title = { Text("Margens do corredor") },
        text = {
            val economy = projectionMarginInput(draftSaving)
            val risk = projectionMarginInput(draftReserve)
            if (economy != null && risk != null) active?.let { month ->
                month.scenarioMargins(economy, risk)?.let { trial ->
                    MovementPanel(monthLabel(month.month), br.com.contasalfa.app.ArcanumLineIcons.Trend,
                        listOf("Econômico" to (trial.economical?.let(::formatMoney) ?: "Sem base"), "Prudente" to formatMoney(trial.prudent)),
                        "Planejado" to formatMoney(trial.planned))
                }
            }
            FormLabel("Cenário favorável", br.com.contasalfa.app.ArcanumLineIcons.Trend)
            ProjectionInput(draftSaving, "Economia no cotidiano") { draftSaving = it }
            FormLabel("Cenário adverso", br.com.contasalfa.app.ArcanumLineIcons.Shield)
            ProjectionInput(draftReserve, "Imprevistos mensais") { draftReserve = it }
            ReadingNote("Estas margens valem apenas para a comparação. A economia respeita o valor planejado para o cotidiano.")
        },
        dismissButton = { ContextAction(onClick = { editing = false }) { Text("Cancelar") } },
        confirmButton = {
            SheetButton(enabled = projectionMarginInput(draftSaving) != null && projectionMarginInput(draftReserve) != null,
                onClick = { saving = draftSaving; reserve = draftReserve; editing = false }) { Text("Aplicar margens") }
        },
    )
}

@Composable
private fun ProjectionInput(value: String, label: String, change: (String) -> Unit) {
    val invalid = projectionMarginInput(value) == null && value.isNotBlank()
    OutlinedTextField(value, change, label = { Text(label) }, modifier = Modifier.fillMaxWidth(),
        prefix = { Text("R$") }, singleLine = true, isError = invalid,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
    if (value.isBlank()) ReadingNote("Digite um valor ou use zero.", warning = true)
    else if (invalid) ReadingNote("Informe zero ou um valor positivo.", warning = true)
}

private fun projectionMarginInput(input: String): Long? =
    if (input.trim() in setOf("0", "0,00")) 0L else parseSettlementMoney(input)?.takeIf { it >= 0L }

@Composable
private fun ProjectionAssumptionsSheet(
    original: ProjectedBudgetMonth,
    previous: List<String>,
    onDismiss: () -> Unit,
    onApply: (List<String>) -> Unit,
) {
    val fields = ProjectionAssumption.entries
    var inputs by rememberSaveable(original.month.toString()) {
        mutableStateOf(ArrayList(fields.map { previous.getOrNull(it.ordinal).orEmpty() }))
    }
    var enabled by rememberSaveable(original.month.toString()) {
        mutableStateOf(ArrayList(fields.map { previous.getOrNull(it.ordinal)?.isNotBlank() == true }))
    }
    val labels = listOf("Receitas", "Fixos", "Parcelas", "Gastos cotidianos", "Aportes")
    val sources = listOf("Cadastros da competência e recorrências", "Recorrências cadastradas",
        "Agenda de parcelas", "Limites planejados", "Planejamento de economia")
    ArcanumSheet(
        onDismissRequest = onDismiss,
        title = { Text("Premissas da projeção") },
        text = {
            val changes = fields.filter { enabled[it.ordinal] }.mapNotNull { field ->
                projectionMarginInput(inputs[field.ordinal])?.let { field to it }
            }.toMap()
            val complete = changes.size == enabled.count { it }
            val simulated = if (complete) original.withAssumptions(changes).freeMarginCents else null
            MovementPanel(monthLabel(original.month), br.com.contasalfa.app.ArcanumLineIcons.Trend,
                listOf("Margem original" to (original.freeMarginCents?.let(::formatMoney) ?: "Sem base")),
                "Margem simulada" to (simulated?.let(::formatMoney) ?: if (complete) "Sem base" else "Confira os valores"))
            fields.forEach { kind ->
                val index = kind.ordinal
                val amount = original.assumptionAmount(kind)
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .semantics { contentDescription = "Ajustar ${labels[index]}" }
                            .toggleable(enabled[index], role = Role.Switch) { value ->
                                enabled = ArrayList(enabled).apply { set(index, value) }
                            }, horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(labels[index], style = MaterialTheme.typography.titleSmall)
                                Text(sources[index], style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(amount?.let(::formatMoney) ?: "Base indisponível",
                                    style = MaterialTheme.typography.labelLarge)
                            }
                            Switch(enabled[index], null)
                        }
                        if (enabled[index]) ProjectionInput(inputs[index], "Valor hipotético") { value ->
                            inputs = ArrayList(inputs).apply { set(index, value) }
                        }
                    }
                }
            }
            ReadingNote("Aplicar altera só esta competência na projeção. Os registros reais e a agenda de parcelas permanecem intactos.")
        },
        dismissButton = { ContextAction(onClick = onDismiss) { Text("Cancelar") } },
        confirmButton = {
            SheetButton(enabled = fields.all { !enabled[it.ordinal] || projectionMarginInput(inputs[it.ordinal]) != null },
                onClick = { onApply(inputs.mapIndexed { index, value -> value.takeIf { enabled[index] }.orEmpty() }) }) {
                Text("Aplicar premissas")
            }
        },
    )
}

@Composable
private fun ProjectionSavingsPanel(
    projection: ShoppingProjection,
    periods: List<ProjectedBudgetMonth>,
    active: ProjectedBudgetMonth?,
    onSelect: (String) -> Unit,
) {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var goalsExtra by rememberSaveable { mutableStateOf("0") }
    var reserveExtra by rememberSaveable { mutableStateOf("0") }
    val rawExtra = if (mode == 0) goalsExtra else reserveExtra
    val extra = projectionMarginInput(rawExtra)
    val track = projection.savingsTrack(periods, emergency = mode == 1, extraCents = extra ?: 0L)
    val colors = MaterialTheme.colorScheme
    ProjectionPanel("Economia projetada") {
        AlfaSegments(listOf("Metas", "Reserva"), mode) { mode = it }
        if (track == null) {
            Text(if (mode == 0) "Nenhuma meta ativa." else "Nenhuma reserva configurada.")
        } else {
            val ink = incomeAccent()
            val values = listOf(track.starting) + track.points.map { it.balance }
            val ceiling = maxOf(1L, track.target, values.filterNotNull().max())
            Canvas(Modifier.fillMaxWidth().height(95.dp)) {
                fun y(cents: Long) = size.height * (.94f - .88f * (cents.toDouble() / ceiling).toFloat())
                val dash = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 4.dp.toPx()))
                val step = size.width / periods.size
                drawLine(colors.outline, Offset(0f, y(track.target)), Offset(size.width, y(track.target)),
                    pathEffect = dash)
                values.zipWithNext().forEachIndexed { index, (first, next) ->
                    if (first != null && next != null) {
                        drawLine(ink, Offset(index * step, y(first)), Offset((index + 1) * step, y(next)),
                            strokeWidth = 3.dp.toPx(), pathEffect = dash)
                        if (periods[index].month == active?.month) {
                            drawCircle(ink, 4.dp.toPx(), Offset((index + 1) * step, y(next)))
                        }
                    }
                }
            }
            ProjectionMonthChoices(periods, active, onSelect)
            OverviewLine("Saldo inicial", "", formatMoney(track.starting))
            OverviewLine("Objetivo", "", formatMoney(track.target))
            LinearProgressIndicator(progress = { track.progress(track.starting) }, modifier = Modifier.fillMaxWidth())
            val point = track.points.firstOrNull { it.month == active?.month } ?: track.points.first()
            val balance = point.balance
            if (balance != null) {
                OverviewLine("Saldo projetado", monthLabel(point.month), formatMoney(balance))
                LinearProgressIndicator(progress = { track.progress(balance) }, modifier = Modifier.fillMaxWidth(), color = ink)
            } else Text(if (point.fits == false) "Os aportes não cabem na margem da competência."
                else "Sem saldo projetado contínuo até esta competência.")
            OverviewLine("Aportes planejados nas contas", "", formatMoney(point.planned))
            OverviewLine("Aportes novos", "", formatMoney(point.additional))
            OutlinedTextField(rawExtra, { if (mode == 0) goalsExtra = it else reserveExtra = it },
                label = { Text("Aporte novo mensal") }, isError = extra == null, singleLine = true)
            Text("Os aportes das contas são testados contra a margem após o plano mensal. A projeção não movimenta dinheiro.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun ForecastRail(budget: br.com.contasalfa.finance.MonthlyBudget, simulate: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val labels = listOf("Saldo real", "Entradas pendentes", "Obrigações em aberto", "Saldo previsto")
    val tints = listOf(colors.primary, incomeAccent(), colors.error, colors.tertiary)
    val actual = budget.realBalanceCents
    val afterIncome = actual + budget.futureIncomeCents
    val forecast = budget.plannedBalanceCents
    val ends = listOf(actual, afterIncome, forecast, forecast)
    val amounts = listOf(actual, budget.futureIncomeCents, -budget.periodOpenObligationsCents, forecast)
    var stage by rememberSaveable { mutableIntStateOf(3) }
    val low = minOf(0L, ends.min()).toDouble()
    val scale = (maxOf(0L, ends.max()) - low).coerceAtLeast(1.0)
    fun x(value: Long) = (30f + 260f * ((value - low) / scale).toFloat()) / 320f
    FinanceCard {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("Da posição atual ao saldo previsto", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            androidx.compose.material3.FilledTonalButton(onClick = simulate) { Text("Simular") }
        }
        Box(Modifier.fillMaxWidth().height(158.dp)) {
            Canvas(Modifier.matchParentSize().pointerInput(ends) {
                detectTapGestures { tap ->
                    val mid = 89.dp.toPx()
                    val targets = listOf(
                        Offset(x(actual) * size.width, mid - 12.dp.toPx()),
                        Offset((x(actual) + x(afterIncome)) * size.width / 2, mid - 39.dp.toPx()),
                        Offset((x(afterIncome) + x(forecast)) * size.width / 2, mid + 37.dp.toPx()),
                        Offset(x(forecast) * size.width, mid + 14.dp.toPx())
                    )
                    stage = targets.indices.minBy { (targets[it] - tap).getDistance() }
                }
            }) {
                val y = 89.dp.toPx()
                val zero = size.width * x(0L)
                drawLine(colors.outlineVariant, Offset(size.width * .06f, y), Offset(size.width * .94f, y))
                drawLine(colors.outlineVariant, Offset(zero, 73.dp.toPx()), Offset(zero, 112.dp.toPx()))
                for (i in 1..2) {
                    val a = x(ends[i - 1]) * size.width
                    val b = x(ends[i]) * size.width
                    if (a == b) continue
                    val top = (if (i == 1) 10 else 163).dp.toPx()
                    val arc = Path().apply {
                        moveTo(a, y)
                        quadraticBezierTo((a + b) / 2, top, b, y)
                    }
                    drawPath(arc, tints[i], style = Stroke(if (i == stage) 3.dp.toPx() else 2.dp.toPx()))
                    val delta = Offset((b - a) / 2, y - top)
                    val arrow = delta * (9.dp.toPx() / delta.getDistance())
                    val base = Offset(b, y) - arrow
                    val wing = Offset(-arrow.y, arrow.x) * .45f
                    drawPath(Path().apply {
                        moveTo(b, y)
                        lineTo(base.x + wing.x, base.y + wing.y)
                        lineTo(base.x - wing.x, base.y - wing.y)
                        close()
                    }, tints[i])
                }
                for (i in listOf(0, 3)) {
                    val cx = x(ends[i]) * size.width
                    val dot = Offset(cx, (if (i == 0) 77 else 103).dp.toPx())
                    drawLine(tints[i], Offset(cx, y), dot, 1.5.dp.toPx())
                    drawCircle(tints[i], (if (i == stage) 6 else 4).dp.toPx(), dot)
                }
            }
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                Text("R$ 0", Modifier.padding(start = maxWidth * x(0L) - 12.dp, top = 113.dp),
                    style = MaterialTheme.typography.labelSmall)
            }
        }
        labels.chunked(2).forEachIndexed { row, pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEachIndexed { col, label ->
                    val index = row * 2 + col
                    Surface(onClick = { stage = index }, modifier = Modifier.semantics { selected = stage == index },
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = if (stage == index) colors.primary else colors.surfaceVariant) {
                        Text(label, Modifier.padding(horizontal = 9.dp, vertical = 7.dp), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        OverviewLine(labels[stage], "", formatMoney(amounts[stage]))
        if (stage in 1..2) OverviewLine("Saldo ao final da etapa", "", formatMoney(ends[stage]))
    }
}
