package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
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

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Projeção financeira", style = MaterialTheme.typography.titleLarge)
        FilterChipRow(horizons.map { "$it meses" }, setOf(selected), onSelect = {
            selected = it
            expanded = null
        })
        val periods = projection.months(horizons[selected])
        ProjectionHorizon(periods)
        Text("Trajetória prevista", style = MaterialTheme.typography.titleMedium)
        ProjectionMarginChart(periods, expanded) { expanded = it }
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
