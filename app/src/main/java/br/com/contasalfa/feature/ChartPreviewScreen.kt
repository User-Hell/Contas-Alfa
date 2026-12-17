package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.MonthlyLedger
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.FinancialMonth
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.formatMoney

private enum class PreviewFamily(val label: String) {
    CASCADE("Cascata"), LINE("Linhas"), COLUMN("Colunas"), RING("Anéis"),
    DIVERGING("Divergentes"), HEAT("Mapa de calor");
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChartPreviewScreen(ledger: MonthlyLedger?, back: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf(PreviewFamily.CASCADE.name) }
    val family = PreviewFamily.valueOf(selected)
    val today = br.com.contasalfa.DemoEnvironment.today()
    FinanceScreen(title = "Gráficos e indicadores") {
        OutlinedButton(onClick = back) { Text("Voltar") }
        FinanceCard {
            Text("Prévia da competência", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PreviewFamily.entries.forEach { option ->
                    FilterChip(family == option, { selected = option.name }, { Text(option.label) })
                }
            }
            Text(family.label, style = MaterialTheme.typography.titleSmall)
            if (ledger == null) {
                Text("Carregando dados da competência…")
            } else {
                val amounts = remember(ledger, today, family) {
                    val budget = calculateMonthlyBudget(ledger.summary, today)
                    val period = FinancialMonth(ledger.summary.month, ledger.summary.financialMonthStartDay)
                    val days = ledger.transactions.groupBy { it.dateEpochDay }
                    val movement = generateSequence(period.start) { it.plusDays(1) }
                        .takeWhile { it < period.endExclusive }
                        .map { day ->
                            day.dayOfMonth.toString() to days[day.toEpochDay()].orEmpty().sumOf {
                                if (it.type == TransactionType.INCOME) it.amountCents else -it.amountCents
                            }
                        }.toList()
                    when (family) {
                        PreviewFamily.CASCADE -> listOf("Saldo real" to budget.realBalanceCents,
                            "Após entradas pendentes" to budget.realBalanceCents + budget.futureIncomeCents,
                            "Saldo previsto" to budget.plannedBalanceCents)
                        PreviewFamily.DIVERGING -> listOf("A receber" to budget.futureIncomeCents,
                            "A pagar na competência" to -budget.periodOpenObligationsCents)
                        PreviewFamily.LINE -> {
                            var total = 0L
                            movement.map { (day, value) -> total += value; "Dia $day" to total }
                        }
                        PreviewFamily.HEAT -> movement
                        else -> ledger.transactions.filter { it.type == TransactionType.EXPENSE && it.amountCents > 0 }
                            .groupBy { it.category.ifBlank { "Sem categoria" } }
                            .map { (name, items) -> name to items.sumOf { it.amountCents } }
                            .sortedByDescending { it.second }
                    }
                }
                if (amounts.isEmpty()) {
                    Text("Sem movimentações neste recorte.")
                } else if (family == PreviewFamily.HEAT) {
                    val max = amounts.maxOf { kotlin.math.abs(it.second.toDouble()) }.coerceAtLeast(1.0)
                    val colors = MaterialTheme.colorScheme
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        amounts.forEach { (day, value) ->
                            val alpha = (.12 + .58 * kotlin.math.abs(value.toDouble()) / max).toFloat()
                            Text(day, Modifier.background(colors.primary.copy(alpha = alpha), RoundedCornerShape(6.dp))
                                .semantics { contentDescription = "Dia $day, ${formatMoney(value)}" }.padding(9.dp))
                        }
                    }
                } else {
                    IndicatorPreview(family, amounts)
                    amounts.forEach { (label, amount) -> OverviewLine(label, "", formatMoney(amount)) }
                }
            }
        }
    }
}

@Composable
private fun IndicatorPreview(family: PreviewFamily, amounts: List<Pair<String, Long>>) {
    val colors = MaterialTheme.colorScheme
    val palette = listOf(colors.primary, colors.tertiary, colors.secondary, colors.error, colors.outline)
    Canvas(Modifier.fillMaxWidth().height(136.dp).semantics { contentDescription = family.label }) {
        val values = amounts.map { it.second.toDouble() }
        val low = minOf(0.0, values.min())
        val high = maxOf(1.0, values.max())
        val pad = 10.dp.toPx()
        val width = size.width - 2 * pad
        val height = size.height - 2 * pad
        fun y(v: Double) = pad + height * (1 - (v - low) / (high - low)).toFloat()
        when (family) {
            PreviewFamily.RING -> {
                val total = values.sum()
                val diameter = minOf(width, height)
                val origin = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
                var start = -90f
                values.forEachIndexed { index, value ->
                    val sweep = (360 * value / total).toFloat()
                    drawArc(palette[index % palette.size], start, sweep, false, origin, Size(diameter, diameter),
                        style = Stroke(10.dp.toPx()))
                    start += sweep
                }
            }
            PreviewFamily.DIVERGING -> {
                val center = size.width / 2
                val scale = values.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1.0)
                drawLine(colors.outlineVariant, Offset(center, pad), Offset(center, size.height - pad))
                values.forEachIndexed { index, value ->
                    val dx = (value / scale).toFloat() * width / 2
                    drawRect(if (value < 0) colors.error else colors.primary,
                        Offset(center + minOf(0f, dx), pad + index * height / values.size),
                        Size(kotlin.math.abs(dx), height / values.size / 2))
                }
            }
            else -> {
                drawLine(colors.outlineVariant, Offset(pad, y(0.0)), Offset(size.width - pad, y(0.0)))
                val step = width / values.size
                var previous: Offset? = null
                values.forEachIndexed { index, value ->
                    val point = Offset(pad + (index + .5f) * step, y(value))
                    if (family == PreviewFamily.COLUMN) {
                        drawRect(colors.primary, Offset(point.x - step * .3f, point.y),
                            Size(step * .6f, y(0.0) - point.y))
                    } else {
                        previous?.let { from ->
                            if (family == PreviewFamily.CASCADE) {
                                val bend = Offset(point.x, from.y)
                                drawLine(colors.primary, from, bend, 2.dp.toPx())
                                drawLine(colors.primary, bend, point, 2.dp.toPx())
                            } else drawLine(colors.primary, from, point, 2.dp.toPx())
                        }
                        drawCircle(colors.primary, 4.dp.toPx(), point)
                    }
                    previous = point
                }
            }
        }
    }
}
