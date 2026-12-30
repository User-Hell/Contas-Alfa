package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.contasalfa.app.AlfaTokens
import br.com.contasalfa.finance.CalendarConcentration
import br.com.contasalfa.finance.CalendarTrajectory
import br.com.contasalfa.finance.CalendarEventSource
import br.com.contasalfa.finance.FinancialCalendar
import br.com.contasalfa.finance.FinancialCalendarDay
import br.com.contasalfa.finance.calendarConcentration
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.hasScheduledAmount
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val shortDate = DateTimeFormatter.ofPattern("dd/MM")

@Composable
internal fun CalendarProjections(
    calendar: FinancialCalendar,
    day: FinancialCalendarDay,
    trajectory: CalendarTrajectory?,
    onSelect: (LocalDate) -> Unit,
    onOpenAgenda: (LocalDate) -> Unit,
    onOpenEvent: (CalendarEventSource) -> Unit,
) {
    if (trajectory != null) {
        CalendarCashFlow(trajectory.points, day.date, projection = trajectory, onSelect = onSelect)
    } else SectionCard {
        PanelTitle("Trajetória projetada",br.com.contasalfa.app.ArcanumLineIcons.Trend)
        ReadingNote("A trajetória requer saldo inicial informado ou movimentações na competência em curso.")
    }
    val period = calendar.period
    val intervals = remember(calendar) {
        calendarConcentration(period.start, period.endExclusive,
            calendar.weeks.flatten().filterNotNull().flatMap { it.events })
    }
    val active = intervals.indexOfFirst { day.date in it.start..it.end }.coerceAtLeast(0)
    val selected = intervals[active]
    val max = intervals.maxOf { maxOf(it.income, it.due) }.coerceAtLeast(1L).toDouble()
    val expenses = MaterialTheme.colorScheme.error
    val axis = MaterialTheme.colorScheme.outline
    SectionCard {
        PanelTitle("Concentração de compromissos",br.com.contasalfa.app.ArcanumLineIcons.Calendar)
        ReadingNote("Receitas previstas e vencimentos em aberto na competência. Gastos variáveis futuros ficam fora deste recorte.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            intervals.forEachIndexed { i, interval ->
                val dates = "${interval.start.format(shortDate)} a ${interval.end.format(shortDate)}"
                Surface(
                    onClick = { onSelect(interval.start) },
                    modifier = Modifier.weight(1f).semantics {
                        this.selected = i == active
                        contentDescription = "Semana ${i + 1}, $dates. Receitas ${formatMoney(interval.income)}. Vencimentos ${formatMoney(interval.due)}."
                    },
                    color = if (active == i) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Sem. ${i + 1}", style = MaterialTheme.typography.labelSmall)
                        Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.BottomCenter) {
                            Box(Modifier.fillMaxWidth(.56f).height((36 * interval.income / max).dp).background(AlfaTokens.Income))
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(axis))
                        Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.TopCenter) {
                            Box(Modifier.fillMaxWidth(.56f).height((36 * interval.due / max).dp).background(expenses))
                        }
                        Text("${interval.start.format(shortDate)}\n${interval.end.format(shortDate)}",
                            textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        CalendarLegend("Receitas previstas", AlfaTokens.Income)
        CalendarLegend("Vencimentos em aberto", expenses)
        Text("Semana ${active + 1} · ${selected.start.format(transactionDateFormat)} a ${selected.end.format(transactionDateFormat)}",
            style = MaterialTheme.typography.titleSmall)
        OverviewLine("Receitas previstas", "", formatMoney(selected.income))
        OverviewLine("Vencimentos em aberto", "", formatMoney(selected.due))
        OverviewLine("Diferença no intervalo", "", formatMoney(selected.difference))
        when {
            selected.events.isEmpty() -> Text("Nenhum compromisso em aberto ou receita prevista no intervalo.")
            selected.income == 0L -> Text("Há vencimentos sem receitas previstas no intervalo. A diferença não expressa o saldo disponível.")
        }
        selected.events.mapNotNull { it.date }.distinct().forEach { date ->
            androidx.compose.material3.FilledTonalButton(onClick = { onOpenAgenda(date) }) { Text("Ver ${date.format(transactionDateFormat)} na agenda") }
        }
    }
    SectionCard {
        Text("Dia ${day.date.format(transactionDateFormat)}", style = MaterialTheme.typography.titleMedium)
        val events = day.events.filter { it.hasScheduledAmount() }
        if (events.isEmpty()) {
            Text("Nenhuma receita prevista ou vencimento em aberto neste dia.")
        } else {
            val totals = CalendarConcentration(day.date, day.date, events)
            OverviewLine("Receitas previstas no dia", "", formatMoney(totals.income))
            OverviewLine("Valor em aberto no dia", "", formatMoney(totals.due))
            events.forEach { CalendarEventRow(it, onOpenEvent) }
        }
        val undated = calendar.undated.count { it.hasScheduledAmount() }
        if (undated > 0) Text("$undated compromisso(s) sem data ficam fora do gráfico.")
    }
}
