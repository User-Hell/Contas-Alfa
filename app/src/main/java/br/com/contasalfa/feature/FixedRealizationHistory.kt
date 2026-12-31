package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
        AlfaSegments(listOf("Mensal", "Anual"), if (monthly) 0 else 1) { monthly = it == 0 }
        AlfaSegments(listOf("Despesas", "Receitas"), if (income) 1 else 0) { income = it == 1 }
        if (monthly) {
            val period = YearMonth.of(year, focus)
            val payments = fixedHistoryTotals(rows, income, null).byMonth[period].orEmpty().sortedBy { it.date }
            FinanceCard {
                PeriodStepper(monthControlLabel(period),"Mês anterior","Mês seguinte",year>1 || focus>1,
                period < br.com.contasalfa.DemoEnvironment.month(),
                {if(focus==1){focus=12;year--}else focus--},
                {if(focus==12){focus=1;year++}else focus++})
                if (loaded == null) ReferenceLoading()
                else if (payments.isEmpty()) ArcanumEmptyMessage(if (income) "Nenhum recebimento neste mês." else "Nenhum pagamento neste mês.")
                else {
                    val daily = payments.groupBy { it.date }.values.map { day -> day.sumOf { it.cents } }
                    val points = daily.runningFold(0L) { sum, value -> sum + value }
                    MovementPanel(monthLabel(period), br.com.contasalfa.app.ArcanumLineIcons.Calendar,
                        listOf("Movimentos" to payments.size.toString(), "Dias com registros" to daily.size.toString()),
                        (if (income) "Recebido no mês" else "Pago no mês") to formatMoney(points.last()))
                    if (daily.size > 1) ReferenceBalanceTrace(points, "Realizado por dia no mês")
                }
            }
            if (loaded != null && payments.isNotEmpty()) {
                FinanceCard {
                    Text(if (income) "Recebimentos registrados" else "Pagamentos registrados", style = MaterialTheme.typography.titleMedium)
                    payments.forEach { payment ->
                        Surface(onClick = { onOpenDate(payment.date) }, color = MaterialTheme.colorScheme.surface) {
                            OverviewLine(payment.name, payment.date.format(transactionDateFormat), formatMoney(payment.cents))
                        }
                    }
                }
            }
            ContextAction(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Voltar a Fixos") }
            return@FinanceScreen
        }
        PeriodStepper(year.toString(),"Ano anterior","Próximo ano",year>1,year < br.com.contasalfa.DemoEnvironment.today().year,{year--},{year++})
        Box {
            ContextAction(onClick = { choosing = true }) {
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
                MovementPanel("Realizado no ano", br.com.contasalfa.app.ArcanumLineIcons.Trend,
                    listOf("Média mensal" to (totals.average?.let(::formatMoney) ?: "Indisponível"),
                        "Meses com registros" to totals.monthly.size.toString()),
                    year.toString() to formatMoney(totals.total))
                val largest = totals.monthly.values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
                val palette = MaterialTheme.colorScheme
                (1..12).chunked(if (compactTextSpace()) 3 else 4).forEach { group ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        group.forEach { index ->
                            val month = YearMonth.of(year, index)
                            val cents = totals.monthly[month]
                            val active = selection == index
                            Surface(onClick = { selection = if (active) 0 else index },
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp).semantics {
                                    selected = active
                                    contentDescription = "${monthLabel(month)}. ${cents?.let(::formatMoney) ?: "Sem registros"}"
                                }, shape = RoundedCornerShape(12.dp),
                                color = if (active) palette.primaryContainer else palette.surfaceContainerHigh) {
                                Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Text(monthLabel(month).take(3), style = MaterialTheme.typography.labelLarge)
                                    androidx.compose.material3.LinearProgressIndicator(
                                        progress = { ((cents ?: 0L).toDouble() / largest).toFloat().coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(5.dp))
                                }
                            }
                        }
                    }
                }
                if (selectedMonth != null) OverviewLine("Realizado no mês", monthLabel(selectedMonth),
                    totals.monthly[selectedMonth]?.let(::formatMoney) ?: "Sem registros")
            }
            if (totals.byMonth.isEmpty()) ArcanumEmptyMessage("Nenhuma realização registrada neste recorte.")
            totals.byMonth.toSortedMap(compareByDescending { it }).forEach { (month, entries) ->
                SectionCard {
                    val expanded = selectedMonth == month
                    ContextAction(onClick = { selection = if (expanded) 0 else month.monthValue }) {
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
