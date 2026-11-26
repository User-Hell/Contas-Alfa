package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Column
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
        AlfaSegments(horizons.map { "$it meses" }, selected) { selected = it }
        projection.months(horizons[selected]).forEach { period ->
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
