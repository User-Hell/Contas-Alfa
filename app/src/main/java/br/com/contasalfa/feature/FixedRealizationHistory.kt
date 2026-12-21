package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.finance.FixedRealization
import br.com.contasalfa.finance.fixedHistoryTotals
import br.com.contasalfa.finance.formatMoney
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

internal const val FIXED_HISTORY_ROUTE = "fixed-realization-history"

@Composable
internal fun FixedRealizationHistory(
    initialYear: Int,
    history: (Int) -> Flow<List<FixedRealization>>,
    onBack: () -> Unit,
    onOpenDate: (LocalDate) -> Unit,
) {
    var monthly by rememberSaveable { mutableStateOf(true) }
    var focus by rememberSaveable { mutableIntStateOf(br.com.contasalfa.DemoEnvironment.today().monthValue) }
    var year by rememberSaveable { mutableIntStateOf(initialYear) }
    var income by rememberSaveable { mutableStateOf(false) }
    val loaded = key(year) {
        remember(year) { history(year) }.collectAsStateWithLifecycle(initialValue = null).value
    }
    val rows = loaded.orEmpty()
    var fixedId by rememberSaveable(year, income) { mutableStateOf<String?>(null) }
    var choosing by remember { mutableStateOf(false) }
    var selection by rememberSaveable(year, income) { mutableIntStateOf(0) }
    val candidates = remember(rows, income) { rows.filter { it.income == income }.distinctBy { it.fixedId }.sortedBy { it.name } }
    val totals = remember(rows, income, fixedId) { fixedHistoryTotals(rows, income, fixedId) }
    val selectedMonth = selection.takeIf { it in 1..12 }?.let { YearMonth.of(year, it) }
    FinanceScreen(title = null, referencePalette = ReferencePalette.SWISS) {
        ArcanumInternalHeader("Histórico de recorrências", onBack)
        if (monthly) {
            val period = YearMonth.of(year, focus)
            FinanceCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Histórico de recorrências", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    androidx.compose.material3.FilledTonalButton(onClick = onBack) { Text("Voltar a Fixos") }
                }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(enabled = year > 1 || focus > 1, onClick = {
                    if (focus == 1) { focus = 12; year-- } else focus--
                }) { Text("Mês anterior") }
                Text(monthLabel(period), style = MaterialTheme.typography.labelMedium)
                TextButton(enabled = period < br.com.contasalfa.DemoEnvironment.month(), onClick = {
                    if (focus == 12) { focus = 1; year++ } else focus++
                }) { Text("Mês seguinte") }
            }
                val payments = fixedHistoryTotals(rows, income, null).byMonth[period].orEmpty().sortedBy { it.date }
                if (loaded == null) ReferenceLoading()
                else if (payments.isEmpty()) Text(if (income) "Nenhum recebimento neste mês." else "Nenhum pagamento neste mês.")
                else {
                    val points = payments.runningFold(0L) { sum, item -> sum + item.cents }
                    ReferenceBalanceTrace(points, "Realizado por dia no mês")
                    OverviewLine(if (income) "Recebido no mês" else "Pago no mês", "", formatMoney(points.last()))
                }
            }
            if (loaded != null) {
                val payments = fixedHistoryTotals(rows, income, null).byMonth[period].orEmpty().sortedBy { it.date }
                FinanceCard {
                    Text(if (income) "Recebimentos registrados" else "Pagamentos registrados", style = MaterialTheme.typography.titleMedium)
                    if (payments.isEmpty()) Text("Nenhuma realização registrada neste recorte.")
                    payments.forEach { payment ->
                        Surface(onClick = { onOpenDate(payment.date) }, color = MaterialTheme.colorScheme.surface) {
                            OverviewLine(payment.name, payment.date.format(transactionDateFormat), formatMoney(payment.cents))
                        }
                    }
                }
            }
            AlfaSegments(listOf("Mensal", "Anual"), 0) { monthly = it == 0 }
            AlfaSegments(listOf("Despesas", "Receitas"), if (income) 1 else 0) { income = it == 1 }
            return@FinanceScreen
        }
        AlfaSegments(listOf("Mensal", "Anual"), 1) { monthly = it == 0 }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.OutlinedButton(enabled = year > 1, onClick = { year-- }) { Text("Ano anterior") }
            Text(year.toString(), style = MaterialTheme.typography.titleMedium)
            androidx.compose.material3.OutlinedButton(enabled = year < br.com.contasalfa.DemoEnvironment.today().year,
                onClick = { year++ }) { Text("Próximo ano") }
        }
        AlfaSegments(listOf("Despesas", "Receitas"), if (income) 1 else 0) { income = it == 1 }
        Box {
            TextButton(onClick = { choosing = true }) {
                Text(candidates.firstOrNull { it.fixedId == fixedId }?.name ?: "Todas as recorrências")
            }
            DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                DropdownMenuItem(text = { Text("Todas as recorrências") }, onClick = { fixedId = null; choosing = false })
                candidates.forEach { row ->
                    DropdownMenuItem(text = { Text(row.name) }, onClick = { fixedId = row.fixedId; choosing = false })
                }
            }
        }
        if (loaded == null) {
            Text("Carregando realizações…")
        } else {
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Realizado no ano", style = MaterialTheme.typography.labelMedium)
                        Text(formatMoney(totals.total), style = MaterialTheme.typography.headlineSmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Média mensal", style = MaterialTheme.typography.labelMedium)
                        Text(totals.average?.let(::formatMoney) ?: "Indisponível",
                            style = MaterialTheme.typography.titleSmall)
                        Text("${totals.monthly.size} meses com registros", style = MaterialTheme.typography.labelSmall)
                    }
                }
                val largest = totals.monthly.values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
                if (totals.monthly.isNotEmpty()) {
                    ReferenceBalanceTrace((1..12).map { totals.monthly[YearMonth.of(year, it)] ?: 0L }, "Total realizado por mês")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    (1..12).forEach { index ->
                        val month = YearMonth.of(year, index)
                        val cents = totals.monthly[month]
                        val colors = MaterialTheme.colorScheme
                        Surface(
                            onClick = { selection = if (selection == index) 0 else index },
                            modifier = Modifier.weight(1f).semantics {
                                selected = selection == index
                                contentDescription = "${monthLabel(month)}. ${cents?.let(::formatMoney) ?: "Sem registros"}"
                            },
                            color = androidx.compose.ui.graphics.Color.Transparent,
                        ) {
                            Column(Modifier.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.height(18.dp), contentAlignment = Alignment.BottomCenter) {
                                    if (cents != null) Box(Modifier.fillMaxWidth(.7f)
                                         .height(((cents.toDouble() / largest) * 16).dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(colors.primary.copy(alpha = if (selection == index) 1f else .55f)))
                                }
                                Text(monthLabel(month).take(1), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                if (selectedMonth != null) OverviewLine("Realizado no mês", monthLabel(selectedMonth),
                    totals.monthly[selectedMonth]?.let(::formatMoney) ?: "Sem registros")
            }
            if (totals.byMonth.isEmpty()) Text("Nenhuma realização registrada neste recorte.")
            totals.byMonth.toSortedMap(compareByDescending { it }).forEach { (month, entries) ->
                SectionCard {
                    val expanded = selectedMonth == month
                    TextButton(onClick = { selection = if (expanded) 0 else month.monthValue }) {
                        Text("${monthLabel(month)} · ${formatMoney(totals.monthly.getValue(month))}")
                    }
                    if (expanded) entries.forEach { row ->
                        OverviewLine(row.name, row.date.format(transactionDateFormat), formatMoney(row.cents))
                        androidx.compose.material3.FilledTonalButton(onClick = { onOpenDate(row.date) }) { Text("Ver no Extrato") }
                    }
                }
            }
        }
    }
}
