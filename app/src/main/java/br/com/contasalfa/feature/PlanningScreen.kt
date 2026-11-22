package br.com.contasalfa.feature

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.CategoryLimit
import br.com.contasalfa.data.CategoryLimitChange
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.parseMoney
import java.time.YearMonth

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PlanningScreen(
    summary: MonthlySummary,
    limits: List<CategoryLimit>,
    transactions: List<TransactionEntity>,
    fixed: List<FixedCommitment>,
    categories: List<String>,
    onMonth: (YearMonth) -> Unit,
    onSaveLimit: (CategoryLimitChange, () -> Unit) -> Unit,
    showLimits: Boolean,
    onStatementPaid: (Boolean) -> Unit,
    onSaveSavings: (Long?, Long) -> Unit,
    onFixedPaid: (String, Boolean) -> Unit,
    onEndFixed: (String) -> Unit,
    onCreateFixed: (String, Long, Boolean) -> Unit,
    saving: Boolean,
    error: String?,
) {
    val month = summary.month
    var editing by rememberSaveable(month.toString()) { mutableStateOf<String?>(null) }
    val limitsPosition = remember { BringIntoViewRequester() }
    LaunchedEffect(showLimits) {
        if (showLimits) {
            withFrameNanos { }
            limitsPosition.bringIntoView()
        }
    }
    var suggesting by rememberSaveable(month.toString()) { mutableStateOf(false) }
    var creatingFixed by rememberSaveable(month.toString()) { mutableStateOf(false) }
    FinanceScreen(title = "Planejar") {
        MonthPill(month, onMonth)
        FixedCard(fixed, true, {}, { creatingFixed = true }, onFixedPaid, onEndFixed,
            maxOf(summary.creditCents, summary.expectedCreditCents), summary.creditPaid, onStatementPaid, saving)
        if (fixed.isNotEmpty()) Text("Fixos entram na projeção. A marcação de pago acompanha o compromisso no mês.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SectionCard {
            Box(Modifier.fillMaxWidth().bringIntoViewRequester(limitsPosition)) {
                SectionHeading("Limites do dia a dia", Icons.Default.DateRange, "Adicionar") { editing = "" }
            }
            OverviewLine("Limite do mês", "Soma dos limites por categoria", formatMoney(limits.sumOf { it.cents }), total = true)
            summary.limitCents?.takeIf { limits.isEmpty() }?.let { previous ->
                Text("Limite anterior: ${formatMoney(previous)}. Distribua esse valor entre as categorias que quiser.")
            }
            if (limits.isEmpty()) {
                Text("Sem limites por categoria", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { suggesting = true }) { Text("Sugerir categorias") }
            }
            limits.forEach { limit ->
                key(limit.name) {
                    val entries = categoryExpenses(transactions, limit.name)
                    LimitRow(limit.name, entries.sumOf { it.amountCents }, limit.cents, entries, icon = limit.symbol)
                    TextButton(onClick = { editing = limit.name }) { Text("Ajustar ${limit.name}") }
                }
            }
        }
        SavingsSettings(month, summary.savingsTargetCents, summary.savedCents, saving, onSaveSavings)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (creatingFixed) FixedDialog({ creatingFixed = false }) { name, cents, income ->
        onCreateFixed(name, cents, income)
        creatingFixed = false
    }
    if (suggesting) LimitSuggestions(limits, saving, error, { suggesting = false }, onSaveLimit)
    editing?.let { initial ->
        key(initial) {
            LimitEditor(
                limits, saving, error, { editing = null }, onSaveLimit,
                current = limits.firstOrNull { it.name == initial }, categories = categories,
            )
        }
    }
}

@Composable
private fun SavingsSettings(
    month: YearMonth, target: Long?, saved: Long, busy: Boolean, onSave: (Long?, Long) -> Unit,
) {
    var targetInput by rememberSaveable(month.toString(), target) { mutableStateOf(target?.let(::moneyInput).orEmpty()) }
    var savedInput by rememberSaveable(month.toString(), saved) { mutableStateOf(moneyInput(saved)) }
    val parsedTarget = parseMoney(targetInput)
    val parsedSaved = if (savedInput.isBlank() || savedInput.trim() in listOf("0", "0,00", "0.00")) 0L
        else parseMoney(savedInput)
    SectionCard {
        Text("Meta de dinheiro guardado", style = MaterialTheme.typography.titleMedium)
        AlfaField(targetInput, { targetInput = it }, label = { Text("Meta opcional") },
            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        AlfaField(savedInput, { savedInput = it }, label = { Text("Já guardei no mês") },
            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            supportingText = { Text("Esse valor é separado do dinheiro disponível.") })
        Button(
            onClick = { parsedSaved?.let { onSave(parsedTarget, it) } },
            enabled = !busy && parsedSaved != null && (targetInput.isBlank() || parsedTarget != null),
        ) { Text("Salvar reserva") }
    }
}
