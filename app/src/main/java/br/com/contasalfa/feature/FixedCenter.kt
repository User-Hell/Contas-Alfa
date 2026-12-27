package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.TextButton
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
    FinanceScreen(title = null, referencePalette = ReferencePalette.SWISS) {
        val modules = rememberScreenModules("Total comprometido", "Atalhos", "Recorrências do mês")
        modules.Header("Fixos e recorrências", inlineTools = true) {
            ReferenceHeader(onBack, tools) { MonthPill(month, true, onMonth) }
        }
        if ((items.isEmpty() && subscriptions.isEmpty()) || 0 !in modules.visible) {
            androidx.compose.material3.FilledTonalButton(onClick = onHistory) { Text("Histórico") }
        }
        if (items.isEmpty() && subscriptions.isEmpty()) {
            ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Calendar, "Sem contas fixas",
                "Cadastre aluguel, internet e outras contas que se repetem.",
                primaryLabel = "Nova conta fixa", onPrimary = { adding = true })
            return@FinanceScreen
        }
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
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FixedSummaryValue("Em aberto", remaining, outstanding, Modifier.weight(1f))
                                    FixedSummaryValue("Já pago", paid, positive, Modifier.weight(1f))
                                    Surface(onClick = { kind = FixedKind.INCOME }, modifier = Modifier.weight(1f),
                                        shape = MaterialTheme.shapes.medium) {
                                        FixedSummaryValue("A receber", income.sumOf { it.remainingCents }, positive, Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                        1 -> {
                            val active = subscriptions.activeSubscriptions(month)
                            val count = if (active.size == 1) "1 serviço ativo" else "${active.size} serviços ativos"
                            CollectionHeading(br.com.contasalfa.app.ArcanumLineIcons.Repeat,
                                "Fixos", "Nova recorrência", { adding = true })
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PanelAction(onClick = onSubscriptions, modifier = Modifier.weight(1f)) { Text("Assinaturas") }
                                PanelAction(onClick = onLimits, modifier = Modifier.weight(1f)) { Text("Limites do mês") }
                            }
                            PanelAction(onClick = { classic = !classic }, modifier = Modifier.fillMaxWidth()) {
                                DetailLabel(br.com.contasalfa.app.ArcanumLineIcons.Swap,
                                    if (classic) "Apresentação por data" else "Apresentação anterior")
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
                                if (choosingFilters) ArcanumSheet(onDismissRequest = { choosingFilters = false },
                                    title = { Text("Filtros de recorrências") },
                                    text = {
                                        Text("Tipo")
                                        AlfaSegments(FixedKind.entries.map { it.label }, kind.ordinal) { kind = FixedKind.entries[it] }
                                        Text("Situação")
                                        AlfaSegments(labels, status.ordinal) { status = FixedStatus.entries[it] }
                                    },
                                    confirmButton = { SheetButton(onClick = { choosingFilters = false }) { Text("Concluir") } })
                                if (visible.isEmpty()) ArcanumEmptyMessage("Nenhuma recorrência neste recorte.")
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
                                                OverviewLine("Competência", "", monthLabel(item.displayCompetence))
                                                OverviewLine(if (item.income) "Recebido" else "Pago", "", formatMoney(item.paidCents))
                                                OverviewLine(if (item.income) "A receber" else "Em aberto", "", formatMoney(item.remainingCents))
                                                OverviewLine("Previsto", "", formatMoney(item.plannedCents))
                                                item.paymentDate?.let { date -> Text("Última movimentação · ${date.format(transactionDateFormat)}") }
                                                androidx.compose.material3.FilledTonalButton(enabled = !busy, onClick = { onManage(item) }) { Text("Gerenciar ${item.name}") }
                                                if (!item.income && item.installment == null) {
                                                    val classified = item.seriesId in subscriptionIds
                                                    TextButton(enabled = !busy, onClick = { onSubscriptionChange(item.seriesId, !classified) }) {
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
    if (adding) FixedRegistration(fixedRegistration, income = kind == FixedKind.INCOME, busy = busy, error = error, close = { adding = false }) {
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
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Surface(onClick = onExpand, enabled = enabled, modifier = Modifier.weight(1f),
            color = androidx.compose.ui.graphics.Color.Transparent) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (due != null) Surface(Modifier.width(38.dp), shape = MaterialTheme.shapes.medium,
                    color = colors.secondaryContainer) {
                    Column(Modifier.padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(due.dayOfMonth.toString(), style = MaterialTheme.typography.titleSmall)
                        Text(due.format(java.time.format.DateTimeFormatter.ofPattern("MMM", java.util.Locale.forLanguageTag("pt-BR")))
                            .trimEnd('.').uppercase(), style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant)
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall)
                    Text(status, style = MaterialTheme.typography.labelSmall,
                        color = if (item.overdue && !item.settled) colors.error else colors.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatMoney(if (item.settled) item.paidCents else item.remainingCents),
                        style = MaterialTheme.typography.labelLarge)
                    Text(if (expanded) "⌃" else "⌄", color = colors.onSurfaceVariant)
                }
            }
        }
        TextButton(onClick = { onPaid(!item.settled) }, enabled = enabled,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 5.dp),
            modifier = Modifier.semantics {
                contentDescription = if (item.settled) "Reabrir pagamento: ${item.name}" else "Marcar como pago: ${item.name}"
            }) { Text(if (item.settled) "Reabrir" else if (item.income) "Receber" else "Pagar", style = MaterialTheme.typography.labelMedium) }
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
