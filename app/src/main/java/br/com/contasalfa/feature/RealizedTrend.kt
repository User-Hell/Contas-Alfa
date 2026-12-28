package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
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
internal fun RealizedTrend(months: List<RealizedMonth>, fullTrend: Flow<List<RealizedMonth>>? = null) {
    var range by rememberSaveable { mutableIntStateOf(1) }
    val all = if (range == 2 && fullTrend != null)
        fullTrend.collectAsStateWithLifecycle(initialValue = null).value else null
    val visible = all?.takeIf { it.isNotEmpty() } ?: months.takeLast(if (range == 0) 3 else 6)
    var selected by rememberSaveable(months.last().month.toString()) { mutableStateOf<String?>(null) }
    val active = visible.firstOrNull { it.month.toString() == selected } ?: visible.last()
    val peak = visible.maxOf { maxOf(it.receivedIncomeCents, it.cashExpenseCents) }.coerceAtLeast(1L)
    val formatter = remember { DateTimeFormatter.ofPattern("MMM", Locale.forLanguageTag("pt-BR")) }
    val colors = MaterialTheme.colorScheme
    val incomeTint = roleColor(ColorRole.INCOME, colors.tertiary)
    FinanceCard {
        Text("Evolução financeira", style = MaterialTheme.typography.titleMedium)
        ReferenceBalanceTrace(visible.map { it.realBalanceCents }, "Saldo real por mês")
        val maximum = visible.maxOf { kotlin.math.abs(it.realBalanceCents.toDouble()) }.coerceAtLeast(1.0)
        visible.takeLast(6).forEach { month ->
            OverviewLine(monthLabel(month.month), "", formatMoney(month.realBalanceCents))
            if(br.com.contasalfa.app.LocalR2.current==null)LinearProgressIndicator(progress = { (kotlin.math.abs(month.realBalanceCents.toDouble()) / maximum).toFloat() },
                modifier = Modifier.fillMaxWidth(), color = if (month.realBalanceCents < 0L) colors.error else colors.primary)
        }
        Text("Entradas e saídas por mês", style = MaterialTheme.typography.titleSmall)
        val options = if (fullTrend == null) listOf("3 meses", "6 meses") else listOf("3 meses", "6 meses", "Tudo")
        AlfaSegments(options, range.coerceAtMost(options.lastIndex)) { range = it }
        if (range == 2 && fullTrend != null && all == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            return@FinanceCard
        }
        val covered = active.receivedIncomeCents != 0L || active.cashExpenseCents != 0L
        OverviewLine(monthLabel(active.month), "Resultado realizado",
            if (covered) formatMoney(active.realBalanceCents) else "Sem movimentações")
        if (range == 2) {
            LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                items(visible, key = { it.month.toString() }) { entry ->
                    TrendColumn(entry, entry.month == active.month, peak, formatter, incomeTint, colors.error, Modifier.width(48.dp)) {
                        selected = entry.month.toString()
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                visible.forEach { entry ->
                    TrendColumn(entry, entry.month == active.month, peak, formatter, incomeTint, colors.error, Modifier.weight(1f)) {
                        selected = entry.month.toString()
                    }
                }
            }
        }
        if (covered) {
            OverviewLine("Entradas recebidas", "", formatMoney(active.receivedIncomeCents))
            OverviewLine("Saídas realizadas", "", formatMoney(active.cashExpenseCents))
        }
    }
}

@Composable
private fun TrendColumn(entry: RealizedMonth, isSelected: Boolean, peak: Long, formatter: DateTimeFormatter,
    incomeTint: Color, expenseTint: Color, modifier: Modifier, onSelect: () -> Unit) {
    val description = if (entry.receivedIncomeCents == 0L && entry.cashExpenseCents == 0L)
        "${monthLabel(entry.month)}, sem movimentações"
    else "${monthLabel(entry.month)}, entradas ${formatMoney(entry.receivedIncomeCents)}, saídas ${formatMoney(entry.cashExpenseCents)}"
    Column(modifier.selectable(isSelected, role = Role.RadioButton) {
        onSelect()
    }.semantics { contentDescription = description }, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.height(96.dp).fillMaxWidth().padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
            listOf(entry.receivedIncomeCents to incomeTint, entry.cashExpenseCents to expenseTint).forEach { (value, color) ->
                Box(Modifier.weight(1f).fillMaxHeight((value.toDouble() / peak).toFloat().coerceIn(0f, 1f))
                    .background(color.copy(alpha = if (isSelected) 1f else .5f), RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)))
            }
        }
        Text(entry.month.format(formatter), style = MaterialTheme.typography.labelSmall)
    }
}
