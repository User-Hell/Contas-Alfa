package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.FixedDraft
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.FixedSubscription
import br.com.contasalfa.finance.formatMoney
import java.time.YearMonth

internal const val SUBSCRIPTIONS_ROUTE = "fixed-subscriptions"

@Composable
internal fun SubscriptionsScreen(
    services: List<FixedSubscription>, month: YearMonth, busy: Boolean, error: String?,
    onBack: () -> Unit, onAdd: (FixedDraft) -> Unit, onManage: (FixedCommitment) -> Unit,
    onEnd: (String) -> Unit, onResume: (String) -> Unit, onHistory: () -> Unit,
    fixedRegistration: FixedRegistrationAccess? = null,
) {
    var annual by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var ending by rememberSaveable { mutableStateOf<String?>(null) }
    val active = services.activeSubscriptions(month).sortedBy { it.next?.due }
    val visible = when (filter) {
        0 -> active
        2 -> services - active.toSet()
        else -> services
    }
    val upcoming = active.mapNotNull { it.next }.filter { it.due != null }.sortedBy { it.due }
    FinanceScreen(title = null, referencePalette = ReferencePalette.SWISS) {
        val modules = rememberScreenModules("Custo das assinaturas", "Próxima cobrança", "Seus serviços")
        modules.Header("Assinaturas", section = "Recorrências") {
            ArcanumInternalHeader("Assinaturas", onBack, if (services.isNotEmpty() && !busy) ({ adding = true }) else null)
        }
        if (services.isEmpty()) {
            ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Calendar, "Nenhuma assinatura",
                "Cadastre streaming, apps e planos para ver quanto custam por mês.",
                primaryLabel = "Nova assinatura", onPrimary = if (!busy) ({ adding = true }) else null)
            return@FinanceScreen
        }
        val colors = MaterialTheme.colorScheme
        modules.visible.forEach { index ->
            androidx.compose.runtime.key(index) {
                modules.Block(index) {
                    when (index) {
                        0 -> {
                            SectionCard {
                                PanelTitle("Custo recorrente",br.com.contasalfa.app.ArcanumLineIcons.Repeat) {
                                    ContextAction(onClick = onHistory) { Text("Histórico") }
                                }
                                val monthly = active.sumOf { it.monthlyCents }
                                val yearly = active.sumOf { it.annualCents }
                                OverviewLine(if (annual) "Equivalente anual" else "Total da competência", "",
                                    formatMoney(if (annual) yearly else monthly),total=true)
                                if (active.isEmpty()) ArcanumEmptyMessage("Sem assinaturas ativas nesta competência.")
                                else SubscriptionCostBreakdown(active, annual)
                            }
                        }
                        1 -> {
                            SectionCard {
                                Text("Próximas cobranças", style = MaterialTheme.typography.titleMedium)
                                if (upcoming.isEmpty()) ArcanumEmptyMessage("Nenhuma cobrança prevista.")
                                upcoming.forEachIndexed { i, item ->
                                    if (i != 0) HorizontalDivider()
                                    val due = checkNotNull(item.due)
                                    val service = active.firstOrNull { it.next == item }
                                    val cycle = when {
                                        service?.intervalDays == 7 -> "Semanal"
                                        service?.intervalDays == 14 -> "Quinzenal"
                                        service?.intervalMonths == 1 -> "Mensal"
                                        else -> due.format(transactionDateFormat)
                                    }
                                    Row(Modifier.fillMaxWidth().clickable(enabled = !busy) { onManage(item) },
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Surface(shape = MaterialTheme.shapes.medium, color = colors.surfaceVariant) {
                                            Column(Modifier.padding(9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(due.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium)
                                                Text(monthLabel(YearMonth.from(due)).take(3).uppercase(), style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(item.name, style = MaterialTheme.typography.titleSmall)
                                            Text(cycle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                            if (compactTextSpace()) Text(formatMoney(item.remainingCents),
                                                style = MaterialTheme.typography.titleSmall, color = colors.primary)
                                        }
                                        if (!compactTextSpace()) Text(formatMoney(item.remainingCents), style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                                androidx.compose.material3.Button(modifier = Modifier.fillMaxWidth(), onClick = { adding = true }, enabled = !busy) { Text("Cadastrar recorrência") }
                            }
                        }
                        2 -> {
                            AlfaSegments(listOf("Mensal", "Anual"), if (annual) 1 else 0) { annual = it == 1 }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                Text("Seus serviços", style = MaterialTheme.typography.titleMedium)
                                Text(visible.size.toString(), style = MaterialTheme.typography.labelLarge,
                                    color = colors.onSurfaceVariant)
                            }
                            AlfaSegments(listOf("Ativas", "Todas", "Encerradas"), filter) { filter = it }
                            if (visible.isEmpty()) ArcanumEmptyMessage("Nenhuma assinatura neste recorte.")
                            if (visible.isNotEmpty()) SectionCard {
                                visible.forEachIndexed { index, item ->
                                    if (index != 0) HorizontalDivider()
                                    val expanded = opened == item.id
                                    val subtitle = listOfNotNull(item.category, when {
                                        item.endsBefore != null && item.endsBefore > month -> "Encerramento agendado · ${monthLabel(item.endsBefore)}"
                                        item.endsBefore != null -> "Encerrada desde ${monthLabel(item.endsBefore)}"
                                        item.intervalDays == 7 -> "Semanal"
                                        item.intervalDays == 14 -> "Quinzenal"
                                        item.intervalMonths == 1 -> "Mensal"
                                        else -> "A cada ${item.intervalMonths} meses"
                                    }, item.next?.due?.takeIf { item in active }?.let { "Próxima: ${it.format(transactionDateFormat)}" })
                                        .joinToString(" · ")
                                    OverviewLine(item.name, subtitle, formatMoney(item.occurrenceCents), total = false)
                                    ContextAction(modifier = Modifier.fillMaxWidth().testTag("subscription-details-${item.id}"), onClick = { opened = item.id.takeUnless { expanded } }) {
                                        Text(if (expanded) "Recolher detalhes" else "Detalhes")
                                    }
                                    if (expanded) {
                                        MovementPanel("Custo equivalente", br.com.contasalfa.app.ArcanumLineIcons.Calendar,
                                            listOf("Por mês" to formatMoney(item.monthlyCents)),
                                            "Equivalente anual" to formatMoney(item.annualCents))
                                        item.next?.let { next ->
                                            androidx.compose.material3.FilledTonalButton(modifier = Modifier.fillMaxWidth(),
                                                enabled = !busy, onClick = { onManage(next) }) { Text("Gerenciar cobrança") }
                                        }
                                        ArcanumActionRow("Histórico", onHistory)
                                        if (item.endsBefore == null) androidx.compose.material3.OutlinedButton(
                                            modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = { ending = item.id }
                                        ) { Text("Encerrar assinatura", color = if (busy) colors.onSurfaceVariant else colors.error) }
                                        else ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy,
                                            onClick = { onResume(item.id) }) {
                                            Text(if (item.endsBefore > month) "Desfazer encerramento" else "Reativar assinatura")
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
        androidx.compose.material3.OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth()) {
            Text("Histórico de recorrências")
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (adding) FixedRegistration(fixedRegistration, subscription = true, busy = busy, error = error, close = { adding = false }) {
        adding = false
        onAdd(it)
    }
    services.firstOrNull { it.id == ending && it.endsBefore == null }?.let { service ->
        ArcanumSheet(onDismissRequest = { ending = null },
            title = { Text("Encerrar assinatura?") },
            text = {
                MovementPanel(service.name, br.com.contasalfa.app.ArcanumLineIcons.Calendar,
                    listOf("Por cobrança" to formatMoney(service.occurrenceCents)),
                    "Sem previsão a partir de" to monthLabel(month.plusMonths(1)))
                ReadingNote("Para cancelar o serviço, fale com o fornecedor. Aqui termina apenas a previsão.")
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            },
            confirmButton = { SheetButton(enabled = !busy, destructive = true,
                onClick = { ending = null; onEnd(service.id) }) { Text("Encerrar") } },
            dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth(), onClick = { ending = null }) { Text("Voltar") } })
    }
}

internal fun List<FixedSubscription>.activeSubscriptions(month: YearMonth): List<FixedSubscription> =
    filter { it.endsBefore == null || it.endsBefore > month }

@Composable
private fun SubscriptionCostBreakdown(services: List<FixedSubscription>, annual: Boolean) {
    val amounts = services.map { if (annual) it.annualCents else it.monthlyCents }
    if (amounts.none { it > 0L }) return

    val colors = MaterialTheme.colorScheme
    var focus by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = services.indexOfFirst { it.id == focus }.takeIf { it >= 0 } ?: 0
    val palette = listOf(colors.primary, colors.tertiary, colors.secondary, colors.error, colors.outline)
    MetricGroup { slot ->
        Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.size(96.dp)) {
                val total = amounts.sum().toFloat()
                var start = -90f
                amounts.forEachIndexed { index, amount ->
                    val sweep = 360f * amount / total
                    if (sweep > 0f) drawArc(palette[index % palette.size], start, (sweep - 1f).coerceAtLeast(.1f), false,
                        style = androidx.compose.ui.graphics.drawscope.Stroke((if (index == selected) 14 else 10).dp.toPx()))
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${kotlin.math.round(amounts[selected].toDouble() * 100 / amounts.sum()).toInt()}%", style = MaterialTheme.typography.titleMedium)
                Text("do total", style = MaterialTheme.typography.labelSmall)
            }
        }
        Column(slot, verticalArrangement = Arrangement.spacedBy(10.dp)) {
    services.forEachIndexed { index, service ->
        Row(Modifier.fillMaxWidth().clickable { focus = service.id }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(palette[index % palette.size]))
            Text(service.name, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            Text(formatMoney(amounts[index]), Modifier.testTag("subscription-cost-${service.id}"),
                style = MaterialTheme.typography.bodySmall)
        }
    }
        }
    }
}
