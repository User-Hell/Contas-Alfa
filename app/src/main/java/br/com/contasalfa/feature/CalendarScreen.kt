package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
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
import androidx.compose.material3.OutlinedTextField
import br.com.contasalfa.finance.CalendarAgendaStatus
import br.com.contasalfa.finance.CALENDAR_LEGACY_CARD
import br.com.contasalfa.finance.filteredEvents
import br.com.contasalfa.finance.parseSettlementMoney
import br.com.contasalfa.data.CalendarPreferences
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.sp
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
    initialDate: LocalDate? = null,
    onOpenDiagnostics: (() -> Unit)? = null,
    context: CalendarPreferences = CalendarPreferences(),
    cards: List<Pair<String, String>> = emptyList(),
    onContext: ((CalendarPreferences) -> CalendarPreferences) -> Unit = {},
    contextError: String? = null,
    back: (() -> Unit)? = null,
    tools: (() -> Unit)? = null,
) {
    val habitState = rememberSaveableStateHolder()
    val today = br.com.contasalfa.DemoEnvironment.today()
    val period = calendar.period
    var selectedDate by rememberSaveable(month.toString(), period.startDay, initialDate?.toString()) {
        mutableStateOf((initialDate?.takeIf { it in period } ?: if (today in period) today else period.start).toString())
    }
    var view by rememberSaveable { mutableIntStateOf(if (initialHabits) 2 else 0) }
    var chronological by rememberSaveable { mutableStateOf(false) }
    var editingFilters by rememberSaveable { mutableStateOf(false) }
    val agenda = view == 0 && chronological
    val flow = view == 1
    val habits = view == 2
    br.com.contasalfa.app.HideTabsOnDetail(habits)
    androidx.activity.compose.BackHandler(enabled = habits && !initialHabits) { view = 0 }
    val projections = view == 3
    var localProjectionFilter by rememberSaveable { mutableIntStateOf(0) }
    val projectionFilter = savedProjectionFilter?.ordinal ?: localProjectionFilter
    val filteredCalendar = remember(calendar, projectionFilter, context.cardId) {
        calendar.filteredEvents(context.cardId, CalendarAgendaStatus.ALL)
            .projectedEvents(CalendarProjectionFilter.entries[projectionFilter])
    }
    val agendaCalendar = remember(calendar, context.cardId, context.agendaStatus) {
        calendar.filteredEvents(context.cardId, context.agendaStatus)
    }
    val weeks = when {
        projections -> filteredCalendar.weeks
        view == 0 -> agendaCalendar.weeks
        else -> calendar.weeks
    }
    val days = weeks.flatten().filterNotNull()
    val day = days.firstOrNull { it.date.toString() == selectedDate } ?: days.first()
    FinanceScreen(title = null, referencePalette = ReferencePalette.CALENDAR) {
        val modules = rememberScreenModules("Panorama e filtros", "Calendário e eventos", "Próximos compromissos", "Sem dia de vencimento")
        modules.Header("Calendário financeiro", section = "Calendário") {
            if (habits) ReferenceHeader({ if (initialHabits && back != null) back() else view = 0 }, tools) {
                Text("Hábitos de consumo", Modifier.testTag("calendar-habits-heading").semantics { selected = view == 2 },
                    style = MaterialTheme.typography.titleMedium)
            } else ReferenceHeader(back, tools) { MonthPill(month, true, onMonthChange) }
        }
        val cardChoices = listOf<Pair<String?, String>>(null to "Todos os cartões") + cards +
            listOf(CALENDAR_LEGACY_CARD to "Fatura legada")
        if (editingFilters && (view == 0 || projections)) {
            ArcanumSheet(
                onDismissRequest = { editingFilters = false },
                title = { Text("Filtros do calendário") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CalendarFilterPicker("Cartão", context.cardId, cardChoices) { card ->
                            onContext { it.copy(cardId = card) }
                        }
                        if (view == 0) {
                            CalendarFilterPicker("Estado", context.agendaStatus,
                                CalendarAgendaStatus.entries.map { it to it.label }) { status ->
                                onContext { it.copy(agendaStatus = status) }
                            }
                        } else {
                            CalendarFilterPicker("Eventos projetados", CalendarProjectionFilter.entries[projectionFilter],
                                CalendarProjectionFilter.entries.map { it to it.label }) { option ->
                                localProjectionFilter = option.ordinal
                                onProjectionFilter(option)
                            }
                            ReadingNote("A trajetória inclui todos os compromissos conhecidos.")
                        }
                    }
                },
                confirmButton = { SheetButton(onClick = { editingFilters = false }) { Text("Fechar") } },
            )
        }
        modules.visible.forEach { index ->
            androidx.compose.runtime.key(index) {
                modules.Block(index) {
                    when (index) {
                        0 -> {
                            if (view == 0) CalendarAgendaPanorama(calendar)
                            if (!habits) CalendarModePicker(view) { view = it }
                            contextError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        }
                        1 -> {
                            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                Column {
                                    Text("Calendário financeiro", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                                    if (view == 0 || projections) Text(
                                        listOf(cardChoices.firstOrNull { it.first == context.cardId }?.second ?: "Cartão indisponível",
                                            if (projections) CalendarProjectionFilter.entries[projectionFilter].label else context.agendaStatus.label
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                ContextAction(modifier=Modifier.weight(1f),onClick = {
                                    if (today in period) selectedDate = today.toString()
                                    else onMonthChange(br.com.contasalfa.finance.financialCompetence(today, period.startDay))
                                }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) { Text("Hoje") }
                                if (view == 0 || projections) {
                                    ContextAction(modifier=Modifier.weight(1f),onClick = { editingFilters = true },
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) { Text("Filtros") }
                                }
                                }
                            }
                            if (view == 0) {
                                AlfaSegments(listOf("Mês", "Lista cronológica"), if (chronological) 1 else 0) { chronological = it == 1 }
                            }
                            if (habits) {
                                if (shopping == null) Text("Histórico de aquisições indisponível.")
                                else habitState.SaveableStateProvider("calendar-habits") {
                                    CalendarHabits(shopping, period.start, period.endExclusive, today, day.date, habitCategory, onHabitCategory,
                                        onOpenDiagnostics, store = context.store, onStore = { store -> onContext { it.copy(store = store) } }) { values, metric, observed ->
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
                                }
                            }
                            if (flow) {
                                val points = remember(days, today) {
                                    dailyCashFlow(days.map { it.ledger }, today)
                                }
                                CalendarCashFlow(points, day.date) { selectedDate = it.toString() }
                            }
                            if (projections) {
                                CalendarOpeningReference(calendar, canEdit = today < period.endExclusive) { cents ->
                                    onContext { it.withOpening(period, cents) }
                                }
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
                                if (eventDays.isEmpty()) ArcanumEmptyMessage("Nenhum evento financeiro neste mês.")
                                eventDays.forEach { eventDay ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Surface(shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.surfaceContainer) {
                                            Column(Modifier.width(42.dp).padding(vertical = 8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(eventDay.date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium)
                                                Text(eventDay.date.format(java.time.format.DateTimeFormatter.ofPattern("EEE",
                                                    java.util.Locale.forLanguageTag("pt-BR"))).trimEnd('.'),
                                                    style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            eventDay.events.filterNot { it.includedInInvoice }.forEach { event ->
                                                androidx.compose.material3.HorizontalDivider()
                                                CalendarEventRow(event, onOpenEvent, compact = true)
                                            }
                                            androidx.compose.material3.OutlinedButton(onClick = { onOpenDay(eventDay.date) }) {
                                                Text("Ver extrato do dia")
                                            }
                                        }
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
                                    ArcanumEmptyMessage(message, br.com.contasalfa.app.ArcanumLineIcons.Calendar)
                                } else {
                                    events.forEach { CalendarEventRow(it, onOpenEvent) }
                                }
                                androidx.compose.material3.FilledTonalButton(onClick = { onOpenDay(day.date) }) { Text("Ver extrato do dia") }
                            }
                                if (view == 0 && !chronological) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    MetricGroup { slot ->
                                        CalendarLegend("Entradas recebidas", AlfaTokens.Income, slot)
                                        CalendarLegend("Pagamentos", MaterialTheme.colorScheme.primary, slot)
                                    }
                                    MetricGroup { slot ->
                                        CalendarLegend("Previstos", MaterialTheme.colorScheme.tertiary, slot)
                                        CalendarLegend("Atrasados", MaterialTheme.colorScheme.error, slot)
                                    }
                                }
                        }
                        2 -> {
                            if (view == 0 && !chronological) {
                                val upcoming = days.asSequence().filter { it.date >= today }.flatMap { item ->
                                    item.events.asSequence().filter { it.scheduleAmount().due > 0L }.map { item.date to it }
                                }.take(4).toList()
                                if (upcoming.isNotEmpty()) {
                                    Text("Próximos compromissos", style = MaterialTheme.typography.titleMedium)
                                    upcoming.forEach { (date, event) ->
                                        Surface(onClick = { onOpenEvent(event.source) }, color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small) {
                                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 2.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically) {
                                                Text(date.format(transactionDateFormat), style = MaterialTheme.typography.labelSmall)
                                                Text(event.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                                Text(formatMoney(event.scheduleAmount().due), style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        3 -> {
                            if (view == 0 && agendaCalendar.undated.isNotEmpty()) {
                                SectionCard {
                                    Text("Sem dia de vencimento", style = MaterialTheme.typography.titleMedium)
                                    agendaCalendar.undated.forEach { CalendarEventRow(it, onOpenEvent) }
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarAgendaPanorama(calendar: FinancialCalendar) {
    val days = calendar.weeks.flatten().filterNotNull()
    val income = days.sumOf { it.ledger.incomeCents }
    val obligations = (days.flatMap { it.events } + calendar.undated).filter {
        !it.includedInInvoice && it.remainingCents != null && when (it.type) {
            CalendarEventType.FIXED_DUE, CalendarEventType.INSTALLMENT_DUE, CalendarEventType.INVOICE_DUE -> true
            else -> false
        }
    }
    val pending = obligations.sumOf { it.scheduleAmount().due }
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), color = lerp(colors.surface, colors.surfaceVariant, .43f),
        shape = MaterialTheme.shapes.large) {
        MetricGroup(Modifier.padding(14.dp)) { slot ->
            Column(slot, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(shape = CircleShape, color = colors.primary.copy(alpha = .10f)) {
                    Text("Panorama do mês", Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium, color = colors.primary)
                }
                Text(calendar.projectionBase?.cents?.let(::formatMoney) ?: "—",
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Recebido: ${formatMoney(income)}", style = MaterialTheme.typography.bodySmall, color = AlfaTokens.Income)
                Text("Em aberto: ${formatMoney(pending)}", style = MaterialTheme.typography.bodySmall, color = colors.tertiary)
                if (obligations.isNotEmpty()) {
                    val paid = obligations.count { it.remainingCents == 0L }
                    Text("$paid de ${obligations.size} compromissos pagos", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun CalendarModePicker(selectedMode: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val modes = listOf("Agenda", "Fluxo diário", "Hábitos", "Projeções")
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        modes.chunked(2).forEachIndexed { row, labels ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                labels.forEachIndexed { cell, label ->
                    val index = row * 2 + cell
                    val active = index == selectedMode
                    Surface(
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("calendar-mode-$index")
                            .selectable(active, role = Role.RadioButton, onClick = { onSelect(index) }),
                        shape = MaterialTheme.shapes.extraSmall,
                        color = if (active) colors.primary else colors.surfaceContainerHigh,
                        contentColor = if (active) colors.onPrimary else colors.onSurface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant),
                    ) {
                        Box(Modifier.padding(horizontal = 7.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CalendarEventRow(event: FinancialCalendarEvent, onOpenEvent: (CalendarEventSource) -> Unit) =
    CalendarEventRow(event, onOpenEvent, compact = false)

@Composable
private fun CalendarEventRow(event: FinancialCalendarEvent, onOpenEvent: (CalendarEventSource) -> Unit, compact: Boolean) {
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
    if (compact) {
        Surface(onClick = { onOpenEvent(event.source) },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "$action · ${event.title}" },
            color = MaterialTheme.colorScheme.background) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(event.title, style = MaterialTheme.typography.titleSmall)
                    Text(detail, style = MaterialTheme.typography.labelSmall,
                        color = if (event.overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(formatMoney(event.amountCents), style = MaterialTheme.typography.labelLarge)
            }
        }
        return
    }
    OverviewLine(event.title, detail, formatMoney(event.amountCents))
    ContextAction(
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
    habitMode: Boolean,
    habitLabel: String?,
    intensity: Float,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val markers = buildList {
        if (habitMode) return@buildList
        if (projections) {
            if (day.events.any { it.scheduleAmount().income > 0L }) add(AlfaTokens.Income)
            if (day.events.any { it.scheduleAmount().due > 0L }) add(colors.tertiary)
            return@buildList
        }
        if (!realizedOnly || !future) {
            if (day.ledger.incomeCents > 0) add(AlfaTokens.Income)
            if (day.ledger.expenseCents > 0) add(colors.error)
        }
        if (!realizedOnly) {
            val scheduled = day.events.filter {
                it.type != CalendarEventType.PAYMENT && it.type != CalendarEventType.INCOME_RECEIVED
            }
            scheduled.forEach { event ->
                add(when {
                    event.type == CalendarEventType.EXPECTED_INCOME -> AlfaTokens.Income
                    event.overdue || event.type == CalendarEventType.INVOICE_DUE -> colors.error
                    else -> colors.tertiary
                })
            }
        }
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp)
            .testTag("calendar-day-${day.date.dayOfMonth}")
            .semantics {
                selected = isSelected
                val detail = when {
                    habitMode -> habitLabel.orEmpty()
                    projections -> "Receitas previstas e vencimentos em aberto."
                    !realizedOnly -> "${day.events.size} eventos financeiros."
                    future -> "Dia futuro."
                    else -> "Entradas ${formatMoney(day.ledger.incomeCents)}. Saídas ${formatMoney(day.ledger.expenseCents)}."
                }
                contentDescription = "${day.date.format(transactionDateFormat)}. $detail"
            },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        border = when {
            isSelected && habitMode -> androidx.compose.foundation.BorderStroke(2.dp, colors.onSurface)
            today && !isSelected -> androidx.compose.foundation.BorderStroke(1.dp, colors.primary)
            else -> null
        },
        color = when {
            isSelected && !habitMode -> colors.primary
            intensity > 0f -> lerp(colors.surface, colors.tertiaryContainer, intensity)
            !habitMode -> colors.surfaceVariant
            else -> colors.surface
        },
    ) {
        Column(
            Modifier.padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(day.date.dayOfMonth.toString(),
                fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 16.sp,
                color = if (isSelected && !habitMode) colors.onPrimary else if (today) colors.primary else colors.onSurface)
            if (habitLabel != null) {
                Text(habitLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            } else if (!habitMode) Row(Modifier.width(23.dp).padding(top = 3.dp).heightIn(min = 5.dp), horizontalArrangement = Arrangement.Center) {
                markers.distinct().forEach { color ->
                    Box(Modifier.padding(horizontal = 1.dp).size(5.dp).background(color, CircleShape))
                }
            }
        }
    }
}

@Composable
internal fun CalendarLegend(label: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
        listOf("D", "S", "T", "Q", "Q", "S", "S").forEach { label ->
            Text(label, Modifier.weight(1f), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val dates = weeks.flatten().filterNotNull()
        val offset = dates.firstOrNull()?.date?.dayOfWeek?.value?.rem(7) ?: 0
        (List<FinancialCalendarDay?>(offset) { null } + dates).chunked(7).forEach { cells ->
            val week = cells + List<FinancialCalendarDay?>(7 - cells.size) { null }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { cell ->
                    Box(Modifier.weight(1f)) {
                        if (cell != null) {
                            val future = cell.date > today
                            val value = habitValues[cell.date] ?: 0L
                            val label = when {
                                habitMetric == null || future || !habitsObserved || value == 0L -> null
                                habitMetric == HabitMetric.VALUE -> formatMoney(value)
                                else -> value.toString()
                            }
                            CalendarCell(cell, cell.date == selected, cell.date == today, realizedOnly, future,
                                projections, habitMetric != null, label, (value.toDouble() / maxHabit).toFloat()) { onSelect(cell.date) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun <T> CalendarFilterPicker(
    label: String,
    selected: T,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    Box {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ArcanumActionRow(options.firstOrNull { it.first == selected }?.second ?: "Seleção indisponível") { choosing = true }
        }
        androidx.compose.material3.DropdownMenu(choosing, { choosing = false }) {
            options.forEach { (value, text) ->
                androidx.compose.material3.DropdownMenuItem(
                    modifier = Modifier.semantics { this.selected = selected == value },
                    text = { Text(text, fontWeight = if (selected == value) FontWeight.Bold else FontWeight.Normal) },
                    trailingIcon = { if (selected == value) Text("✓", color = MaterialTheme.colorScheme.primary) }, onClick = {
                    choosing = false
                    onSelect(value)
                })
            }
        }
    }
}

@Composable
private fun CalendarOpeningReference(calendar: FinancialCalendar, canEdit: Boolean, onSave: (Long?) -> Unit) {
    val period = calendar.period
    val opening = calendar.confirmedOpeningCents
    var editing by rememberSaveable(period.start.toString(), period.startDay) { mutableStateOf(false) }
    var input by rememberSaveable(period.start.toString(), period.startDay) { mutableStateOf("") }
    SectionCard {
        OverviewLine("Saldo inicial de referência", period.start.format(transactionDateFormat),
            opening?.let(::formatMoney) ?: "Sem valor informado")
        if (canEdit) {
            ContextAction(modifier = Modifier.fillMaxWidth(), onClick = {
                input = opening?.let { (if (it < 0L) "-" else "") + moneyInput(kotlin.math.abs(it)) }.orEmpty()
                editing = true
            }) { Text(if (opening == null) "Informar saldo inicial" else "Editar saldo inicial") }
        } else Text("Competência encerrada.")
    }
    if (editing && canEdit) {
        val signed = input.trim()
        val amount = parseSettlementMoney(signed.removePrefix("-"))?.let { if (signed.startsWith('-')) -it else it }
        ArcanumSheet(
            onDismissRequest = { editing = false },
            title = { Text("Saldo inicial de referência") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AmountLine("Antes das movimentações", period.start.format(transactionDateFormat),
                        opening?.let { "Referência atual · ${formatMoney(it)}" }.orEmpty())
                    ReadingNote("Informe o saldo livre de reservas. Use o sinal − para saldo negativo.")
                    OutlinedTextField(input, { input = it.take(22) }, label = { Text("Saldo em R$") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        isError = input.isNotBlank() && amount == null)
                    if (amount != null) AmountLine("Nova referência", formatMoney(amount), strong = true)
                    else if (input.isNotBlank()) ReadingNote("Confira o valor. Exemplo: -120,50", warning = true)
                    if (opening != null) ContextAction(modifier = Modifier.fillMaxWidth(), onClick = { onSave(null); editing = false }) { Text("Remover referência") }
                }
            },
            confirmButton = { SheetButton(enabled = amount != null, onClick = { onSave(amount); editing = false }) { Text("Confirmar") } },
            dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth(), onClick = { editing = false }) { Text("Cancelar") } },
        )
    }
}
