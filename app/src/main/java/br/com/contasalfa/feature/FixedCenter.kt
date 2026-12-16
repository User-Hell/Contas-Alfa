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
) {
    var kind by rememberSaveable { mutableStateOf(FixedKind.ALL) }
    var status by rememberSaveable { mutableStateOf(FixedStatus.OPEN) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var expandedId by rememberSaveable(month.toString()) { mutableStateOf<String?>(null) }
    val expenses = items.filter { !it.income && it.displayCompetence == month }
    val income = items.filter { it.income && it.displayCompetence == month }
    val paid = expenses.sumOf { it.paidCents }
    val remaining = expenses.sumOf { it.remainingCents }
    val visible = items.filter { item ->
        (kind == FixedKind.ALL || item.income == (kind == FixedKind.INCOME)) &&
            (status == FixedStatus.ALL || item.settled == (status == FixedStatus.SETTLED))
    }.sortedWith(compareBy<FixedCommitment> { it.settled }.thenBy { it.due == null }.thenBy { it.due })
    FinanceScreen(title = null, referencePalette = ReferencePalette.SWISS) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ArcanumBackButton(onClick = onBack)
            Text("Fixos e recorrências", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (items.isNotEmpty()) TextButton(onClick = { adding = true }) { Text("+ Novo") }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { MonthPill(month, onMonth) }
            TextButton(onClick = onHistory,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) { Text("Histórico") }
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
        Surface(Modifier.fillMaxWidth(), color = lerp(colors.surfaceContainer, colors.primary, .08f),
            shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Total comprometido", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant)
                    Text(formatMoney(paid + remaining), style = MaterialTheme.typography.headlineSmall)
                }
                Row(Modifier.fillMaxWidth().height(7.dp).clip(MaterialTheme.shapes.small)
                    .background(colors.surfaceContainerHighest),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (paid > 0L) Box(Modifier.weight(paid.toFloat()).height(7.dp).background(positive))
                    if (remaining > 0L) Box(Modifier.weight(remaining.toFloat()).height(7.dp).background(outstanding))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Pago", style = MaterialTheme.typography.labelMedium)
                        Text(formatMoney(paid), style = MaterialTheme.typography.labelLarge, color = positive)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Em aberto", style = MaterialTheme.typography.labelMedium)
                        Text(formatMoney(remaining), style = MaterialTheme.typography.labelLarge, color = outstanding)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Progresso", style = MaterialTheme.typography.labelMedium)
                        Text("${expenses.count { it.settled }} de ${expenses.size} pagas",
                            style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        val active = subscriptions.activeSubscriptions(month)
        val count = if (active.size == 1) "1 serviço ativo" else "${active.size} serviços ativos"
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FixedCenterLink("Filtrar receitas", "${formatMoney(income.sumOf { it.remainingCents })} a receber",
                Modifier.width(156.dp)) { kind = FixedKind.INCOME }
            FixedCenterLink("Assinaturas", "$count · ${formatMoney(active.sumOf { it.monthlyCents })}/mês",
                Modifier.width(172.dp), onSubscriptions)
            FixedCenterLink("Limites do mês", "Orçamento por categoria", Modifier.width(166.dp), onLimits)
        }
        SectionCard {
            Text("Recorrências", style = MaterialTheme.typography.titleMedium)
            var choosingStatus by rememberSaveable { mutableStateOf(false) }
            val labels = when (kind) {
                FixedKind.ALL -> listOf("Em aberto", "Todas", "Concluídas")
                FixedKind.EXPENSES -> listOf("Em aberto", "Todas", "Pagas")
                FixedKind.INCOME -> listOf("A receber", "Todas", "Recebidas")
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FixedKind.entries.forEach { option ->
                        androidx.compose.material3.FilterChip(kind == option, { kind = option },
                            { Text(option.label, maxLines = 1) })
                    }
                }
                Box {
                    androidx.compose.material3.OutlinedButton(onClick = { choosingStatus = true }) {
                        Text("${labels[status.ordinal]} ▾")
                    }
                    androidx.compose.material3.DropdownMenu(choosingStatus, { choosingStatus = false }) {
                        labels.forEachIndexed { index, label ->
                            androidx.compose.material3.DropdownMenuItem(text = { Text(label) }, onClick = {
                                status = FixedStatus.entries[index]
                                choosingStatus = false
                            })
                        }
                    }
                }
            }
            if (visible.isEmpty()) ArcanumEmptyMessage("Nenhuma recorrência neste recorte.")
            visible.groupBy { it.income }.forEach { (receipt, group) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (receipt) "Receitas" else "Despesas", style = MaterialTheme.typography.labelLarge)
                    Text(group.size.toString(), style = MaterialTheme.typography.labelMedium)
                }
                group.forEachIndexed { index, item ->
                    key(item.id, item.competence) {
                        if (index > 0) androidx.compose.material3.HorizontalDivider()
                        val key = "${item.id}:${item.competence}"
                        val expanded = expandedId == key
                        FixedAgendaRow(item, !busy, expanded, { expandedId = if (expanded) null else key },
                            { checked -> onPaid(item, checked) })
                        if (expanded) {
                            OverviewLine("Competência", "", monthLabel(item.displayCompetence))
                            OverviewLine(if (item.income) "Recebido" else "Pago", "", formatMoney(item.paidCents))
                            OverviewLine(if (item.income) "A receber" else "Em aberto", "", formatMoney(item.remainingCents))
                            OverviewLine("Previsto", "", formatMoney(item.plannedCents))
                            item.paymentDate?.let { date -> Text("Última movimentação · ${date.format(transactionDateFormat)}") }
                            TextButton(enabled = !busy, onClick = { onManage(item) }) { Text("Gerenciar ${item.name}") }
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
                    color = colors.surfaceContainerLowest) {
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
        androidx.compose.material3.Checkbox(item.settled, onPaid, enabled = enabled,
            modifier = Modifier.semantics {
                contentDescription = if (item.settled) "Reabrir pagamento: ${item.name}" else "Marcar como pago: ${item.name}"
            })
    }
}
