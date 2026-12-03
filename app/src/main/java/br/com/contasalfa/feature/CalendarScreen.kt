package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.contasalfa.app.AlfaTokens
import br.com.contasalfa.finance.CalendarEventSource
import br.com.contasalfa.finance.CalendarEventType
import br.com.contasalfa.finance.FinancialCalendar
import br.com.contasalfa.finance.FinancialCalendarDay
import br.com.contasalfa.finance.FinancialCalendarEvent
import br.com.contasalfa.finance.dailyCashFlow
import br.com.contasalfa.finance.formatMoney
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun CalendarScreen(
    month: YearMonth,
    calendar: FinancialCalendar,
    onMonthChange: (YearMonth) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onOpenEvent: (CalendarEventSource) -> Unit,
) {
    val today = LocalDate.now()
    val period = calendar.period
    var selectedDate by rememberSaveable(month.toString(), period.startDay) {
        mutableStateOf((if (today in period) today else period.start).toString())
    }
    var view by rememberSaveable { mutableIntStateOf(0) }
    val agenda = view == 1
    val flow = view == 2
    val weeks = calendar.weeks
    val days = weeks.flatten().filterNotNull()
    val day = days.firstOrNull { it.date.toString() == selectedDate } ?: days.first()
    FinanceScreen(title = "Calendário financeiro") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            MonthPill(month, onMonthChange)
            TextButton(onClick = {
                if (today in period) selectedDate = today.toString()
                else onMonthChange(br.com.contasalfa.finance.financialCompetence(today, period.startDay))
            }) { Text("Hoje") }
        }
        AlfaSegments(listOf("Mês", "Agenda", "Fluxo"), view) { view = it }
        if (!agenda) SectionCard {
            CalendarGrid(weeks, day.date, today, realizedOnly = flow) { selectedDate = it.toString() }
            if (!flow) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    CalendarLegend("Entradas recebidas", AlfaTokens.Income)
                    CalendarLegend("Pagamentos", MaterialTheme.colorScheme.primary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    CalendarLegend("Previstos", MaterialTheme.colorScheme.tertiary)
                    CalendarLegend("Atrasados", MaterialTheme.colorScheme.error)
                }
            }
        }
        if (flow) {
            val points = remember(days, today) {
                dailyCashFlow(days.map { it.ledger }, today)
            }
            CalendarCashFlow(points, day.date) { selectedDate = it.toString() }
        }
        if (agenda) {
            val eventDays = days.filter { it.events.any { event -> !event.includedInInvoice } }
            if (eventDays.isEmpty()) Text("Nenhum evento financeiro neste mês.")
            eventDays.forEach { eventDay ->
                SectionCard {
                    Text(eventDay.date.format(transactionDateFormat), style = MaterialTheme.typography.titleMedium)
                    eventDay.events.filterNot { it.includedInInvoice }.forEach { CalendarEventRow(it, onOpenEvent) }
                    TextButton(onClick = { onOpenDay(eventDay.date) }) { Text("Ver extrato do dia") }
                }
            }
        } else SectionCard {
            val label = day.date.format(transactionDateFormat)
            Text("Dia $label", Modifier.testTag("calendar-selected-date"),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            val events = if (flow) day.events.filter {
                day.date <= today && (it.type == CalendarEventType.INCOME_RECEIVED || it.type == CalendarEventType.PAYMENT)
            } else day.events
            if (!flow || day.date <= today) {
                OverviewLine("Entradas recebidas", "", formatMoney(day.ledger.incomeCents))
                OverviewLine("Pagamentos realizados", "", formatMoney(day.ledger.expenseCents))
            }
            if (events.isEmpty()) {
                val message = when {
                    flow && day.date > today -> "Dia futuro sem movimentações observadas."
                    flow -> "Nenhuma movimentação realizada neste dia."
                    else -> "Nenhum evento financeiro neste dia."
                }
                Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                events.forEach { CalendarEventRow(it, onOpenEvent) }
            }
            TextButton(onClick = { onOpenDay(day.date) }) { Text("Ver extrato do dia") }
        }
        if (!flow && calendar.undated.isNotEmpty()) {
            SectionCard {
                Text("Sem dia de vencimento", style = MaterialTheme.typography.titleMedium)
                calendar.undated.forEach { CalendarEventRow(it, onOpenEvent) }
            }
        }
    }
}

@Composable
private fun CalendarEventRow(event: FinancialCalendarEvent, onOpenEvent: (CalendarEventSource) -> Unit) {
    val type = when (event.type) {
        CalendarEventType.EXPECTED_INCOME -> "Entrada prevista"
        CalendarEventType.INCOME_RECEIVED -> "Entrada recebida"
        CalendarEventType.FIXED_DUE -> "Fixo"
        CalendarEventType.INSTALLMENT_DUE -> "Parcela"
        CalendarEventType.INVOICE_DUE -> "Fatura"
        CalendarEventType.PAYMENT -> "Pagamento realizado"
    }
    val detail = buildList {
        add(type)
        event.installment?.let(::add)
        when {
            event.includedInInvoice -> add("Incluída na fatura")
            event.overdue -> add("Em atraso")
            event.remainingCents == 0L -> add("Quitada")
        }
        event.remainingCents?.takeIf { it in 1 until event.amountCents }?.let {
            add("Em aberto ${formatMoney(it)}")
        }
    }.joinToString(" · ")
    val action = when (val source = event.source) {
        is CalendarEventSource.LedgerEntry -> "Abrir lançamento"
        is CalendarEventSource.CardBill -> "Abrir fatura"
        is CalendarEventSource.Statement -> "Detalhes e pagamentos"
        is CalendarEventSource.Commitment -> when {
            event.includedInInvoice && source.item.transactionId != null -> "Detalhes da parcela"
            else -> "Detalhes e pagamentos"
        }
    }
    OverviewLine(event.title, detail, formatMoney(event.amountCents))
    TextButton(
        onClick = { onOpenEvent(event.source) },
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "$action · ${event.title}" },
    ) { Text(action) }
}

@Composable
private fun CalendarCell(
    day: FinancialCalendarDay,
    isSelected: Boolean,
    today: Boolean,
    realizedOnly: Boolean,
    future: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val markers = buildList {
        if (!realizedOnly || !future) {
            if (day.ledger.incomeCents > 0) add(AlfaTokens.Income)
            if (day.ledger.expenseCents > 0) add(if (realizedOnly) colors.error else colors.primary)
        }
        if (!realizedOnly) {
            val scheduled = day.events.filter {
                it.type != CalendarEventType.PAYMENT && it.type != CalendarEventType.INCOME_RECEIVED
            }
            if (scheduled.any { it.overdue }) add(colors.error)
            if (scheduled.any { !it.overdue }) add(colors.tertiary)
        }
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .testTag("calendar-day-${day.date.dayOfMonth}")
            .semantics {
                selected = isSelected
                val detail = when {
                    !realizedOnly -> "${day.events.size} eventos financeiros."
                    future -> "Dia futuro."
                    else -> "Entradas ${formatMoney(day.ledger.incomeCents)}. Saídas ${formatMoney(day.ledger.expenseCents)}."
                }
                contentDescription = "${day.date.format(transactionDateFormat)}. $detail"
            },
        shape = MaterialTheme.shapes.small,
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(day.date.dayOfMonth.toString(),
                fontWeight = if (today || isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (today) colors.primary else colors.onSurface)
            Row(Modifier.width(23.dp).heightIn(min = 7.dp), horizontalArrangement = Arrangement.Center) {
                markers.forEach { color ->
                    Box(Modifier.padding(horizontal = 1.dp).size(3.dp).background(color, CircleShape))
                }
            }
        }
    }
}

@Composable
private fun CalendarLegend(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(7.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun FinancialCalendarGrid(
    weeks: List<List<FinancialCalendarDay?>>,
    selected: LocalDate,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
) = CalendarGrid(weeks, selected, today, realizedOnly = false, onSelect = onSelect)

@Composable
private fun CalendarGrid(
    weeks: List<List<FinancialCalendarDay?>>,
    selected: LocalDate,
    today: LocalDate,
    realizedOnly: Boolean,
    onSelect: (LocalDate) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom").forEach { label ->
            Text(label, Modifier.weight(1f), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        weeks.forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { cell ->
                    Box(Modifier.weight(1f)) {
                        if (cell != null) CalendarCell(cell, cell.date == selected, cell.date == today, realizedOnly, cell.date > today) {
                            onSelect(cell.date)
                        }
                    }
                }
            }
        }
    }
}
