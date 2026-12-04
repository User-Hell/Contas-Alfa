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
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
import br.com.contasalfa.data.ShoppingRepository
import br.com.contasalfa.finance.CalendarProjectionFilter
import br.com.contasalfa.finance.projectedEvents
import br.com.contasalfa.finance.projectedTrajectory
import br.com.contasalfa.finance.CalendarEventSource
import br.com.contasalfa.finance.CalendarEventType
import br.com.contasalfa.finance.FinancialCalendar
import br.com.contasalfa.finance.FinancialCalendarDay
import br.com.contasalfa.finance.FinancialCalendarEvent
import br.com.contasalfa.finance.dailyCashFlow
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.scheduleAmount
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun CalendarScreen(
    month: YearMonth,
    calendar: FinancialCalendar,
    onMonthChange: (YearMonth) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onOpenEvent: (CalendarEventSource) -> Unit,
    shopping: ShoppingRepository? = null,
    savedProjectionFilter: CalendarProjectionFilter? = null,
    onProjectionFilter: (CalendarProjectionFilter) -> Unit = {},
    habitCategory: String? = null,
    onHabitCategory: (String?) -> Unit = {},
    initialHabits: Boolean = false,
    onOpenDiagnostics: (() -> Unit)? = null,
) {
    val habitState = rememberSaveableStateHolder()
    val today = LocalDate.now()
    val period = calendar.period
    var selectedDate by rememberSaveable(month.toString(), period.startDay) {
        mutableStateOf((if (today in period) today else period.start).toString())
    }
    var view by rememberSaveable { mutableIntStateOf(if (initialHabits) 2 else 0) }
    var chronological by rememberSaveable { mutableStateOf(false) }
    val agenda = view == 0 && chronological
    val flow = view == 1
    val habits = view == 2
    val projections = view == 3
    var localProjectionFilter by rememberSaveable { mutableIntStateOf(0) }
    val projectionFilter = savedProjectionFilter?.ordinal ?: localProjectionFilter
    val filteredCalendar = remember(calendar, projectionFilter) {
        calendar.projectedEvents(CalendarProjectionFilter.entries[projectionFilter])
    }
    val weeks = if (projections) filteredCalendar.weeks else calendar.weeks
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
        CalendarModePicker(view) { view = it }
        if (view == 0) {
            AlfaSegments(listOf("Mês", "Lista cronológica"), if (chronological) 1 else 0) { chronological = it == 1 }
        }
        if (projections) {
            var choosingFilter by rememberSaveable { mutableStateOf(false) }
            Box {
                TextButton(onClick = { choosingFilter = true }) {
                    Text("Eventos projetados · ${CalendarProjectionFilter.entries[projectionFilter].label}")
                }
                androidx.compose.material3.DropdownMenu(expanded = choosingFilter, onDismissRequest = { choosingFilter = false }) {
                    CalendarProjectionFilter.entries.forEach { option ->
                        androidx.compose.material3.DropdownMenuItem(text = { Text(option.label) }, onClick = {
                            localProjectionFilter = option.ordinal
                            onProjectionFilter(option)
                            choosingFilter = false
                        })
                    }
                }
            }
            if (projectionFilter != CalendarProjectionFilter.ALL.ordinal) {
                Text("A trajetória inclui todos os compromissos conhecidos.", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (habits) {
            if (shopping == null) Text("Histórico de aquisições indisponível.")
            else habitState.SaveableStateProvider("calendar-habits") {
                CalendarHabits(shopping, period.start, period.endExclusive, today, day.date, habitCategory, onHabitCategory,
                    onOpenDiagnostics) { values, metric, observed ->
                    SectionCard {
                        CalendarGrid(weeks, day.date, today, realizedOnly = false, habitMetric = metric,
                            habitValues = values, habitsObserved = observed) { selectedDate = it.toString() }
                        CalendarLegend("Intensidade relativa no recorte", MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        } else if (!agenda) SectionCard {
            CalendarGrid(weeks, day.date, today, realizedOnly = flow, projections = projections) {
                selectedDate = it.toString()
            }
            if (projections) {
                CalendarLegend("Receitas previstas", AlfaTokens.Income)
                CalendarLegend("Vencimentos em aberto", MaterialTheme.colorScheme.tertiary)
            } else if (!flow) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
        if (projections) {
            val trajectory = remember(calendar) { calendar.projectedTrajectory() }
            CalendarProjections(
                filteredCalendar, day, trajectory,
                onSelect = { selectedDate = it.toString() },
                onOpenAgenda = {
                    selectedDate = it.toString()
                    chronological = false
                    view = 0
                },
                onOpenEvent = onOpenEvent,
            )
        } else if (agenda) {
            val eventDays = days.filter { it.events.any { event -> !event.includedInInvoice } }
            if (eventDays.isEmpty()) Text("Nenhum evento financeiro neste mês.")
            eventDays.forEach { eventDay ->
                SectionCard {
                    Text(eventDay.date.format(transactionDateFormat), style = MaterialTheme.typography.titleMedium)
                    eventDay.events.filterNot { it.includedInInvoice }.forEach { CalendarEventRow(it, onOpenEvent) }
                    TextButton(onClick = { onOpenDay(eventDay.date) }) { Text("Ver extrato do dia") }
                }
            }
        } else if (!habits) SectionCard {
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
        if (view == 0 && calendar.undated.isNotEmpty()) {
            SectionCard {
                Text("Sem dia de vencimento", style = MaterialTheme.typography.titleMedium)
                calendar.undated.forEach { CalendarEventRow(it, onOpenEvent) }
            }
        }
    }
}

@Composable
private fun CalendarModePicker(selectedMode: Int, onSelect: (Int) -> Unit) {
    Column {
        listOf(listOf("Agenda", "Fluxo financeiro"), listOf("Hábitos de consumo", "Projeções"))
            .forEachIndexed { row, labels ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    labels.forEachIndexed { column, label ->
                        val index = row * 2 + column
                        FilterChip(selectedMode == index, { onSelect(index) }, { Text(label) },
                            modifier = Modifier.weight(1f))
                    }
                }
            }
    }
}

@Composable
internal fun CalendarEventRow(event: FinancialCalendarEvent, onOpenEvent: (CalendarEventSource) -> Unit) {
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
    projections: Boolean,
    habitLabel: String?,
    intensity: Float,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val markers = buildList {
        if (habitLabel != null) return@buildList
        if (projections) {
            if (day.events.any { it.scheduleAmount().income > 0L }) add(AlfaTokens.Income)
            if (day.events.any { it.scheduleAmount().due > 0L }) add(colors.tertiary)
            return@buildList
        }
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
                    habitLabel != null -> habitLabel
                    projections -> "Receitas previstas e vencimentos em aberto."
                    !realizedOnly -> "${day.events.size} eventos financeiros."
                    future -> "Dia futuro."
                    else -> "Entradas ${formatMoney(day.ledger.incomeCents)}. Saídas ${formatMoney(day.ledger.expenseCents)}."
                }
                contentDescription = "${day.date.format(transactionDateFormat)}. $detail"
            },
        shape = MaterialTheme.shapes.small,
        color = when {
            isSelected -> colors.primaryContainer
            intensity > 0f -> androidx.compose.ui.graphics.lerp(colors.surface, colors.tertiaryContainer, intensity)
            else -> colors.surface
        },
    ) {
        Column(
            Modifier.padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(day.date.dayOfMonth.toString(),
                fontWeight = if (today || isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (today) colors.primary else colors.onSurface)
            if (habitLabel != null) {
                Text(habitLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            } else Row(Modifier.width(23.dp).heightIn(min = 7.dp), horizontalArrangement = Arrangement.Center) {
                markers.forEach { color ->
                    Box(Modifier.padding(horizontal = 1.dp).size(3.dp).background(color, CircleShape))
                }
            }
        }
    }
}

@Composable
internal fun CalendarLegend(label: String, color: androidx.compose.ui.graphics.Color) {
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
    projections: Boolean = false,
    habitMetric: HabitMetric? = null,
    habitValues: Map<LocalDate, Long> = emptyMap(),
    habitsObserved: Boolean = false,
    onSelect: (LocalDate) -> Unit,
) {
    val maxHabit = habitValues.values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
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
                        if (cell != null) {
                            val future = cell.date > today
                            val value = habitValues[cell.date] ?: 0L
                            val label = when {
                                habitMetric == null -> null
                                future || !habitsObserved -> "—"
                                habitMetric == HabitMetric.VALUE -> formatMoney(value)
                                else -> value.toString()
                            }
                            CalendarCell(cell, cell.date == selected, cell.date == today, realizedOnly, future,
                                projections, label, (value.toDouble() / maxHabit).toFloat()) { onSelect(cell.date) }
                        }
                    }
                }
            }
        }
    }
}
