package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.FixedSubscription
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.FixedDraft
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.limitUsageRatio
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
    FinanceScreen(title = null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Voltar") }
            Text("Fixos e recorrências", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { adding = true }) { Text("+ Novo") }
        }
        MonthPill(month, onMonth)
        SectionCard {
            Text("Total comprometido", style = MaterialTheme.typography.labelLarge)
            Text(formatMoney(paid + remaining), style = MaterialTheme.typography.headlineSmall)
            LinearProgressIndicator(progress = { limitUsageRatio(paid, paid + remaining).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth())
            OverviewLine("Pago", "${expenses.count { it.settled }} de ${expenses.size} contas", formatMoney(paid))
            OverviewLine("Em aberto", "", formatMoney(remaining))
            TextButton(onClick = onHistory) { Text("Histórico de recorrências") }
        }
        SectionCard {
            val active = subscriptions.activeSubscriptions(month)
            val count = if (active.size == 1) "1 serviço ativo" else "${active.size} serviços ativos"
            OverviewLine(count, "Custo mensal equivalente", formatMoney(active.sumOf { it.monthlyCents }))
            TextButton(onClick = onSubscriptions) { Text("Assinaturas") }
        }
        SectionCard {
            OverviewLine("Receitas recorrentes", "A receber", formatMoney(income.sumOf { it.remainingCents }))
            TextButton(onClick = { kind = FixedKind.INCOME }) { Text("Filtrar receitas") }
        }
        TextButton(onClick = onLimits) { Text("Limites do mês") }
        SectionCard {
            Text("Recorrências", style = MaterialTheme.typography.titleMedium)
            FilterChipRow(FixedKind.entries.map { it.label }, setOf(kind.ordinal), onSelect = {
                kind = FixedKind.entries[it]
            })
            val labels = when (kind) {
                FixedKind.ALL -> listOf("Em aberto", "Todas", "Concluídas")
                FixedKind.EXPENSES -> listOf("Em aberto", "Todas", "Pagas")
                FixedKind.INCOME -> listOf("A receber", "Todas", "Recebidas")
            }
            FilterChipRow(labels, setOf(status.ordinal), onSelect = { status = FixedStatus.entries[it] })
            if (visible.isEmpty()) Text("Nenhuma recorrência neste recorte.")
            visible.groupBy { it.income }.forEach { (receipt, group) ->
                Text(if (receipt) "Receitas" else "Despesas", style = MaterialTheme.typography.titleSmall)
                group.forEach { item ->
                    key(item.id, item.competence) {
                        val details = listOfNotNull(
                            item.category, item.due?.format(transactionDateFormat), item.details.takeIf { it.isNotBlank() },
                            formatMoney(if (item.settled) item.paidCents else item.remainingCents),
                        ).joinToString(" · ")
                        FixedPaymentRow(item.name, details, item.settled, !busy, { onPaid(item, it) },
                            overdue = item.overdue, onManagePayment = { onManage(item) }, symbol = item.symbol, colorRgb = item.colorRgb)
                        val expanded = expandedId == "${item.id}:${item.competence}"
                        TextButton(onClick = { expandedId = if (expanded) null else "${item.id}:${item.competence}" }) {
                            Text(if (expanded) "Recolher ${item.name}" else "Detalhes de ${item.name}")
                        }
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
    if (adding) FixedDialog(onClose = { adding = false }) {
        adding = false
        onAdd(it)
    }
}
