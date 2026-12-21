package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.com.contasalfa.app.ColorRole
import br.com.contasalfa.app.roleColor
import br.com.contasalfa.data.ReserveMovement
import br.com.contasalfa.finance.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun ProtectionShield(progress: Float, modifier: Modifier = Modifier.size(96.dp, 112.dp)) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier) {
        val large = size.width > 40.dp.toPx()
        withTransform({ scale(size.width / 100f, size.height / 116f, Offset.Zero) }) {
            val outline = Path().apply {
                moveTo(50f, 4f)
                quadraticBezierTo(68f, 16f, 94f, 19f)
                lineTo(94f, 49f)
                quadraticBezierTo(92f, 87f, 50f, 112f)
                quadraticBezierTo(8f, 87f, 6f, 49f)
                lineTo(6f, 19f)
                quadraticBezierTo(32f, 16f, 50f, 4f)
                close()
            }
            val edge = 112f - 108f * progress.coerceIn(0f, 1f)
            drawPath(outline, colors.onSurface.copy(alpha = if (large) .035f else .015f))
            clipPath(outline) {
                if (edge < 112f) {
                    drawRect(Brush.verticalGradient(listOf(colors.primary.copy(alpha = .85f),
                        colors.primary.copy(alpha = .32f)), edge, 112f), Offset(0f, edge),
                        androidx.compose.ui.geometry.Size(100f, 112f - edge))
                    drawLine(colors.primary, Offset(0f, edge), Offset(100f, edge), 1.5f)
                }
            }
            drawPath(outline, colors.onSurface.copy(alpha = .24f), style = Stroke(if (large) 2f else 4f,
                pathEffect = if (!large && progress == 0f) PathEffect.dashPathEffect(floatArrayOf(7f, 6f)) else null))
            if (large) {
            drawRoundRect(colors.onSurface, Offset(57f, 81f), androidx.compose.ui.geometry.Size(36f, 28f),
                androidx.compose.ui.geometry.CornerRadius(4f))
            drawArc(colors.onSurface, 180f, 180f, false, Offset(64f, 65f),
                androidx.compose.ui.geometry.Size(22f, 34f), style = Stroke(5f))
            }
        }
    }
}

@Composable
internal fun ReserveEvolution(title: String, history: List<ReserveMovement>, accountId: String,
    month: YearMonth, startDay: Int) {
    var period by rememberSaveable(accountId) { mutableIntStateOf(1) }
    val series = remember(history, accountId, month, startDay, period) {
        val entries = history.filter { it.accountId == accountId }.map { LocalDate.ofEpochDay(it.epochDay) to it.cents }
        reserveBalanceHistory(entries, month, startDay, listOf(3, 6, null)[period])
    }
    val formatter = remember { DateTimeFormatter.ofPattern("MMM/yy", Locale.forLanguageTag("pt-BR")) }
    SectionCard {
        Text(title, style = MaterialTheme.typography.titleMedium)
        AlfaSegments(listOf("3 meses", "6 meses", "Tudo"), period) { period = it }
        if (series.isEmpty()) {
            ArcanumEmptyMessage("Nenhum movimento até esta competência.")
        } else {
            OverviewLine("Guardado neste mês", "Líquido de retiradas", formatMoney(series.last().net))
            val color = roleColor(ColorRole.GOAL, MaterialTheme.colorScheme.tertiary)
            val high = series.maxOf { it.balance }.coerceAtLeast(0L)
            val low = series.minOf { it.balance }.coerceAtMost(0L)
            Text(formatMoney(high), style = MaterialTheme.typography.labelSmall)
            val description = series.joinToString { "${it.month.format(formatter)}: ${formatMoney(it.balance)}" }
            Canvas(Modifier.fillMaxWidth().height(112.dp).semantics { contentDescription = description }) {
                val padding = 4.dp.toPx()
                val range = (high.toDouble() - low.toDouble()).coerceAtLeast(1.0)
                val points = series.mapIndexed { i, value ->
                    Offset(if (series.size == 1) size.width / 2f else padding + (size.width - 2 * padding) * i / series.lastIndex,
                        size.height - padding - ((value.balance.toDouble() - low) / range).toFloat() * (size.height - 2 * padding))
                }
                val line = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    points.drop(1).forEach { lineTo(it.x, it.y) }
                }
                val fill = Path().apply {
                    addPath(line)
                    lineTo(points.last().x, size.height)
                    lineTo(points.first().x, size.height)
                    close()
                }
                drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = .3f), color.copy(alpha = .02f))))
                drawPath(line, color, style = Stroke(2.dp.toPx()))
                drawCircle(color, 3.dp.toPx(), points.last())
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(series.first().month.format(formatter))
                if (series.size > 1) Text(series.last().month.format(formatter))
            }
            Text("Saldo reservado ao longo do tempo", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
internal fun ReserveRecoveryChart(points: List<RecoveryPoint>) {
    if (points.size < 2) return
    val colors = MaterialTheme.colorScheme
    val tint = roleColor(ColorRole.GOAL, colors.tertiary)
    val low = points.first().balanceCents
    val reference = points.last()
    val description = points.joinToString { "Em ${it.months} meses, ${formatMoney(it.balanceCents)}" }
    Text("Previsão de recuperação", style = MaterialTheme.typography.titleMedium)
    Canvas(Modifier.fillMaxWidth().height(100.dp).semantics { contentDescription = description }) {
        val inset = 6.dp.toPx()
        val plotHeight = size.height - inset * 2
        val plotWidth = size.width - inset * 2
        val range = (reference.balanceCents.toDouble() - low).coerceAtLeast(1.0)
        val positions = points.map { value ->
            Offset(inset + (value.months.toDouble() / reference.months).toFloat() * plotWidth,
                size.height - inset - ((value.balanceCents.toDouble() - low) / range).toFloat() * plotHeight)
        }
        val line = Path().apply {
            moveTo(positions.first().x, positions.first().y)
            positions.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(positions.last().x, size.height - inset)
            lineTo(positions.first().x, size.height - inset)
            close()
        }
        drawLine(colors.outlineVariant, Offset(inset, inset), Offset(size.width - inset, inset))
        drawPath(fill, Brush.verticalGradient(listOf(tint.copy(alpha = .25f), tint.copy(alpha = .02f))))
        drawPath(line, tint, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 6f))))
        positions.forEach { drawCircle(tint, 3.dp.toPx(), it) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Saldo atual", style = MaterialTheme.typography.labelSmall)
        Text(formatMoney(reference.balanceCents), style = MaterialTheme.typography.labelSmall)
    }
}
