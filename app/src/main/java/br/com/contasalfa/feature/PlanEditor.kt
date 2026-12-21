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
import androidx.compose.ui.unit.sp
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
    FinanceScreen(title = null, footer = {
        SheetButton(enabled = valid && !busy && cents != summary.savingsTargetCents, onClick = { onSave(cents) }) {
            Text("Salvar planejamento")
        }
    }) {
        ArcanumInternalHeader("Ajustar plano", { if (!busy) onBack() })
        FinanceCard(compact = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)) {
                        Text(if (budget.freeMarginCents < 0) "Plano furado" else "Equilibrado",
                            Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall,
                            color = if (budget.freeMarginCents < 0) MaterialTheme.colorScheme.error else incomeAccent())
                    }
                    Text(formatMoney(budget.freeMarginCents), style = MaterialTheme.typography.headlineSmall)
                    Text("Restante não alocado", style = MaterialTheme.typography.bodySmall)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Entradas: ${formatMoney(budget.plannedIncomeCents)}", style = MaterialTheme.typography.labelSmall)
                    Text("Planejado: ${formatMoney(total)}", style = MaterialTheme.typography.labelSmall)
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
            Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                if (receipts.isEmpty()) ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Cash, "Sem receitas recorrentes",
                    "Cadastre salário e outras entradas fixas.", primaryLabel = "Nova receita recorrente",
                    onPrimary = if (!busy) ({ adding = true }) else null)
                receipts.forEachIndexed { index, item ->
                    if (index != 0) HorizontalDivider()
                    Surface(onClick = { onIncome(item) }, enabled = !busy,
                        color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = if (index == 0) 2.dp else 11.dp,
                            bottom = if (index == receipts.lastIndex) 2.dp else 11.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, fontSize = 13.5.sp, lineHeight = 18.sp)
                                Text(listOfNotNull(item.due?.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM", java.util.Locale.forLanguageTag("pt-BR")))?.removeSuffix("."),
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
        Text("Compromissos (atualizados)", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlanCommitment("Contas fixas", budget.plannedFixedCents, Modifier.weight(1f), onFixed)
            PlanCommitment("Cartões e parcelas", budget.plannedOtherObligationsCents, Modifier.weight(1f), onCards)
        }
        Text("Distribuição ajustável", style = MaterialTheme.typography.titleMedium)
        SectionCard {
            OverviewLine("Limites de gastos", "", budget.plannedEverydayLimitCents?.let(::formatMoney) ?: "Sem limite")
            ArcanumActionRow("Ajustar categorias", onLimits)
            OverviewLine("Planejado para guardar", "", formatMoney(budget.plannedSavingsCents))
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
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(monthLabel(summary.month), style = MaterialTheme.typography.titleSmall)
            TextButton(enabled = !busy, onClick = { target = summary.savingsTargetCents?.let(::moneyInput).orEmpty() }) {
                Text("Restaurar edição")
            }
        }
        onPercentages?.let { open ->
            ArcanumActionRow("Ajustar percentuais", open, enabled = !busy)
        }
        onOpenRecords?.let { open ->
            ArcanumActionRow("Ver registros do plano", open, Modifier.testTag("plan-open-records"), !busy)
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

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
            Text(formatMoney(amount), fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
                Text("Gerenciar  ›", Modifier.padding(horizontal = 10.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
