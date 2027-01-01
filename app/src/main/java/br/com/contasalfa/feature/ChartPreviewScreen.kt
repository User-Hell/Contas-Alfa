package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.graphics.Path
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import br.com.contasalfa.app.readableOn
import androidx.compose.ui.graphics.lerp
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
    var selectedFamily by rememberSaveable { mutableStateOf(PreviewFamily.CASCADE.name) }
    var stage by rememberSaveable { mutableIntStateOf(3) }
    var ring by rememberSaveable { mutableStateOf<String?>(null) }
    val family = PreviewFamily.valueOf(selectedFamily)
    val today = br.com.contasalfa.DemoEnvironment.today()
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
    FinanceScreen(title = null, modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
        ArcanumInternalHeader("Gráficos e indicadores", back)
        AlfaSegments(PreviewFamily.entries.map { it.label }, family.ordinal) { selectedFamily = PreviewFamily.entries[it].name }
        FinanceCard {
            val description = when (family) {
                PreviewFamily.CASCADE -> "Do saldo real ao previsto"
                PreviewFamily.LINE -> "Movimento acumulado"
                PreviewFamily.COLUMN -> "Gastos por categoria"
                PreviewFamily.RING -> "Participação nos gastos"
                PreviewFamily.DIVERGING -> "Compromissos do mês"
                PreviewFamily.HEAT -> "Resultado por dia"
            }
            PanelTitle(description, br.com.contasalfa.app.ArcanumLineIcons.Chart)
            if (ledger != null) Text(monthLabel(ledger.summary.month), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        PreviewFamily.CASCADE -> listOf(
                            "Real" to budget.realBalanceCents,
                            "A receber" to budget.realBalanceCents + budget.futureIncomeCents,
                            "Em aberto" to budget.plannedBalanceCents,
                            "Previsto" to budget.plannedBalanceCents,
                        )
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
                    ArcanumEmptyMessage("Sem movimentações neste recorte.")
                } else if (family == PreviewFamily.HEAT) {
                    val max = amounts.maxOf { kotlin.math.abs(it.second.toDouble()) }.coerceAtLeast(1.0)
                    val colors = MaterialTheme.colorScheme
                    var dayIndex by rememberSaveable { mutableIntStateOf(0) }
                    val current = dayIndex.coerceIn(amounts.indices)
                    val width = if (compactTextSpace()) 4 else 6
                    ReadingNote("+ Entrada líquida   − Saída líquida   · Saldo zero")
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        amounts.indices.chunked(width).forEach { group ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                group.forEach { index ->
                                    val (day, value) = amounts[index]
                                    val ink = if (value < 0L) colors.error else colors.primary
                                    val fill = lerp(colors.surfaceContainerHigh, ink, (.7 * kotlin.math.abs(value.toDouble()) / max).toFloat())
                                    androidx.compose.material3.Surface(onClick = { dayIndex = index },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                                            selected = current == index
                                            contentDescription = "Dia $day, ${formatMoney(value)}"
                                        }, color = fill, shape = RoundedCornerShape(12.dp),
                                        border = if (current == index) androidx.compose.foundation.BorderStroke(2.dp, colors.onSurface) else null) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                            Text(day, color = readableOn(fill), style = MaterialTheme.typography.labelLarge)
                                            Text(if (value > 0) "+" else if (value < 0) "−" else "·", color = readableOn(fill),
                                                style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                                repeat(width - group.size) { Spacer(Modifier.weight(1f)) }
                            }
                            if (current in group) {
                                androidx.compose.material3.Surface(Modifier.fillMaxWidth(), color = colors.surfaceContainerHigh,
                                    shape = RoundedCornerShape(12.dp)) {
                                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        AmountLine("Dia ${amounts[current].first}", formatMoney(amounts[current].second), strong = true)
                                    }
                                }
                            }
                        }
                    }

                } else if (family == PreviewFamily.RING) {
                    val index = amounts.indexOfFirst { it.first == ring }.coerceAtLeast(0)
                    val percent = kotlin.math.round(amounts[index].second.toDouble() / amounts.sumOf { it.second } * 100).toInt()
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        IndicatorPreview(family, amounts, index)
                        Text("$percent%\ndo total", textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
                    }
                    AmountLine(amounts[index].first, formatMoney(amounts[index].second), strong = true)
                    amounts.forEachIndexed { i, (label, amount) ->
                        androidx.compose.material3.Surface(onClick = { ring = label },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { selected = i == index },
                            color = if (i == index) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(12.dp)) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                androidx.compose.material3.Surface(Modifier.size(12.dp), shape = RoundedCornerShape(50), color = chartPalette()[i % 5]) {}
                                Text("$label · ${formatMoney(amount)}", Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                } else {
                    if (family != PreviewFamily.COLUMN || amounts.size <= (if (compactTextSpace()) 6 else 10)) {
                        IndicatorPreview(family, amounts, if (family == PreviewFamily.CASCADE) stage else -1)
                    }
                    when (family) {
                        PreviewFamily.CASCADE -> {
                            AlfaSegments(amounts.map { it.first }, stage) { stage = it }
                            AmountLine(amounts[stage].first, formatMoney(amounts[stage].second), strong = true)
                        }
                        PreviewFamily.LINE -> Text("Saldo acumulado por dia", style = MaterialTheme.typography.labelMedium)
                        PreviewFamily.COLUMN -> {
                            val dense = amounts.size > (if (compactTextSpace()) 6 else 10)
                            if (!dense) Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
                                amounts.indices.forEach { i ->
                                    Text((i + 1).toString(), Modifier.weight(1f), textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            amounts.forEachIndexed { i, (label, amount) ->
                                AmountLine("${i + 1}. $label", formatMoney(amount))
                                if (dense) androidx.compose.material3.LinearProgressIndicator(
                                    progress = { amount.toFloat() / amounts.first().second },
                                    modifier = Modifier.fillMaxWidth().height(6.dp))
                            }
                        }
                        else -> amounts.forEach { (label, amount) -> OverviewLine(label, "", formatMoney(amount)) }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun chartPalette() = with(MaterialTheme.colorScheme) { listOf(primary, tertiary, secondary, error, outline) }

@Composable
private fun IndicatorPreview(family: PreviewFamily, amounts: List<Pair<String, Long>>, selectedIndex: Int) {
    val colors = MaterialTheme.colorScheme
    val palette = chartPalette()
    Canvas(Modifier.fillMaxWidth().then(if (family == PreviewFamily.RING) Modifier.height(160.dp)
        else Modifier.aspectRatio(320f / 124f)).semantics { contentDescription = family.label }) {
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
                        style = Stroke(if (index == selectedIndex) 11.dp.toPx() else 7.dp.toPx()))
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
                if (family == PreviewFamily.CASCADE) {
                    val area = Path().apply {
                        moveTo(pad + step / 2f, y(0.0))
                        values.forEachIndexed { index, value -> lineTo(pad + (index + .5f) * step, y(value)) }
                        lineTo(pad + (values.size - .5f) * step, y(0.0))
                        close()
                    }
                    drawPath(area, colors.primary.copy(alpha = .14f))
                }
                var previous: Offset? = null
                values.forEachIndexed { index, value ->
                    val point = Offset(pad + (index + .5f) * step, y(value))
                    if (family == PreviewFamily.COLUMN) {
                        val bar = (step - 5.dp.toPx()).coerceAtLeast(1f)
                        drawRoundRect(colors.primary, Offset(point.x - bar / 2, point.y),
                            Size(bar, y(0.0) - point.y), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
                    } else {
                        previous?.let { from ->
                            drawLine(colors.primary, from, point, 2.dp.toPx())
                        }
                        if (family == PreviewFamily.CASCADE)
                            drawCircle(palette[index % palette.size], if (index == selectedIndex) 6.dp.toPx() else 4.dp.toPx(), point)
                    }
                    previous = point
                }
            }
        }
    }
}
