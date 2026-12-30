package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import br.com.contasalfa.app.AlfaTokens
import br.com.contasalfa.finance.CashFlowPoint
import br.com.contasalfa.finance.CalendarTrajectory
import br.com.contasalfa.finance.formatMoney
import java.time.LocalDate

@Composable
internal fun CalendarCashFlow(
    points: List<CashFlowPoint>,
    selected: LocalDate,
    projection: CalendarTrajectory? = null,
    onSelect: (LocalDate) -> Unit,
) {
    val selectDay by rememberUpdatedState(onSelect)
    SectionCard {
        Text(if (projection == null) "Fluxo financeiro diário" else "Trajetória projetada",
            style = MaterialTheme.typography.titleMedium)
        if (points.isEmpty()) {
            ReadingNote("Este período ainda não tem dias observados.")
            return@SectionCard
        }
        val low = minOf(0L, points.first().previousCents, points.minOf { it.accumulatedCents })
        val high = maxOf(0L, points.first().previousCents, points.maxOf { it.accumulatedCents })
        val scale = (high.toDouble() - low.toDouble()).coerceAtLeast(1.0)
        val income = AlfaTokens.Income
        val expense = MaterialTheme.colorScheme.error
        val neutral = MaterialTheme.colorScheme.onSurfaceVariant
        val selection = MaterialTheme.colorScheme.primary
        if (projection == null) {
            Text("Resultado acumulado das entradas e saídas realizadas", style = MaterialTheme.typography.bodySmall)
        } else {
            val origin = if (projection.base.hasConfirmedOpening) "Base com saldo inicial informado" else "Realizado sem reservas"
            OverviewLine(origin, projection.base.date.format(transactionDateFormat), formatMoney(projection.base.cents))
            Text("Projeção da competência com receitas e vencimentos conhecidos. Exclui gastos futuros variáveis.",
                style = MaterialTheme.typography.bodySmall)
            if (projection.pastDueCents > 0L) {
                OverviewLine("Vencidos sem nova data", "", formatMoney(projection.pastDueCents))
            }
            if (projection.undatedCount > 0) Text("${projection.undatedCount} compromisso(s) sem data no recorte.")
        }
        Canvas(
            Modifier.fillMaxWidth().height(132.dp).testTag(if (projection == null) "calendar-cash-flow-graph" else "calendar-projection-graph")
                .pointerInput(points) {
                    detectTapGestures { touch ->
                        selectDay(points[cashFlowIndex(touch.x, size.width.toFloat(), points.size)].date)
                    }
                }
                .pointerInput(points) {
                    detectHorizontalDragGestures(
                        onDragStart = { touch ->
                            selectDay(points[cashFlowIndex(touch.x, size.width.toFloat(), points.size)].date)
                        },
                    ) { change, _ ->
                        selectDay(points[cashFlowIndex(change.position.x, size.width.toFloat(), points.size)].date)
                    }
                },
        ) {
            val dayWidth = size.width / points.size
            val inset = 8.dp.toPx()
            fun y(value: Long): Float = if (low == high) size.height / 2 else
                inset + ((high.toDouble() - value.toDouble()) / scale).toFloat() * (size.height - 2 * inset)
            val zero = y(0L)
            drawLine(neutral.copy(alpha = 0.45f), Offset(0f, zero), Offset(size.width, zero))
            val dash = if (projection == null) null else PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
            val area = Path().apply {
                moveTo(0f, zero)
                points.forEachIndexed { index, point ->
                    lineTo(index * dayWidth, y(point.accumulatedCents))
                    lineTo((index + 1) * dayWidth, y(point.accumulatedCents))
                }
                lineTo(size.width, zero)
                close()
            }
            drawPath(area, selection.copy(alpha = 0.10f))
            points.forEachIndexed { index, point ->
                val start = index * dayWidth
                val next = y(point.accumulatedCents)
                val previous = y(point.previousCents)
                if (next != previous) {
                    drawLine(if (next < previous) income else expense, Offset(start, previous), Offset(start, next), 2.dp.toPx())
                }
                drawLine(if (projection == null) neutral else selection, Offset(start, next),
                    Offset(start + dayWidth, next), 2.dp.toPx(), pathEffect = dash)
                if (point.date == selected) {
                    val center = start + dayWidth / 2
                    drawLine(selection.copy(alpha = 0.5f), Offset(center, 0f), Offset(center, size.height))
                    drawCircle(selection, 4.dp.toPx(), Offset(center, next))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(points.first().date.format(transactionDateFormat), style = MaterialTheme.typography.labelSmall)
            if (points.size > 1) {
                Text(points.last().date.format(transactionDateFormat), style = MaterialTheme.typography.labelSmall)
            }
        }
        val point = points.firstOrNull { it.date == selected }
        if (point != null && projection != null) {
            val day = projection.byDay.getValue(point.date)
            OverviewLine("Saldo anterior", "", formatMoney(point.previousCents))
            OverviewLine("Receitas previstas", "", formatMoney(day.income))
            OverviewLine("Vencimentos em aberto", "", formatMoney(day.due))
            OverviewLine("Saldo projetado", "", formatMoney(point.accumulatedCents))
        } else if (point != null) {
            OverviewLine("Resultado anterior", "", formatMoney(point.previousCents))
            OverviewLine("Movimentação líquida", "", formatMoney(point.netCents))
            OverviewLine("Resultado acumulado", "", formatMoney(point.accumulatedCents))
        } else {
            Text(if (projection == null) "Sem resultado realizado para o dia selecionado."
                else "O dia selecionado antecede a referência da projeção.")
        }
    }
}

private fun cashFlowIndex(offset: Float, width: Float, days: Int): Int =
    (offset / width * days).toInt().coerceIn(0, days - 1)
