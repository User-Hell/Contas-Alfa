package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Surface
import androidx.compose.material3.HorizontalDivider
import br.com.contasalfa.app.incomeAccent
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.FixedDraft
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.MAX_AMOUNT_CENTS
import kotlin.math.roundToLong
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.limitUsageRatio
import br.com.contasalfa.finance.parseSettlementMoney
import java.time.LocalDate

internal const val PLAN_EDITOR_ROUTE = "edit-monthly-plan"
internal const val PLAN_LIMITS_ROUTE = "planning-limits/{month}"
internal const val PLAN_RECORDS_ROUTE = "planning-records/{month}"

@Composable
internal fun PlanEditor(
    summary: MonthlySummary,
    fixed: List<FixedCommitment>,
    busy: Boolean,
    error: String?,
    onBack: () -> Unit,
    onAddIncome: (FixedDraft) -> Unit,
    onIncome: (FixedCommitment) -> Unit,
    onFixed: () -> Unit,
    onCards: () -> Unit,
    onLimits: () -> Unit,
    onGoals: () -> Unit,
    onSave: (Long?) -> Unit,
    onOpenRecords: (() -> Unit)? = null,
    onPercentages: (() -> Unit)? = null,
    fixedRegistration: FixedRegistrationAccess? = null,
) {
    var target by rememberSaveable(summary.month.toString()) {
        mutableStateOf(summary.savingsTargetCents?.let(::moneyInput).orEmpty())
    }
    var adding by rememberSaveable { mutableStateOf(false) }
    val input = parseSettlementMoney(target)
    val cents = input?.takeIf { it > 0L }
    val valid = target.isBlank() || input != null
    val budget = calculateMonthlyBudget(summary.copy(savingsTargetCents = if (valid) cents else summary.savingsTargetCents),
        br.com.contasalfa.DemoEnvironment.today())
    val total = budget.plannedIncomeCents - budget.freeMarginCents
    val currentSaving = if (valid) cents ?: 0L else summary.savingsTargetCents ?: 0L
    val savingCeiling = maxOf(budget.freeMarginCents + currentSaving, currentSaving).coerceIn(0L, MAX_AMOUNT_CENTS)
    FinanceScreen(title = null) {
        ArcanumInternalHeader("Ajustar plano", { if (!busy) onBack() })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text(monthLabel(summary.month), style = MaterialTheme.typography.titleMedium)
            TextButton(enabled = !busy, onClick = { target = summary.savingsTargetCents?.let(::moneyInput).orEmpty() }) {
                Text("Restaurar edição")
            }
        }
        SectionCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (budget.freeMarginCents < 0) "Plano furado" else "Disponível para distribuir")
                    Text(formatMoney(budget.freeMarginCents), style = MaterialTheme.typography.headlineSmall,
                        color = if (budget.freeMarginCents < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                }
                if (budget.plannedIncomeCents > 0L) {
                    val ratio = limitUsageRatio(total, budget.plannedIncomeCents)
                    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(progress = { ratio.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxSize(),
                            color = if (budget.freeMarginCents < 0L) MaterialTheme.colorScheme.error else incomeAccent())
                        Text("${(ratio * 100).toInt()}%")
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Entradas previstas", style = MaterialTheme.typography.labelSmall)
                    Text(formatMoney(budget.plannedIncomeCents), style = MaterialTheme.typography.titleSmall)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Total planejado", style = MaterialTheme.typography.labelSmall)
                    Text(formatMoney(total), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Entradas previstas", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(enabled = !busy, onClick = { adding = true }) { Text("+ Adicionar") }
        }
        val receipts = fixed.filter { it.income && it.competence == summary.month }.sortedBy { it.due }
        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(horizontal = 12.dp)) {
                if (receipts.isEmpty()) ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Cash, "Sem receitas recorrentes",
                    "Cadastre salário e outras entradas fixas.", primaryLabel = "Nova receita recorrente",
                    onPrimary = if (!busy) ({ adding = true }) else null)
                receipts.forEachIndexed { index, item ->
                    if (index != 0) HorizontalDivider()
                    Surface(onClick = { onIncome(item) }, enabled = !busy,
                        color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall)
                                Text(listOfNotNull(item.due?.format(transactionDateFormat),
                                    if (item.settled) "Recebida" else "Prevista").joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Text(formatMoney(item.paidCents + item.remainingCents), color = incomeAccent(),
                                style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
        Text("Compromissos", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlanCommitment("Contas fixas", budget.plannedFixedCents, Modifier.weight(1f), onFixed)
            PlanCommitment("Cartões e parcelas", budget.plannedOtherObligationsCents, Modifier.weight(1f), onCards)
        }
        Text("Distribuição ajustável", style = MaterialTheme.typography.titleMedium)
        SectionCard {
            OverviewLine("Limites de gastos", "", budget.plannedEverydayLimitCents?.let(::formatMoney) ?: "Sem limite")
            ArcanumActionRow("Ajustar categorias", onLimits)
            if (savingCeiling > 0L) Slider(
                value = currentSaving.toFloat(),
                onValueChange = { target = moneyInput(it.roundToLong().coerceIn(0L, savingCeiling)) },
                valueRange = 0f..savingCeiling.toFloat(),
                enabled = !busy && valid,
                modifier = Modifier.semantics { contentDescription = "Ajustar dinheiro a guardar" },
            )
            SheetMoneyField(target, { target = it }, "Meta de dinheiro a guardar", !busy)
            if (!valid) Text("Informe um valor válido.", color = MaterialTheme.colorScheme.error)
            ArcanumActionRow("Ver metas", onGoals)
            OverviewLine("Planejado para guardar", "", formatMoney(budget.plannedSavingsCents))
        }
        onPercentages?.let { open ->
            ArcanumActionRow("Ajustar percentuais", open, enabled = !busy)
        }
        onOpenRecords?.let { open ->
            ArcanumActionRow("Ver registros do plano", open, Modifier.testTag("plan-open-records"), !busy)
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        SheetButton(enabled = valid && !busy && cents != summary.savingsTargetCents, onClick = { onSave(cents) }) {
            Text("Salvar planejamento")
        }
    }
    if (adding) FixedRegistration(fixedRegistration, income = true, busy = busy, error = error, close = { adding = false }) {
        adding = false
        onAddIncome(it)
    }
}

@Composable
private fun PlanCommitment(label: String, amount: Long, modifier: Modifier, open: () -> Unit) {
    Surface(onClick = open, modifier = modifier, shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(formatMoney(amount), style = MaterialTheme.typography.titleSmall)
        }
    }
}
