package br.com.contasalfa.feature

import androidx.compose.foundation.background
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
        modules.Header("Assinaturas") {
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
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer,
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Custo das assinaturas", style = MaterialTheme.typography.titleMedium)
                                    AlfaSegments(listOf("Mensal", "Anual"), if (annual) 1 else 0) { annual = it == 1 }
                                    val monthly = active.sumOf { it.monthlyCents }
                                    val yearly = active.sumOf { it.annualCents }
                                    Text(formatMoney(if (annual) yearly else monthly), style = MaterialTheme.typography.headlineSmall)
                                    OverviewLine(if (annual) "Equivalente mensal estimado" else "Equivalente anual estimado",
                                        "${active.size} ativas", formatMoney(if (annual) monthly else yearly))
                                    SubscriptionCostBreakdown(active, annual)
                                }
                            }
                        }
                        1 -> {
                            if (upcoming.isNotEmpty()) SectionCard {
                                Text("Próximas cobranças", style = MaterialTheme.typography.titleMedium)
                                upcoming.forEach { item ->
                                    OverviewLine(item.name, checkNotNull(item.due).format(transactionDateFormat), formatMoney(item.remainingCents))
                                    androidx.compose.material3.FilledTonalButton(onClick = { onManage(item) }) {
                                        Text(if (item.remainingCents > 0L) "Pagar" else "Detalhes")
                                    }
                                }
                            }
                        }
                        2 -> {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                Text("Seus serviços", style = MaterialTheme.typography.titleMedium)
                                Text(visible.size.toString(), style = MaterialTheme.typography.labelLarge,
                                    color = colors.onSurfaceVariant)
                            }
                            FilterChipRow(listOf("Ativas", "Todas", "Encerradas"), setOf(filter), onSelect = { filter = it })
                            if (visible.isEmpty()) ArcanumEmptyMessage("Nenhuma assinatura neste recorte.")
                            if (visible.isNotEmpty()) SectionCard {
                                visible.forEachIndexed { index, item ->
                                    if (index != 0) HorizontalDivider()
                                    val expanded = opened == item.id
                                    val subtitle = listOfNotNull(item.category, when {
                                        item.endsBefore != null -> "Encerramento em ${monthLabel(item.endsBefore)}"
                                        item.intervalDays == 7 -> "Semanal"
                                        item.intervalDays == 14 -> "Quinzenal"
                                        item.intervalMonths == 1 -> "Mensal"
                                        else -> "A cada ${item.intervalMonths} meses"
                                    }, item.next?.due?.takeIf { item in active }?.let { "Próxima: ${it.format(transactionDateFormat)}" })
                                        .joinToString(" · ")
                                    OverviewLine(item.name, subtitle, formatMoney(item.occurrenceCents), total = false)
                                    TextButton(onClick = { opened = item.id.takeUnless { expanded } }) {
                                        Text(if (expanded) "Recolher detalhes" else "Detalhes")
                                    }
                                    if (expanded) {
                                        OverviewLine("Equivalente anual", "", formatMoney(item.annualCents))
                                        androidx.compose.material3.FilledTonalButton(onClick = onHistory) { Text("Histórico") }
                                        item.next?.let { next -> androidx.compose.material3.OutlinedButton(enabled = !busy, onClick = { onManage(next) }) { Text("Gerenciar cobrança") } }
                                        if (item.endsBefore == null) TextButton(enabled = !busy, onClick = { ending = item.id }) {
                                            Text("Encerrar assinatura")
                                        } else TextButton(enabled = !busy, onClick = { onResume(item.id) }) { Text("Reativar assinatura") }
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
    ending?.let { id ->
        AlertDialog(onDismissRequest = { ending = null },
            title = { Text("Encerrar assinatura?") },
            text = { Text("A previsão termina a partir de ${monthLabel(month.plusMonths(1))}. Para cancelar o serviço, fale com o fornecedor.") },
            confirmButton = { TextButton(enabled = !busy, onClick = { ending = null; onEnd(id) }) { Text("Encerrar") } },
            dismissButton = { TextButton(onClick = { ending = null }) { Text("Voltar") } })
    }
}

internal fun List<FixedSubscription>.activeSubscriptions(month: YearMonth): List<FixedSubscription> =
    filter { it.endsBefore == null || it.endsBefore > month }

@Composable
private fun SubscriptionCostBreakdown(services: List<FixedSubscription>, annual: Boolean) {
    val amounts = services.map { if (annual) it.annualCents else it.monthlyCents }
    if (amounts.none { it > 0L }) return

    val colors = MaterialTheme.colorScheme
    val palette = listOf(colors.primary, colors.tertiary, colors.secondary, colors.error, colors.outline)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.size(96.dp)) {
                val total = amounts.sum().toFloat()
                var start = -90f
                amounts.forEachIndexed { index, amount ->
                    val sweep = 360f * amount / total
                    if (sweep > 0f) drawArc(palette[index % palette.size], start, (sweep - 1f).coerceAtLeast(.1f), false,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(12.dp.toPx()))
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${kotlin.math.round(amounts.max().toDouble() * 100 / amounts.sum()).toInt()}%", style = MaterialTheme.typography.titleMedium)
                Text("do total", style = MaterialTheme.typography.labelSmall)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    services.forEachIndexed { index, service ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(palette[index % palette.size]))
            Text(service.name, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            Text(formatMoney(amounts[index]), Modifier.testTag("subscription-cost-${service.id}"),
                style = MaterialTheme.typography.bodySmall)
        }
    }
        }
    }
}
