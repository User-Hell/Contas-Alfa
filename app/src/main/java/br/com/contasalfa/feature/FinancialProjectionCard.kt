package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import br.com.contasalfa.finance.ProjectedBudgetMonth
import br.com.contasalfa.finance.ShoppingProjection
import br.com.contasalfa.finance.formatMoney

@Composable
internal fun FinancialProjectionCard(projection: ShoppingProjection) {
    val horizons = listOf(3, 6, 12)
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }

    SectionCard {
        Text("Projeção financeira", style = MaterialTheme.typography.titleLarge)
        FilterChipRow(horizons.map { "$it meses" }, setOf(selected), onSelect = {
            selected = it
            expanded = null
        })
        val periods = projection.months(horizons[selected])
        ProjectionMarginChart(periods, expanded) { expanded = it }
        periods.forEach { period ->
            val id = period.month.toString()
            val open = expanded == id
            val source = when {
                period.evidence.explicit && period.evidence.recurring -> "Cadastros e recorrências"
                period.evidence.explicit -> "Cadastros do mês"
                period.evidence.recurring -> "Recorrências cadastradas"
                else -> "Sem dados de planejamento"
            }
            val margin = period.freeMarginCents
            val deficit = period.deficitCents ?: 0
            val amount = when {
                deficit > 0 -> "Déficit de ${formatMoney(deficit)}"
                margin != null -> formatMoney(margin)
                else -> "—"
            }
            Column {
                OverviewLine(monthLabel(period.month), source, amount, total = deficit > 0)
                if (period.budget != null) {
                    TextButton(
                        onClick = { expanded = if (open) null else id },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val month = monthLabel(period.month)
                        Text(if (open) "Ocultar detalhes de $month" else "Detalhes de $month")
                    }
                    if (open) ProjectionMonthDetails(period)
                }
            }
        }
    }
}

@Composable
private fun ProjectionMarginChart(
    periods: List<ProjectedBudgetMonth>,
    selectedMonth: String?,
    onSelect: (String) -> Unit,
) {
    val margins = periods.map { period ->
        period.deficitCents?.takeIf { it > 0 }?.let { -it } ?: period.freeMarginCents
    }
    if (margins.all { it == null }) {
        Text("Sem dados de planejamento para o horizonte selecionado.")
        return
    }

    val colors = MaterialTheme.colorScheme
    val scale = margins.filterNotNull().maxOf { kotlin.math.abs(it.toDouble()) }.coerceAtLeast(1.0)
    Text("Margem livre prevista", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        periods.zip(margins).forEach { (period, margin) ->
            val id = period.month.toString()
            val label = monthLabel(period.month)
            val amount = margin?.let(::formatMoney) ?: "Sem dados"
            val barHeight = (48 * kotlin.math.abs(margin?.toDouble() ?: 0.0) / scale).toFloat().dp
            Column(
                Modifier.width(52.dp).clickable(enabled = margin != null) { onSelect(id) }.semantics {
                    contentDescription = "$label · $amount"
                    selected = id == selectedMonth
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.BottomCenter) {
                    if (margin != null && margin >= 0L) {
                        Box(Modifier.width(18.dp).height(if (margin == 0L) 2.dp else barHeight)
                            .background(if (id == selectedMonth) colors.primary else colors.tertiary))
                    }
                }
                HorizontalDivider(Modifier.fillMaxWidth())
                Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.TopCenter) {
                    if (margin != null && margin < 0L) {
                        Box(Modifier.width(18.dp).height(barHeight).background(colors.error))
                    }
                }
                Text(label.take(3), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    val index = periods.indexOfFirst { it.month.toString() == selectedMonth }
    if (index >= 0) OverviewLine(monthLabel(periods[index].month), "", margins[index]?.let(::formatMoney) ?: "Sem dados")
}

@Composable
private fun ProjectionMonthDetails(period: ProjectedBudgetMonth) {
    val budget = period.budget ?: return
    OverviewLine("Entradas previstas", "", period.incomeCents?.let(::formatMoney) ?: "Sem dados")
    OverviewLine("Fixos", "", formatMoney(budget.plannedFixedCents))
    OverviewLine("Parcelas existentes", "", formatMoney(period.installmentCents))
    OverviewLine("Demais obrigações", "", formatMoney(period.otherObligationsCents ?: 0))
    OverviewLine("Meta de economia", "", formatMoney(budget.plannedSavingsCents))
    OverviewLine("Limites planejados", "", budget.plannedEverydayLimitCents?.let(::formatMoney) ?: "Sem limite")
    OverviewLine("Margem livre", "", period.freeMarginCents?.let(::formatMoney) ?: "Sem dados", total = true)
    period.deficitCents?.takeIf { it > 0 }?.let {
        Text("Déficit de ${formatMoney(it)}", color = MaterialTheme.colorScheme.error)
    }
    period.evidence.installmentsEnding.distinct().forEach {
        Text("Última parcela de $it", style = MaterialTheme.typography.bodySmall)
    }
}
