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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
        PanelTitle("Planejamento × Realidade",br.com.contasalfa.app.ArcanumLineIcons.Chart) {
            if (edit != null) androidx.compose.material3.FilledTonalButton(onClick = edit) { Text("Ajustar plano") }
        }
        AlfaSegments(listOf("Categorias", "Resumo"), if (filter == 0) 0 else 1) { filter = it }
        val range = rows.maxOf { kotlin.math.abs(it.actual.toDouble() - it.planned) }.coerceAtLeast(1.0)
        Text("No plano", Modifier.align(Alignment.CenterHorizontally),
            style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        val details = rows + fixed.drop(1) + if (filter == 0) categories else emptyList()
        details.forEachIndexed { index, row ->
            if (index == rows.size) ReadingNote("À esquerda, valores abaixo do plano. À direita, acima do plano.")
            var open by rememberSaveable(row.name) { mutableStateOf(false) }
            Surface(onClick = { open = !open }, color = if (open) colors.surfaceContainerHigh else colors.surface,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().semantics { stateDescription = if (open) "Expandido" else "Recolhido" }) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val delta = row.actual - row.planned
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(if (open) br.com.contasalfa.app.ArcanumLineIcons.Minus else br.com.contasalfa.app.ArcanumLineIcons.Plus,
                            null, Modifier.size(18.dp), tint = colors.primary)
                        Column(Modifier.weight(1f)) {
                            Text(row.name, style = MaterialTheme.typography.titleSmall)
                            Text((if (delta > 0) "+" else "") + formatMoney(delta),
                                style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                        }
                    }
                    if (index < rows.size) {
                        val difference = row.actual.toDouble() - row.planned
                        val tint = if (difference < 0) colors.tertiary else colors.primary
                        Canvas(Modifier.fillMaxWidth().height(19.dp)) {
                            val y = size.height / 2
                            val x = size.width * .50f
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
                    if (open) {
                        OverviewLine("Plano", "", formatMoney(row.planned))
                        OverviewLine("Real", "", formatMoney(row.actual))
                    }
                }
            }
        }
    }
}
