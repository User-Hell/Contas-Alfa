package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.CategoryLimit
import br.com.contasalfa.finance.MonthlyBudget
import br.com.contasalfa.finance.formatMoney

private data class PlanLine(val name: String, val planned: Long, val actual: Long, val income: Boolean = false)

@Composable
internal fun PlanComparison(
    budget: MonthlyBudget,
    usage: List<Pair<CategoryLimit, Long>>,
    edit: (() -> Unit)?,
) {
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val categories = usage.map { (limit, spent) -> PlanLine(limit.name, limit.cents, spent) }
    val fixed = listOf(
        PlanLine("Contas fixas", budget.plannedFixedCents, budget.realizedFixedCents),
        PlanLine("Outros compromissos", budget.plannedOtherObligationsCents, budget.realizedOtherObligationsCents),
    )
    val income = PlanLine("Entradas", budget.plannedIncomeCents, budget.receivedIncomeCents, true)
    val variablePlan = budget.plannedEverydayLimitCents ?: usage.takeIf { it.isNotEmpty() }?.sumOf { it.first.cents }
    val rows = if (filter == 0) listOfNotNull(
        PlanLine("Fixos", budget.plannedFixedCents, budget.realizedFixedCents),
        variablePlan?.let { PlanLine("Variáveis", it, budget.everydayCents) }, income
    ) else listOf(
        PlanLine("Saldo", budget.plannedBalanceCents, budget.realBalanceCents, true),
        PlanLine("Obrigações", budget.periodOpenObligationsCents, budget.realizedFixedCents),
        PlanLine("Receitas", budget.plannedIncomeCents, budget.receivedIncomeCents, true)
    )
    val colors = MaterialTheme.colorScheme
    FinanceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Planejamento × Realidade", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (edit != null) androidx.compose.material3.FilledTonalButton(onClick = edit) { Text("Ajustar plano") }
        }
        AlfaSegments(listOf("Categorias", "Resumo"), if (filter == 0) 0 else 1) { filter = it }
        val range = rows.maxOf { kotlin.math.abs(it.actual.toDouble() - it.planned) }.coerceAtLeast(1.0)
        rows.forEach { row ->
            val difference = row.actual.toDouble() - row.planned
            val tint = if (difference < 0) colors.tertiary else colors.primary
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(row.name, Modifier.weight(.23f), style = MaterialTheme.typography.labelSmall)
                Canvas(Modifier.weight(.77f).height(27.dp)) {
                    val y = size.height / 2
                    val x = size.width * .46f
                    val end = x + size.width * .425f * (difference / range).toFloat()
                    drawLine(colors.outlineVariant, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                    drawLine(colors.outline, Offset(x, y), Offset(end, y), 1.dp.toPx(), StrokeCap.Round)
                    val radius = 5.5.dp.toPx()
                    drawPath(androidx.compose.ui.graphics.Path().apply {
                        moveTo(end, y - radius)
                        lineTo(end + radius, y)
                        lineTo(end, y + radius)
                        lineTo(end - radius, y)
                        close()
                    }, tint)
                }
            }
        }
        Text("No plano", Modifier.align(Alignment.CenterHorizontally).padding(start = 48.dp),
            style = MaterialTheme.typography.labelSmall)
        Text("À esquerda, valores abaixo do plano. À direita, acima do plano.", style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant)
        val details = rows + fixed.drop(1) + if (filter == 0) categories else emptyList()
        details.forEach { row ->
            var open by rememberSaveable(row.name) { mutableStateOf(false) }
            Surface(onClick = { open = !open }, color = colors.surface, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    val delta = row.actual - row.planned
                    OverviewLine((if (open) "⌄ " else "› ") + row.name, "", (if (delta > 0) "+" else "") + formatMoney(delta))
                    if (open) {
                        OverviewLine("Plano", "", formatMoney(row.planned))
                        OverviewLine("Real", "", formatMoney(row.actual))
                    }
                }
            }
        }
    }
}
