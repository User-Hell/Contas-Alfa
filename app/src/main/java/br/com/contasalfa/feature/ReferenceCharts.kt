package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.com.contasalfa.app.incomeAccent
import br.com.contasalfa.data.CategoryLimit
import br.com.contasalfa.finance.CalendarEventType
import br.com.contasalfa.finance.FinancialCalendar
import br.com.contasalfa.finance.formatMoney
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal data class AgendaPreviewEvent(val date: LocalDate, val band: Int, val title: String, val cents: Long)

internal fun agendaPreviewEvents(calendar: FinancialCalendar?): List<AgendaPreviewEvent> =
    calendar?.weeks.orEmpty().flatten().filterNotNull().flatMap { day ->
        day.events.mapNotNull { event ->
            val band = when (event.type) {
                CalendarEventType.EXPECTED_INCOME -> 0
                CalendarEventType.FIXED_DUE, CalendarEventType.INSTALLMENT_DUE -> 1
                CalendarEventType.INVOICE_DUE -> 2
                else -> return@mapNotNull null
            }
            val remaining = event.remainingCents ?: return@mapNotNull null
            if (event.includedInInvoice || remaining <= 0) return@mapNotNull null
            AgendaPreviewEvent(day.date, band, event.title, remaining)
        }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReferenceCommitmentClock(calendar: FinancialCalendar?) {
    val events = agendaPreviewEvents(calendar)
    if (calendar == null) {
        Text("Carregando vencimentos…", style = MaterialTheme.typography.bodySmall)
        return
    }
    if (events.isEmpty()) {
        Text("Nenhum compromisso em aberto com data nesta competência.", style = MaterialTheme.typography.bodySmall)
        return
    }
    val groups = events.groupBy { it.date to it.band }.values.toList()
    var chosen by rememberSaveable(calendar.period.competence.toString()) { mutableIntStateOf(0) }
    val selected = chosen.coerceIn(groups.indices)
    val colors = MaterialTheme.colorScheme
    val hues = listOf(incomeAccent(), colors.tertiary, colors.primary)
    val names = listOf("Receber", "Fixos a pagar", "Faturas a pagar")
    val first = calendar.period.start.toEpochDay()
    val days = calendar.period.endExclusive.toEpochDay() - first
    Canvas(Modifier.fillMaxWidth().height(184.dp).semantics { contentDescription = "Relógio de vencimentos da competência" }) {
        val outer = size.minDimension * .45f
        val radii = listOf(.56f, .77f, 1f)
        radii.forEach { fraction ->
            drawCircle(colors.outline, radius = outer * fraction,
                style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))))
        }
        groups.forEachIndexed { index, group ->
            val event = group.first()
            val theta = 2 * PI * (event.date.toEpochDay() - first) / days - PI / 2
            val radius = outer * radii[event.band]
            val dot = center + Offset(radius * cos(theta).toFloat(), radius * sin(theta).toFloat())
            drawCircle(hues[event.band], (if (index == selected) 6 else 4).dp.toPx(), dot)
            if (index == selected) drawCircle(colors.onSurface, 6.dp.toPx(), dot, style = Stroke(1.dp.toPx()))
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEachIndexed { i, name ->
            Text(name, color = hues[i], style = MaterialTheme.typography.labelSmall)
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        groups.forEachIndexed { i, group ->
            val event = group.first()
            FilterChip(i == selected, { chosen = i }, {
                Text(event.date.dayOfMonth.toString(), Modifier.semantics {
                    contentDescription = "${event.date.format(transactionDateFormat)} · ${names[event.band]}"
                })
            })
        }
    }
    val group = groups[selected]
    OverviewLine(group.joinToString(", ") { it.title }, group.first().date.format(transactionDateFormat),
        formatMoney(group.sumOf { it.cents }))
}

@Composable
internal fun ReferenceBalanceTrace(values: List<Long>, description: String = "Saldo acumulado por dia") {
    if (values.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val trace = colors.primary
    Canvas(Modifier.fillMaxWidth().height(128.dp).semantics { contentDescription = description }) {
        val floor = minOf(values.min(), 0L).toDouble()
        val ceiling = maxOf(0.0, values.max().toDouble(), floor + 1.0)
        val extent = size.height - 12.dp.toPx()
        fun y(value: Long) = size.height - 6.dp.toPx() - ((value - floor) / (ceiling - floor)).toFloat() * extent
        for (ratio in listOf(.2f, .4f, .6f, .8f))
            drawLine(colors.outlineVariant.copy(alpha = .10f), Offset(0f, ratio * size.height), Offset(size.width, ratio * size.height))
        drawLine(colors.outlineVariant, Offset(0f, y(0L)), Offset(size.width, y(0L)), strokeWidth = 1.dp.toPx())
        val line = Path().apply {
            values.forEachIndexed { index, amount ->
                val x = size.width * index.toFloat() / (values.size - 1).coerceAtLeast(1)
                if (index == 0) moveTo(x, y(amount)) else lineTo(x, y(amount))
            }
        }
        if (values.size == 1) drawCircle(trace, 3.dp.toPx(), Offset(size.width / 2, y(values.first())))
        drawPath(line, trace, style = Stroke(width = 2.4.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReferenceBudgetAxes(limits: List<Pair<CategoryLimit, Long>>) {
    val rows = limits.filter { it.first.cents > 0 }
    if (rows.isEmpty()) {
        Text("Cadastre um limite para comparar teto, gasto e margem.", style = MaterialTheme.typography.bodySmall)
        return
    }
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    val focus = chosen.coerceIn(rows.indices)
    val colors = MaterialTheme.colorScheme
    val series = rows.map { (limit, spent) -> listOf(limit.cents, spent, limit.cents - spent) }
    val low = minOf(0L, series.minOf { it.min() }).toDouble()
    val high = maxOf(1L, series.maxOf { it.max() }).toDouble()
    Canvas(Modifier.fillMaxWidth().height(112.dp).semantics { contentDescription = "Teto, gasto e margem por categoria" }) {
        val x = listOf(size.width * .15f, size.width * .50f, size.width * .85f)
        val pad = 7.dp.toPx()
        fun y(v: Long) = size.height - pad - ((v - low) / (high - low)).toFloat() * (size.height - pad * 2)
        x.forEach { drawLine(colors.outlineVariant, Offset(it, 0f), Offset(it, size.height)) }
        drawLine(colors.outline, Offset(0f, y(0)), Offset(size.width, y(0)))
        (series.indices.filter { it != focus } + focus).forEach { index ->
            val values = series[index]
            val color = if (index != focus) colors.onSurfaceVariant.copy(alpha = .38f)
                else if (values.last() < 0) colors.error else colors.primary
            val width = if (index == focus) 3.dp.toPx() else 1.dp.toPx()
            (0..1).forEach { drawLine(color, Offset(x[it], y(values[it])), Offset(x[it + 1], y(values[it + 1])), width) }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
        listOf("Teto", "Gasto", "Margem").forEach { Text(it, style = MaterialTheme.typography.labelSmall) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEachIndexed { index, (limit, _) ->
            FilterChip(index == focus, { chosen = index }, { Text(limit.name) })
        }
    }
    OverviewLine(rows[focus].first.name, "Margem restante", formatMoney(series[focus].last()))
}

@Composable
internal fun LedgerSeries(values: List<Long>, label: String) {
    if (values.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val low = minOf(0L, values.min()).toDouble()
    val high = maxOf(1L, values.max()).toDouble()
    androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(330f / 147f).semantics { contentDescription = label }) {
            val unit = size.width / 330f
            fun y(v: Long) = (125f - 106f * ((v - low) / (high - low)).toFloat()) * unit
            for (ordinate in listOf(y(0L), 19 * unit, 72 * unit)) {
                drawLine(colors.outlineVariant, Offset(24 * unit, ordinate), Offset(306 * unit, ordinate), unit)
            }
            val path = Path()
            values.forEachIndexed { i, value ->
                val x = (24f + 282f * i / (values.size - 1).coerceAtLeast(1)) * unit
                if (i == 0) path.moveTo(x, y(value)) else path.lineTo(x, y(value))
            }
            val area=Path().apply{
                addPath(path)
                lineTo(if(values.size>1)306*unit else 24*unit,y(0L))
                lineTo(24*unit,y(0L))
                close()
            }
            drawPath(area,androidx.compose.ui.graphics.Brush.verticalGradient(listOf(colors.primary.copy(alpha=.22f),androidx.compose.ui.graphics.Color.Transparent)))
            drawPath(path, colors.primary, style = Stroke(width = 3 * unit))
            val paint = plotPaint(unit, colors.onSurfaceVariant.toArgb())
            drawContext.canvas.nativeCanvas.drawText("INÍCIO", 24 * unit, 144 * unit, paint)
            paint.textAlign = android.graphics.Paint.Align.RIGHT
            drawContext.canvas.nativeCanvas.drawText("FINAL", 305 * unit, 144 * unit, paint)
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Canvas(Modifier.size(10.dp, 3.dp)) { drawRect(colors.primary) }
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun LedgerMeasure(label: String, cents: Long, peak: Double) {
    val colors = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            Text(br.com.contasalfa.finance.formatMoney(cents), fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        }
        androidx.compose.material3.LinearProgressIndicator(
            progress = { (kotlin.math.abs(cents.toDouble()) / peak).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp),
            color = if (cents < 0L) colors.error else colors.primary,
            trackColor = colors.surfaceVariant,
        )
    }
}

private fun plotPaint(unit: Float, ink: Int) = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
    textSize = 10f * unit
    color = ink
}

@Composable
internal fun ExpenseCurve(curve: List<Long>, total: Long, focus: Int, select: (Int) -> Unit) {
    if (curve.isEmpty() || total <= 0) return
    val colors = MaterialTheme.colorScheme
    val current = androidx.compose.runtime.rememberUpdatedState(select)
    Canvas(Modifier.fillMaxWidth().aspectRatio(320f / 162f)
        .semantics { contentDescription = "Curva acumulada de despesas por categoria" }
        .pointerInput(curve) {
            detectTapGestures { tap ->
                val fraction = ((tap.x * 320f / size.width - 48f) / 249f).coerceIn(0f, 1f)
                current.value(Math.round(fraction * curve.lastIndex))
            }
        }) {
        val u = size.width / 320f
        val paint = plotPaint(u, colors.onSurfaceVariant.toArgb())
        paint.textAlign = android.graphics.Paint.Align.RIGHT
        for (pct in 0..100 step 25) {
            val y = (133f - pct * 1.02f) * u
            drawLine(colors.onSurfaceVariant.copy(alpha = .58f), Offset(42*u, y), Offset(303*u, y), u,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3*u, 4*u)))
            drawContext.canvas.nativeCanvas.drawText("$pct%", 34*u, y + 4*u, paint)
        }
        val points = curve.mapIndexed { i, cents ->
            Offset((48f + i * 249f / curve.lastIndex.coerceAtLeast(1)) * u,
                (133f - 102f * (cents.toDouble() / total).toFloat()) * u)
        }
        val path = Path()
        points.forEachIndexed { i, pt ->
            if (i == 0) path.moveTo(pt.x, pt.y) else {
                path.lineTo(pt.x, points[i - 1].y)
                path.lineTo(pt.x, pt.y)
            }
        }
        drawPath(path, colors.primary, style = Stroke(2.5f * u, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        paint.textAlign = android.graphics.Paint.Align.CENTER
        points.forEachIndexed { i, pt ->
            drawCircle(if (i == focus) colors.onSurface else colors.primary, if (i == focus) 6*u else 4*u, pt)
            drawContext.canvas.nativeCanvas.drawText((i+1).toString(), pt.x, 151*u, paint)
        }
    }
}
