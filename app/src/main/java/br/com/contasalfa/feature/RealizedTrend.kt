package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.com.contasalfa.app.ColorRole
import br.com.contasalfa.app.roleColor
import br.com.contasalfa.finance.RealizedMonth
import br.com.contasalfa.finance.formatMoney
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun RealizedTrend(months: List<RealizedMonth>) {
    var range by rememberSaveable { mutableIntStateOf(1) }
    val visible = months.takeLast(if (range == 0) 3 else 6)
    var selected by rememberSaveable(months.last().month.toString()) { mutableStateOf<String?>(null) }
    val active = visible.firstOrNull { it.month.toString() == selected } ?: visible.last()
    val peak = visible.maxOf { maxOf(it.receivedIncomeCents, it.cashExpenseCents) }.coerceAtLeast(1L)
    val formatter = remember { DateTimeFormatter.ofPattern("MMM", Locale.forLanguageTag("pt-BR")) }
    val colors = MaterialTheme.colorScheme
    val incomeTint = roleColor(ColorRole.INCOME, colors.tertiary)
    FinanceCard {
        Text("Evolução financeira", style = MaterialTheme.typography.titleMedium)
        AlfaSegments(listOf("3 meses", "6 meses"), range) { range = it }
        val covered = active.receivedIncomeCents != 0L || active.cashExpenseCents != 0L
        OverviewLine(monthLabel(active.month), "Resultado realizado",
            if (covered) formatMoney(active.realBalanceCents) else "Sem movimentações")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            visible.forEach { entry ->
                val isSelected = active.month == entry.month
                val description = if (entry.receivedIncomeCents == 0L && entry.cashExpenseCents == 0L)
                    "${monthLabel(entry.month)}, sem movimentações"
                else "${monthLabel(entry.month)}, entradas ${formatMoney(entry.receivedIncomeCents)}, saídas ${formatMoney(entry.cashExpenseCents)}"
                Column(Modifier.weight(1f).selectable(isSelected, role = Role.RadioButton) {
                    selected = entry.month.toString()
                }.semantics { contentDescription = description }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.height(96.dp).fillMaxWidth().padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                        listOf(entry.receivedIncomeCents to incomeTint, entry.cashExpenseCents to colors.error).forEach { (value, color) ->
                            Box(Modifier.weight(1f).fillMaxHeight((value.toDouble() / peak).toFloat().coerceIn(0f, 1f))
                                .background(color.copy(alpha = if (isSelected) 1f else .5f), RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)))
                        }
                    }
                    Text(entry.month.format(formatter), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        if (covered) {
            OverviewLine("Entradas recebidas", "", formatMoney(active.receivedIncomeCents))
            OverviewLine("Saídas realizadas", "", formatMoney(active.cashExpenseCents))
        }
    }
}
