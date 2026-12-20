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
    val variable = budget.plannedEverydayLimitCents?.let { PlanLine("Gastos variáveis", it, budget.everydayCents) }
    val rows = when (filter) {
        0 -> categories
        1 -> fixed + listOfNotNull(variable, income)
        2 -> fixed
        3 -> listOfNotNull(variable)
        else -> listOf(income)
    }
    val colors = MaterialTheme.colorScheme
    val positive = br.com.contasalfa.app.incomeAccent()
    FinanceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Planejamento × Realidade", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (edit != null) androidx.compose.material3.FilledTonalButton(onClick = edit) { Text("Ajustar plano") }
        }
        AlfaSegments(listOf("Categorias", "Resumo"), if (filter == 0) 0 else 1) { filter = it }
        Text("No plano", Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.labelSmall)
        if (rows.isEmpty()) ArcanumEmptyMessage("Não há limite definido para esta comparação.")
        val range = rows.maxOfOrNull { kotlin.math.abs(it.actual.toDouble() - it.planned) }?.coerceAtLeast(1.0) ?: 1.0
        rows.forEach { row ->
            val difference = row.actual.toDouble() - row.planned
            val tint = when {
                difference == 0.0 -> colors.primary
                (difference > 0.0) == row.income -> positive
                else -> colors.error
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(row.name, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
                Canvas(Modifier.weight(2f).height(22.dp)) {
                val y = size.height / 2
                val x = size.width / 2
                val end = x + (x - 5.dp.toPx()) * (difference / range).toFloat()
                drawLine(colors.outlineVariant, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                drawLine(colors.outline, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                drawLine(tint, Offset(x, y), Offset(end, y), 5.dp.toPx(), StrokeCap.Round)
                drawCircle(tint, 4.dp.toPx(), Offset(end, y))
                }
            }
        }
        Text("À esquerda, valores abaixo do plano. À direita, acima do plano.", style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant)
        FilterChipRow(listOf("Categorias", "Resumo", "Fixos", "Variáveis", "Entradas"), setOf(filter)) { filter = it }
        rows.forEach { row ->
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
