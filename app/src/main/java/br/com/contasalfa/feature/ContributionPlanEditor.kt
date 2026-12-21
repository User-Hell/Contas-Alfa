package br.com.contasalfa.feature

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import br.com.contasalfa.data.ReserveAccountBalance
import br.com.contasalfa.finance.ReserveReplenishment
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.isDesiredMonth
import br.com.contasalfa.finance.goalSchedule
import br.com.contasalfa.finance.parseSettlementMoney
import br.com.contasalfa.finance.reserveCoverageMonths
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.com.contasalfa.app.AlfaTokens
import kotlin.math.roundToLong
import java.math.RoundingMode

@Composable
internal fun ReserveDestination(
    fullScreen: Boolean, innerTitle: String = "Movimentações", help: String? = null, onDismissRequest: () -> Unit, title: @Composable () -> Unit,
    text: @Composable ColumnScope.() -> Unit, confirmButton: (@Composable () -> Unit)? = null,
) {
    if (!fullScreen) {
        ArcanumSheet(onDismissRequest, title, text, confirmButton)
        return
    }
    Dialog(onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = AlfaTokens.ScreenPadding)) {
                ReferenceHeader(onDismissRequest, null) { Text("Reserva") }
                ReserveBar(innerTitle, onDismissRequest, help)
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp), content = text)
                if (confirmButton != null) Box(Modifier.fillMaxWidth().padding(vertical = 12.dp)) { confirmButton() }
            }
        }
    }
}


@Composable
internal fun ContributionPlanEditor(
    action: String, balance: ReserveAccountBalance, cost: Long?, busy: Boolean, error: String?,
    close: () -> Unit, configureRecovery: (Long?, Boolean, Boolean) -> Unit, save: (Long?, String?, Long?) -> Unit,
) {
    val account = balance.account
    val initial = when (action) {
        "target" -> account.targetCents
        "replenish" -> account.temporaryMonthlyCents
        else -> account.monthlyCents
    }
    val title = when (action) {
        "target" -> "Objetivo de Proteção"
        "replenish" -> "Plano de recomposição"
        "habitual" -> "Aporte habitual"
        else -> "Planejamento da meta"
    }
    var amount by rememberSaveable { mutableStateOf(initial?.let(::moneyInput).orEmpty()) }
    var deadline by rememberSaveable { mutableStateOf(account.desiredMonth.orEmpty()) }
    val parsed = parseSettlementMoney(amount)
    val validAmount = if (action == "target") parsed != null && parsed > 0L else amount.isBlank() || parsed != null
    val validDeadline = action != "goal" || deadline.isBlank() || isDesiredMonth(deadline)
    var habitual by rememberSaveable { mutableStateOf(moneyInput(account.monthlyCents)) }
    val contribution = parseSettlementMoney(habitual)
    val target = action == "target"
    val recover = action == "replenish"
    var fullTarget by rememberSaveable { mutableStateOf(account.referenceCents == account.targetCents) }
    var ending by rememberSaveable { mutableStateOf(false) }
    val recoveryTarget = if (fullTarget) account.targetCents else account.referenceCents
    ReserveDestination(target || recover, innerTitle = title, help = if (target) "Escolha quantos meses de despesas essenciais deseja cobrir." else "Escolha até onde recompor a reserva e quanto guardar por mês.", onDismissRequest = close, title = { Text(title) }, text = {
        if (target) {
            val goal = parsed ?: account.targetCents
            FinanceCard(compact = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("OBJETIVO DE PROTEÇÃO", style = MaterialTheme.typography.labelSmall)
                        Text(formatMoney(goal), style = MaterialTheme.typography.headlineSmall)
                        Text("Atual ${formatMoney(balance.savedCents)}", style = MaterialTheme.typography.bodySmall)
                    }
                    ProtectionShield(if (goal > 0) (balance.savedCents.toFloat() / goal).coerceIn(0f, 1f) else 0f, Modifier.size(74.dp, 84.dp))
                }
                if (cost != null && cost > 0 && goal > 0) {
                    fun coverage(value: Long) = reserveCoverageMonths(value, cost)?.setScale(1, RoundingMode.HALF_UP)?.toPlainString()?.replace('.', ',')
                    OverviewLine("Autonomia atual: ${coverage(balance.savedCents)}m", "", "Desejada: ${coverage(goal)}m")
                }
            }
            if (cost != null && cost in 1L..Long.MAX_VALUE / 36) {
                var mode by rememberSaveable { mutableIntStateOf(if (account.targetCents % cost == 0L && account.targetCents / cost in 1L..36L) 0 else 1) }
                AlfaSegments(listOf("Por meses", "Valor próprio"), mode) { if (!busy) mode = it }
                if (mode == 0) {
                    val months = (goal / cost).coerceIn(1L, 36L).toInt()
                    fun choose(n: Int) { amount = moneyInput(cost * n.coerceIn(1, 36)) }
                    listOf(3, 6, 9, 12).chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { n ->
                                ProtectionChoice("$n meses", cost * n, goal == cost * n, !busy, Modifier.weight(1f)) { choose(n) }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Ajuste fino (1–36 meses)", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        IconButton({ choose(months - 1) }, enabled = !busy && months > 1) { Text("−") }
                        Text("$months")
                        IconButton({ choose(months + 1) }, enabled = !busy && months < 36) { Text("+") }
                    }
                } else SheetMoneyField(amount, { amount = it }, "Valor do objetivo", !busy)
                Text("Custo essencial confirmado: ${formatMoney(cost)}/mês", style = MaterialTheme.typography.bodySmall)
            } else SheetMoneyField(amount, { amount = it }, "Valor do objetivo", !busy)
            Text("Planejamento dos aportes", style = MaterialTheme.typography.titleMedium)
            FinanceCard { ContributionAmount("Quanto pretende guardar por mês?", habitual, !busy) { habitual = it } }
        } else {
            if (recover && recoveryTarget != null) {
                val previous = account.referenceCents ?: recoveryTarget
                ProtectionPanel(warning = true) {
                    val amber = androidx.compose.ui.graphics.Color(0xFFE9C77D)
                    Text("Utilizado da proteção", color = amber, style = MaterialTheme.typography.titleSmall)
                    Text(formatMoney(ReserveReplenishment(previous).deficitCents(balance.savedCents)), style = MaterialTheme.typography.headlineMedium)
                    val scale = maxOf(account.targetCents, previous, balance.savedCents, 1L).toFloat()
                    Box(Modifier.fillMaxWidth().height(10.dp)) {
                        LinearProgressIndicator(progress = { previous / scale }, modifier = Modifier.fillMaxSize(),
                            color = amber.copy(alpha = .28f), trackColor = MaterialTheme.colorScheme.outlineVariant)
                        LinearProgressIndicator(progress = { balance.savedCents / scale }, modifier = Modifier.fillMaxSize(),
                            trackColor = androidx.compose.ui.graphics.Color.Transparent)
                    }
                    fun autonomy(cents: Long) = cost?.takeIf { it > 0L }?.let { reserveCoverageMonths(cents, it) }
                        ?.setScale(1, RoundingMode.HALF_UP)?.toPlainString()?.replace('.', ',')?.let { "$it meses" } ?: formatMoney(cents)
                    OverviewLine("Anterior  ${autonomy(previous)}", "", "Atual  ${autonomy(balance.savedCents)}")
                }
                Text("Objetivo da recomposição", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProtectionChoice("Proteção anterior", previous, !fullTarget, !busy, Modifier.weight(1f)) { fullTarget = false }
                    if (previous != account.targetCents) ProtectionChoice("Objetivo completo", account.targetCents,
                        fullTarget, !busy, Modifier.weight(1f)) { fullTarget = true }
                }
            } else FinanceCard(compact = true) {
                Text(if (action == "goal") account.name else "Reserva atual", style = MaterialTheme.typography.labelMedium)
                Text(formatMoney(balance.savedCents), style = MaterialTheme.typography.headlineMedium)
                OverviewLine("Objetivo atual", "", formatMoney(account.targetCents))
            }
            FinanceCard(compact = true) {
                if (recover) {
                    ContributionAmount("Aporte mensal temporário", amount, !busy) { amount = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(30000L, 60000L, 90000L).forEach { option ->
                            OutlinedButton({ amount = moneyInput(option) }, Modifier.weight(1f), enabled = !busy,
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = if (parsed == option)
                                    MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant),
                                contentPadding = PaddingValues(4.dp)) {
                                Text(formatMoney(option), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Slider((parsed ?: account.monthlyCents).coerceIn(0L, 250000L).toFloat(),
                        { amount = moneyInput((it / 5000).roundToLong() * 5000L) }, steps = 49,
                        enabled = !busy, valueRange = 0f..250000f)
                    OverviewLine("Aporte habitual", "", formatMoney(account.monthlyCents))
                } else SheetMoneyField(amount, { amount = it }, "Aporte mensal", !busy)
            }
        }
        if (action == "replenish") {
            Text("Deixe vazio para usar o aporte habitual. R$ 0 pausa o aporte temporário.")
            val reference = recoveryTarget
            val monthly = parsed ?: account.monthlyCents
            if (reference != null && validAmount) {
                val recovery = ReserveReplenishment(reference)
                val estimate = recovery.estimatedMonths(balance.savedCents, monthly)
                ReserveRecoveryChart(recovery.trajectory(balance.savedCents, monthly))
                OverviewLine("Recomposição estimada", "", estimate?.let { "$it meses" } ?: "Sem previsão")
            }
        }
        if (action == "goal") {
            AlfaField(deadline, { deadline = it }, { Text("Prazo desejado · AAAA-MM (opcional)") },
                enabled = !busy, singleLine = true)
            if (parsed != null && parsed > 0L && validAmount) {
                val estimate = goalSchedule(account.targetCents, balance.savedCents, parsed, emptyList()).planMonths
                if (estimate != null) OverviewLine("Previsão pelo aporte", "", "$estimate meses")
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }, confirmButton = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Button(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            colors = if (target || recover) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onSurface,
                contentColor = MaterialTheme.colorScheme.background) else ButtonDefaults.buttonColors(),
            enabled = !busy && validAmount && validDeadline && (!target || contribution != null),
            onClick = { if (recover) configureRecovery(parsed, fullTarget, false) else save(parsed, deadline.takeIf { action == "goal" && it.isNotBlank() }, contribution.takeIf { target }) }) {
            Text(if (target) "Salvar planejamento" else if (recover) "Salvar plano" else "Salvar")
        }
        if (recover) TextButton(onClick = { ending = true }, enabled = !busy) {
            Text("Encerrar plano de recomposição", color = MaterialTheme.colorScheme.error)
        }
        if (ending) AlertDialog(onDismissRequest = { ending = false },
            title = { Text("Encerrar recomposição?") },
            text = { Text("O aporte volta a ${formatMoney(account.monthlyCents)} por mês. O saldo da reserva permanece igual.") },
            confirmButton = { TextButton(onClick = { ending = false; configureRecovery(null, false, true) }, enabled = !busy) { Text("Encerrar") } },
            dismissButton = { TextButton(onClick = { ending = false }) { Text("Cancelar") } })
        }
    })
}
