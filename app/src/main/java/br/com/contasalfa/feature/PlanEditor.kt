package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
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
) {
    var target by rememberSaveable(summary.month.toString()) {
        mutableStateOf(summary.savingsTargetCents?.let(::moneyInput).orEmpty())
    }
    var adding by rememberSaveable { mutableStateOf(false) }
    val input = parseSettlementMoney(target)
    val cents = input?.takeIf { it > 0L }
    val valid = target.isBlank() || input != null
    val budget = calculateMonthlyBudget(summary.copy(savingsTargetCents = if (valid) cents else summary.savingsTargetCents),
        LocalDate.now())
    val total = budget.plannedIncomeCents - budget.freeMarginCents
    val currentSaving = if (valid) cents ?: 0L else summary.savingsTargetCents ?: 0L
    val savingCeiling = maxOf(budget.freeMarginCents + currentSaving, currentSaving).coerceIn(0L, MAX_AMOUNT_CENTS)
    FinanceScreen(title = "Ajustar plano") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(enabled = !busy, onClick = onBack) { Text("‹ Voltar") }
            TextButton(enabled = !busy, onClick = { target = summary.savingsTargetCents?.let(::moneyInput).orEmpty() }) {
                Text("Restaurar edição")
            }
        }
        Text(monthLabel(summary.month), style = MaterialTheme.typography.titleMedium)
        SectionCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (budget.freeMarginCents < 0) "Plano furado" else "Disponível para distribuir")
                    Text(formatMoney(budget.freeMarginCents), style = MaterialTheme.typography.headlineSmall,
                        color = if (budget.freeMarginCents < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                }
                if (budget.plannedIncomeCents > 0L) {
                    val ratio = limitUsageRatio(total, budget.plannedIncomeCents)
                    Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(progress = { ratio.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxSize())
                        Text("${(ratio * 100).toInt()}%")
                    }
                }
            }
            OverviewLine("Entradas previstas", "", formatMoney(budget.plannedIncomeCents))
            OverviewLine("Total planejado", "", formatMoney(total))
        }
        SectionCard {
            Text("Entradas previstas", style = MaterialTheme.typography.titleMedium)
            TextButton(enabled = !busy, onClick = { adding = true }) { Text("Adicionar receita recorrente") }
            fixed.filter { it.income && it.competence == summary.month }.sortedBy { it.due }.forEach { income ->
                OverviewLine(income.name, if (income.settled) "Recebida" else "Prevista",
                    formatMoney(income.paidCents + income.remainingCents))
                TextButton(enabled = !busy, onClick = { onIncome(income) }) { Text("Gerenciar ${income.name}") }
            }
        }
        SectionCard {
            OverviewLine("Contas fixas", "", formatMoney(budget.plannedFixedCents))
            TextButton(onClick = onFixed) { Text("Gerenciar fixos") }
            OverviewLine("Cartões e parcelas", "", formatMoney(budget.plannedOtherObligationsCents))
            TextButton(onClick = onCards) { Text("Gerenciar cartões") }
        }
        SectionCard {
            OverviewLine("Limites de gastos", "", budget.plannedEverydayLimitCents?.let(::formatMoney) ?: "Sem limite")
            TextButton(onClick = onLimits) { Text("Ajustar categorias") }
            if (savingCeiling > 0L) Slider(
                value = currentSaving.toFloat(),
                onValueChange = { target = moneyInput(it.roundToLong().coerceIn(0L, savingCeiling)) },
                valueRange = 0f..savingCeiling.toFloat(),
                enabled = !busy && valid,
                modifier = Modifier.semantics { contentDescription = "Ajustar dinheiro a guardar" },
            )
            SheetMoneyField(target, { target = it }, "Meta de dinheiro a guardar", !busy)
            if (!valid) Text("Informe um valor válido.", color = MaterialTheme.colorScheme.error)
            TextButton(onClick = onGoals) { Text("Ver metas") }
            OverviewLine("Planejado para guardar", "", formatMoney(budget.plannedSavingsCents))
        }
        onOpenRecords?.let { open ->
            TextButton(onClick = open, enabled = !busy, modifier = Modifier.testTag("plan-open-records")) {
                Text("Ver registros do plano")
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        SheetButton(enabled = valid && !busy && cents != summary.savingsTargetCents, onClick = { onSave(cents) }) {
            Text("Salvar planejamento")
        }
    }
    if (adding) FixedDialog(onClose = { adding = false }, initialIncome = true) {
        adding = false
        onAddIncome(it)
    }
}
