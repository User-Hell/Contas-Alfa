package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import br.com.contasalfa.app.incomeAccent
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import br.com.contasalfa.data.FixedSubscription
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.FixedDraft
import br.com.contasalfa.finance.formatMoney
import java.time.YearMonth

internal const val FIXED_CENTER_ROUTE = "fixed-center"

private enum class FixedKind(val label: String) {
    ALL("Todos"), EXPENSES("Despesas"), INCOME("Receitas"),
}

private enum class FixedStatus { OPEN, ALL, SETTLED }

@Composable
internal fun FixedCenter(
    month: YearMonth,
    items: List<FixedCommitment>,
    onMonth: (YearMonth) -> Unit,
    onBack: () -> Unit,
    onAdd: (FixedDraft) -> Unit,
    fixedRegistration: FixedRegistrationAccess? = null,
    onManage: (FixedCommitment) -> Unit,
    onPaid: (FixedCommitment, Boolean) -> Unit,
    onLimits: () -> Unit,
    onHistory: () -> Unit,
    busy: Boolean,
    onSubscriptions: () -> Unit = {},
    subscriptionIds: Set<String> = emptySet(),
    subscriptions: List<FixedSubscription> = emptyList(),
    onSubscriptionChange: (String, Boolean) -> Unit = { _, _ -> },
    error: String?,
    tools: (() -> Unit)? = null,
) {
    var classic by rememberSaveable { mutableStateOf(false) }
    var kind by rememberSaveable { mutableStateOf(FixedKind.ALL) }
    var status by rememberSaveable { mutableStateOf(FixedStatus.ALL) }
    var creatingIncome by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var expandedId by rememberSaveable(month.toString()) { mutableStateOf<String?>(null) }
    val expenses = items.filter { !it.income && it.displayCompetence == month }
    val income = items.filter { it.income && it.displayCompetence == month }
    val paid = expenses.sumOf { it.paidCents }
    val remaining = expenses.sumOf { it.remainingCents }
    val visible = items.filter { item ->
        (kind == FixedKind.ALL || item.income == (kind == FixedKind.INCOME)) &&
            (status == FixedStatus.ALL || item.settled == (status == FixedStatus.SETTLED))
    }.sortedWith(compareBy<FixedCommitment> { it.due == null }.thenBy { it.due }.thenBy { it.name })
    @Composable fun createActions() {
        FormLabel("Nova recorrência", br.com.contasalfa.app.ArcanumLineIcons.Plus)
        MetricGroup { slot ->
            listOf(false, true).forEach { incoming ->
                val colors = MaterialTheme.colorScheme
                val accent = if (incoming) incomeAccent() else colors.primary
                Surface(onClick = { creatingIncome = incoming; adding = true }, enabled = !busy,
                    modifier = slot.heightIn(min = 52.dp), shape = MaterialTheme.shapes.medium,
                    color = accent.copy(alpha = .12f)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        androidx.compose.material3.Icon(if (incoming) br.com.contasalfa.app.ArcanumLineIcons.Plus
                            else br.com.contasalfa.app.ArcanumLineIcons.Minus, null, tint = accent)
                        Text(if (incoming) "Nova receita" else "Nova conta fixa", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
    FinanceScreen(title = null, referencePalette = ReferencePalette.SWISS) {
        val modules = rememberScreenModules("Total comprometido", "Atalhos", "Recorrências do mês")
        modules.Header("Fixos e recorrências", section = "Compromissos") {
            ReferenceHeader(onBack, tools) { MonthPill(month, true, onMonth) }
        }
        if ((items.isEmpty() && subscriptions.isEmpty()) || 0 !in modules.visible) {
            androidx.compose.material3.FilledTonalButton(onClick = onHistory) { Text("Histórico") }
        }
        if (items.isEmpty() && subscriptions.isEmpty()) {
            ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Calendar, "Sem contas fixas",
                "Cadastre contas e receitas que se repetem.")
            createActions()
            return@FinanceScreen
        }
        if (1 !in modules.visible) createActions()
        val colors = MaterialTheme.colorScheme
        val positive = incomeAccent()
        val outstanding = colors.error
        modules.visible.forEach { index ->
            androidx.compose.runtime.key(index) {
                modules.Block(index) {
                    when (index) {
                        0 -> {
                            FinanceCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Fixos e recorrências", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            androidx.compose.material3.FilledTonalButton(onClick = onHistory,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) { Text("Histórico") }
        }
                                Text("Total comprometido em despesas", style = MaterialTheme.typography.labelMedium)
                                Text(formatMoney(paid + remaining), style = MaterialTheme.typography.headlineMedium)
                                MetricGroup { slot ->
                                    FixedSummaryValue("Em aberto", remaining, outstanding, slot)
                                    FixedSummaryValue("Já pago", paid, positive, slot)
                                    Surface(onClick = { kind = FixedKind.INCOME }, modifier = slot,
                                        shape = MaterialTheme.shapes.medium) {
                                        FixedSummaryValue("A receber", income.sumOf { it.remainingCents }, positive, Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                        1 -> {
                            val active = subscriptions.activeSubscriptions(month)
                            val count = if (active.size == 1) "1 serviço ativo" else "${active.size} serviços ativos"
                            createActions()
                            MetricGroup { slot ->
                                ContextAction(onClick = onSubscriptions, modifier = slot) { Text("Assinaturas") }
                                ContextAction(onClick = onLimits, modifier = slot) { Text("Limites do mês") }
                            }
                            ContextAction(onClick = { classic = !classic }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (classic) "Apresentação por data" else "Apresentação anterior")
                            }
                            if (active.isNotEmpty()) Text("$count · ${formatMoney(active.sumOf { it.monthlyCents })}/mês",
                                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                        2 -> {
                            SectionCard {
                                Text("Recorrências do mês", style = MaterialTheme.typography.titleMedium)
                                var choosingFilters by rememberSaveable { mutableStateOf(false) }
                                val labels = when (kind) {
                                    FixedKind.ALL -> listOf("Em aberto", "Todas", "Concluídas")
                                    FixedKind.EXPENSES -> listOf("Em aberto", "Todas", "Pagas")
                                    FixedKind.INCOME -> listOf("A receber", "Todas", "Recebidas")
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("${kind.label} · ${labels[status.ordinal]}", Modifier.weight(1f),
                                        style = MaterialTheme.typography.labelMedium)
                                    androidx.compose.material3.OutlinedButton(onClick = { choosingFilters = true }) { Text("Filtrar") }
                                }
                                val filtered = kind != FixedKind.ALL || status != FixedStatus.ALL
                                fun resetFilters() {
                                    kind = FixedKind.ALL
                                    status = FixedStatus.ALL
                                }
                                if (choosingFilters) ArcanumSheet(onDismissRequest = { choosingFilters = false },
                                    title = { Text("Filtros de recorrências") },
                                    text = {
                                        AmountLine("Recorrências no recorte", "${visible.size} de ${items.size}",
                                            monthLabel(month), strong = true)
                                        PanelTitle("Tipo",br.com.contasalfa.app.ArcanumLineIcons.List)
                                        AlfaSegments(FixedKind.entries.map { it.label }, kind.ordinal) { kind = FixedKind.entries[it] }
                                        PanelTitle("Situação",br.com.contasalfa.app.ArcanumLineIcons.Check)
                                        AlfaSegments(labels, status.ordinal) { status = FixedStatus.entries[it] }
                                        if (filtered) ContextAction(modifier = Modifier.fillMaxWidth(),
                                            onClick = { resetFilters() }) { Text("Limpar filtros") }
                                    },
                                    confirmButton = { SheetButton(onClick = { choosingFilters = false }) { Text("Concluir") } })
                                if (visible.isEmpty()) {
                                    ArcanumEmptyMessage("Nenhuma recorrência neste recorte.")
                                    if (filtered && items.isNotEmpty()) ArcanumActionRow("Mostrar todas as recorrências") { resetFilters() }
                                }
                                val ordered = if (classic) visible.sortedBy { it.name } else visible
                                ordered.groupBy { it.due }.forEach { (day, group) ->
                                    if (day == null) Text("Sem data", style = MaterialTheme.typography.labelLarge)
                                    group.forEachIndexed { index, item ->
                                        key(item.id, item.competence) {
                                            if (index > 0) androidx.compose.material3.HorizontalDivider()
                                            val key = "${item.id}:${item.competence}"
                                            val expanded = expandedId == key
                                            if (classic) {
                                                Surface(onClick = { expandedId = if (expanded) null else key }, enabled = !busy,
                                                    color = colors.surface) {
                                                    OverviewLine(item.name, item.due?.format(transactionDateFormat).orEmpty(),
                                                        formatMoney(item.paidCents + item.remainingCents))
                                                }
                                                if (expanded) FixedAgendaRow(item, !busy, true, { expandedId = null },
                                                    { checked -> onPaid(item, checked) })
                                            } else FixedAgendaRow(item, !busy, expanded, { expandedId = if (expanded) null else key },
                                                { checked -> onPaid(item, checked) })
                                            if (expanded) {
                                                MovementPanel(monthLabel(item.displayCompetence),
                                                    br.com.contasalfa.app.ArcanumLineIcons.Calendar,
                                                    listOfNotNull("Previsto" to formatMoney(item.plannedCents),
                                                        (if (item.income) "Recebido" else "Pago") to formatMoney(item.paidCents),
                                                        item.paymentDate?.let { "Última movimentação" to it.format(transactionDateFormat) }),
                                                    (if (item.income) "A receber" else "Em aberto") to formatMoney(item.remainingCents))
                                                androidx.compose.material3.FilledTonalButton(modifier = Modifier.fillMaxWidth(),
                                                    enabled = !busy, onClick = { onManage(item) }) { Text("Gerenciar ${item.name}") }
                                                if (!item.income && item.installment == null) {
                                                    val classified = item.seriesId in subscriptionIds
                                                    ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = { onSubscriptionChange(item.seriesId, !classified) }) {
                                                        Text(if (classified) "Remover classificação de assinatura" else "Classificar como assinatura")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
    }
    if (adding) FixedRegistration(fixedRegistration, income = creatingIncome, busy = busy, error = error, close = { adding = false }) {
        adding = false
        onAdd(it)
    }
}

@Composable
private fun FixedCenterLink(title: String, detail: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}


@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FixedAgendaRow(
    item: FixedCommitment, enabled: Boolean, expanded: Boolean, onExpand: () -> Unit, onPaid: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val due = item.due
    val status = when {
        item.settled && item.income -> "Recebida"
        item.settled -> "Pago"
        item.overdue -> "Atrasado"
        item.income -> "A receber"
        else -> "Pendente"
    }
    val ink = when {
        item.overdue && !item.settled -> colors.error
        item.settled -> colors.primary
        else -> colors.onSurfaceVariant
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)
        .background(colors.surfaceContainerLow, MaterialTheme.shapes.large).padding(10.dp)) {
        Surface(onClick = onExpand, enabled = enabled, modifier = Modifier.fillMaxWidth()
            .testTag("occurrence-${item.id}-${item.displayCompetence}"),
            color = androidx.compose.ui.graphics.Color.Transparent) {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (due != null) Surface(shape = MaterialTheme.shapes.medium, color = colors.secondaryContainer) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(due.dayOfMonth.toString(), style = MaterialTheme.typography.titleSmall)
                        Text(due.format(java.time.format.DateTimeFormatter.ofPattern("MMM", java.util.Locale.forLanguageTag("pt-BR")))
                            .trimEnd('.').uppercase(), style = MaterialTheme.typography.labelSmall)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall)
                    if (item.income || item.overdue) Text(monthLabel(item.displayCompetence),
                        style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    Text(status, modifier = Modifier.background(ink.copy(alpha = .09f), MaterialTheme.shapes.small)
                        .padding(horizontal = 7.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = ink)
                }
                Text(if (expanded) "⌃" else "⌄", color = colors.onSurfaceVariant)
            }
        }
        androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 7.dp), color = colors.outlineVariant)
        androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Column(Modifier.padding(end = 8.dp)) {
                Text(if (item.settled) "Realizado" else "Em aberto", style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant)
                Text(formatMoney(if (item.settled) item.paidCents else item.remainingCents),
                    style = MaterialTheme.typography.titleSmall)
            }
            ContextAction(onClick = { onPaid(!item.settled) }, enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp).semantics {
                    contentDescription = if (item.settled) "Reabrir pagamento: ${item.name}" else "Marcar como pago: ${item.name}"
                }) { Text(if (item.settled) "Reabrir" else if (item.income) "Receber" else "Pagar", style = MaterialTheme.typography.labelMedium) }
        }
    }
}


@Composable
private fun FixedSummaryValue(label: String, cents: Long, tint: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(formatMoney(cents), style = MaterialTheme.typography.titleSmall, color = tint)
        }
    }
}
