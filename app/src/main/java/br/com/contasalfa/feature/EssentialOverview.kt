package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.finance.*

@Composable
internal fun EssentialOverview(summary: MonthlySummary, budget: MonthlyBudget,
    entries: List<TransactionEntity>, openAnalysis: () -> Unit) {
    val categories = remember(summary, entries) {
        val expenses = monthlyInsights(summary, entries, null).categories
        expenses.take(4).map { it.category to it.cents } +
            if (expenses.size > 4) listOf("Outros" to expenses.drop(4).sumOf { it.cents }) else emptyList()
    }
    val total = categories.sumOf { it.second }
    var selected by rememberSaveable(summary.month.toString()) { mutableStateOf<Int?>(null) }
    val active = selected?.let(categories::getOrNull)
    val colors = MaterialTheme.colorScheme
    val palette = listOf(colors.primary, colors.tertiary, colors.secondary, colors.error, colors.outline)
    SectionCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text("Visão do mês", style = MaterialTheme.typography.titleMedium)
            androidx.compose.material3.FilledTonalButton(onClick = openAnalysis) { Text("Ver análises") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val width = 10.dp.toPx()
                    val diameter = (size.minDimension - width).coerceAtLeast(0f)
                    val area = Size(diameter, diameter)
                    val origin = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
                    drawArc(colors.surfaceVariant, 0f, 360f, false, origin, area, style = Stroke(width))
                    var start = -90f
                    if (total > 0) categories.forEachIndexed { index, item ->
                        val angle = (item.second.toDouble() * 360 / total).toFloat()
                        val gap = if (categories.size == 1) 0f else minOf(3f, angle / 3)
                        drawArc(palette[index], start + gap / 2, angle - gap, false, origin, area, style = Stroke(width))
                        start += angle
                    }
                }
                Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(active?.first ?: "Despesas", style = MaterialTheme.typography.labelSmall)
                    Text(formatMoney(active?.second ?: total), style = MaterialTheme.typography.labelLarge)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Saldo previsto" to budget.plannedBalanceCents, "Em aberto" to budget.committedCents,
                    "Dinheiro guardado" to budget.reservedCents).forEach { (label, cents) ->
                    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = colors.surfaceContainer) {
                        Column(Modifier.padding(8.dp)) {
                            Text(label, style = MaterialTheme.typography.labelSmall)
                            Text(formatMoney(cents), style = MaterialTheme.typography.labelLarge)
                            val goal = summary.savingsTargetCents
                            if (label == "Dinheiro guardado" && goal != null && goal > 0) {
                                LinearProgressIndicator(
                                    progress = { limitUsageRatio(summary.savedCents, goal).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        if (categories.isNotEmpty()) {
            HorizontalDivider(color = colors.outlineVariant)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                categories.forEachIndexed { index, item ->
                    val highlighted = selected == index
                    Surface(onClick = { selected = if (highlighted) null else index },
                        modifier = Modifier.fillMaxWidth().semantics { this.selected = highlighted },
                        shape = MaterialTheme.shapes.medium,
                        color = if (highlighted) colors.surfaceContainerHigh else colors.surface) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(8.dp).background(palette[index], CircleShape))
                            Text(item.first, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text(formatMoney(item.second), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
