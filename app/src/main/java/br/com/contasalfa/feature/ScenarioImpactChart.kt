package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import br.com.contasalfa.finance.ScenarioMonth
import br.com.contasalfa.finance.accumulatedScenarioMargins
import br.com.contasalfa.finance.formatMoney

@Composable
internal fun ScenarioImpactChart(months: List<ScenarioMonth>) {
    if (months.isEmpty()) return
    var accumulated by rememberSaveable { mutableStateOf(false) }
    val values = remember(months, accumulated) {
        if (accumulated) months.accumulatedScenarioMargins() else months
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(!accumulated, { accumulated = false }, { Text("Mensal") })
        FilterChip(accumulated, { accumulated = true }, { Text("Acumulado") })
    }
    if (accumulated) {
        Text("Soma das margens desde o início. Uma referência ausente interrompe a série acumulada.",
            style = MaterialTheme.typography.bodySmall)
    }
    val colors = MaterialTheme.colorScheme
    val samples = values.flatMap { listOfNotNull(it.originalCents, it.simulatedCents) }
    if (samples.isNotEmpty()) {
        Text("Original · linha tracejada   /   Simulado · linha contínua",
            style = MaterialTheme.typography.bodySmall)
        val lower = minOf(0.0, samples.min().toDouble())
        val upper = maxOf(0.0, samples.max().toDouble())
        Canvas(Modifier.fillMaxWidth().height(136.dp)) {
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
            original.zipWithNext().forEach { (start, end) ->
                if (start != null && end != null) drawLine(colors.secondary, start, end, 2.dp.toPx(), pathEffect = dash)
            }
            simulated.zipWithNext().forEach { (start, end) ->
                if (start != null && end != null) drawLine(colors.primary, start, end, 2.dp.toPx())
            }
            original.filterNotNull().forEach { drawCircle(colors.secondary, 3.dp.toPx(), it) }
            simulated.filterNotNull().forEach { drawCircle(colors.primary, 2.dp.toPx(), it) }
        }
    }
    values.forEach { month ->
        OverviewLine(monthLabel(month.month),
            "Original: ${month.originalCents?.let(::formatMoney) ?: "Sem referência"}",
            month.simulatedCents?.let(::formatMoney) ?: "Sem referência")
    }
}
