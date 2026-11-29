package br.com.contasalfa.feature

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.FixedDraft
import br.com.contasalfa.data.CategoryLimit
import br.com.contasalfa.data.CategoryLimitChange
import br.com.contasalfa.finance.ScheduledCategoryLimit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.limitCategoryKey
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.ShoppingProjection
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.categorySpending
import java.time.LocalDate
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.limitUsageRatio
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
    scheduledLimits: Flow<Map<String, ScheduledCategoryLimit>>? = null,
    showLimits: Boolean,
    onStatementPaid: (Boolean) -> Unit,
    onSaveSavings: (Long?, Long) -> Unit,
    onFixedPaid: (String, Boolean) -> Unit,
    onEndFixed: (String) -> Unit,
    onCreateFixed: (FixedDraft) -> Unit,
    onCards: () -> Unit = {},
    saving: Boolean,
    error: String?,
    onTools: (() -> Unit)? = null,
    onPlanTool: (() -> Unit)? = null,
    previousMonthLimits: List<CategoryLimit> = emptyList(),
    onCopyLimits: (Set<String>, (Int) -> Unit) -> Unit = { _, _ -> },
    onManageFixed: ((FixedCommitment) -> Unit)? = null,
    onMarkFixed: ((FixedCommitment, Boolean) -> Unit)? = null,
    onManageStatement: (() -> Unit)? = null,
    projection: ShoppingProjection? = null,
    financialMonthStart: Int = 1,
    reserveLedger: br.com.contasalfa.data.ReserveLedgerRepository? = null,
) {
    val month = summary.month
    val budget = calculateMonthlyBudget(summary, LocalDate.now())
    var editing by rememberSaveable(month.toString()) { mutableStateOf<String?>(null) }
    val limitsPosition = remember { BringIntoViewRequester() }
    val planPosition = remember { BringIntoViewRequester() }
    val scrollScope = rememberCoroutineScope()
    LaunchedEffect(showLimits) {
        if (showLimits) {
            withFrameNanos { }
            limitsPosition.bringIntoView()
        }
    }
    var suggesting by rememberSaveable(month.toString()) { mutableStateOf(false) }
    var creatingFixed by rememberSaveable(month.toString()) { mutableStateOf(false) }
    var copyPreview by rememberSaveable(month.toString()) { mutableStateOf(false) }
    var copiedLimits by rememberSaveable(month.toString()) { mutableStateOf<Int?>(null) }
    val previousMonth = month.minusMonths(1)
    val templates = previousMonthLimits.filter { it.month == previousMonth.toString() }
    val existingKeys = limits.filter { it.month == month.toString() }
        .mapTo(hashSetOf()) { limitCategoryKey(it.name) }
    val copyCandidates = templates.distinctBy { limitCategoryKey(it.name) }
        .filter { limitCategoryKey(it.name) !in existingKeys }
    FinanceScreen(title = if (onTools == null) "Planejar" else null) {
        onTools?.let { open ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                ToolsButton(open)
                Text("Planejar", style = br.com.contasalfa.app.AlfaTokens.Title)
            }
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { MonthPill(month, onMonth) }
        val distributed = budget.plannedIncomeCents - budget.freeMarginCents
        val distribution = listOf(
            "Contas fixas" to budget.plannedFixedCents,
            "Cartões e parcelas" to budget.plannedOtherObligationsCents,
            "Limites de gastos" to (budget.plannedEverydayLimitCents ?: 0L),
            "Dinheiro a guardar" to budget.plannedSavingsCents,
        )
        SectionCard {
            Text("Planejamento mensal", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(if (budget.freeMarginCents < 0) "Déficit no plano" else "Disponível para distribuir")
                    Text(formatMoney(budget.freeMarginCents), style = MaterialTheme.typography.headlineSmall)
                    TextButton(onClick = { scrollScope.launch { planPosition.bringIntoView() } }) { Text("Ajustar plano") }
                }
                if (budget.plannedIncomeCents > 0) {
                    val fraction = limitUsageRatio(distributed, budget.plannedIncomeCents)
                    Box(Modifier.size(80.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(progress = { fraction.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxSize())
                        Text("${(fraction * 100).toInt()}%")
                    }
                }
            }
            HorizontalDivider()
            OverviewLine("Entradas previstas", "", formatMoney(budget.plannedIncomeCents))
            OverviewLine("Total planejado", "", formatMoney(distributed))
        }
        PlanNotice(budget.planOverrunCents, onPlanTool)
        SectionCard {
            Text("Distribuição do mês", style = MaterialTheme.typography.titleMedium)
            distribution.forEachIndexed { index, (label, cents) ->
                val colors = MaterialTheme.colorScheme
                val tint = listOf(colors.primary, colors.secondary, colors.tertiary, colors.primary)[index]
                OverviewLine(label, "", formatMoney(cents))
                LinearProgressIndicator(progress = {
                    limitUsageRatio(cents, budget.plannedIncomeCents).coerceIn(0f, 1f)
                }, modifier = Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(9.dp)),
                    color = tint)
            }
        }
        reserveLedger?.let { ReserveLedgerPanel(it, budget, month, financialMonthStart) }
        OutlinedButton(onClick = onCards, modifier = Modifier.fillMaxWidth().bringIntoViewRequester(planPosition)) { Text("Cartões") }
        FixedCard(fixed, true, {}, { creatingFixed = true }, onFixedPaid, onEndFixed,
            budget.statementCents, summary.creditPaid, onStatementPaid, saving, onManageFixed = onManageFixed,
            onMarkFixed = onMarkFixed, onManageStatement = onManageStatement, competence = month)
        if (fixed.isNotEmpty()) Text("A competência define o plano. A data do pagamento define o mês do saldo real.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        var selectedLimitName by rememberSaveable(month.toString()) { mutableStateOf<String?>(null) }
        val selectedLimit = limits.firstOrNull { it.name == selectedLimitName }
        SectionCard {
            Box(Modifier.fillMaxWidth().bringIntoViewRequester(limitsPosition)) {
                SectionHeading("Limites do dia a dia", Icons.Default.DateRange, "Adicionar") { editing = "" }
            }
            val selectedSpending = selectedLimit?.let { categorySpending(transactions, it.name).cents }
            val effective = selectedLimit?.cents ?: summary.limitCents
            val used = selectedSpending ?: summary.categoryLimitUsedCents ?: 0L
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(selectedLimit?.name ?: "Orçamento de gastos", style = MaterialTheme.typography.titleMedium)
                    Text(effective?.let(::formatMoney) ?: "Sem limite", style = MaterialTheme.typography.headlineSmall)
                    Text("Utilizado: ${formatMoney(used)}")
                    if (effective != null) {
                        val remaining = effective - used
                        Text(if (remaining < 0) "Excedido: ${formatMoney(-remaining)}"
                            else "Restante: ${formatMoney(remaining)}",
                            color = if (remaining < 0) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (selectedLimit != null) {
                        TextButton(onClick = { selectedLimitName = null }) { Text("Ver geral") }
                    }
                }
                if (effective != null && effective > 0) {
                    val fraction = limitUsageRatio(used, effective)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.width(42.dp).height(116.dp).clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.BottomCenter) {
                            Box(Modifier.fillMaxWidth().fillMaxHeight(fraction.coerceIn(0f, 1f))
                                .background(if (used > effective) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.primary))
                        }
                        Text("${(fraction * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (limits.isNotEmpty()) {
                Column {
                    limits.forEach { category ->
                        FilterChip(selected = selectedLimitName == category.name,
                            onClick = { selectedLimitName = category.name.takeUnless { it == selectedLimitName } },
                            label = { Text(category.name) })
                    }
                }
            }
            val base = summary.categoryLimitBaseCents
            OverviewLine("Limite do mês", if (base != null) "Limite efetivo das categorias" else "",
                formatMoney(summary.limitCents ?: 0L), total = true)
            if (base != null) {
                OverviewLine("Limite-base", "Valor reservado no plano", formatMoney(base))
                OverviewLine("Gasto nas categorias com limite", "", formatMoney(summary.categoryLimitUsedCents ?: 0L))
                OverviewLine("Restante por categoria", "Soma dos saldos positivos", formatMoney(summary.categoryLimitRemainingCents ?: 0L))
            }
            summary.limitCents?.takeIf { limits.isEmpty() }?.let { previous ->
                Text("Limite anterior: ${formatMoney(previous)}. Distribua esse valor entre as categorias que quiser.")
            }
            if (limits.isEmpty()) {
                Text("Sem limites por categoria", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { suggesting = true }) { Text("Sugerir categorias") }
            }
            if (copyCandidates.isNotEmpty()) {
                OutlinedButton(
                    onClick = { copyPreview = true },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Reaproveitar limites de ${monthLabel(previousMonth).lowercase()}") }
            }
            copiedLimits?.let { count ->
                Text(
                    when (count) {
                        0 -> "Nenhum limite novo para copiar."
                        1 -> "1 limite copiado."
                        else -> "$count limites copiados."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            limits.forEach { limit ->
                key(limit.name) {
                    val spending = categorySpending(transactions, limit.name)
                    LimitRow(limit.name, spending.cents, limit.cents, spending.entries, icon = limit.symbol)
                    TextButton(onClick = { editing = limit.name }) { Text("Ajustar ${limit.name}") }
                }
            }
        }
        SavingsSettings(month, summary.savingsTargetCents, summary.savedCents, saving, onSaveSavings)
        projection?.let { FinancialProjectionCard(it) }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (creatingFixed) FixedDialog({ creatingFixed = false }) { draft ->
        onCreateFixed(draft)
        creatingFixed = false
    }
    if (suggesting) LimitSuggestions(limits, saving, error, { suggesting = false }, onSaveLimit, transactions, scheduledLimits)
    if (copyPreview) {
        CopyLimitsDialog(
            source = previousMonth,
            candidates = copyCandidates,
            saving = saving,
            error = error,
            onClose = { copyPreview = false },
            onCopy = { selected ->
                onCopyLimits(selected) { count ->
                    copiedLimits = count
                    copyPreview = false
                }
            },
        )
    }
    editing?.let { initial ->
        key(initial) {
            LimitEditor(
                limits, saving, error, { editing = null }, onSaveLimit,
                current = limits.firstOrNull { it.name == initial }, categories = categories,
                transactions = transactions, scheduledLimits = scheduledLimits,
            )
        }
    }
}

@Composable
private fun CopyLimitsDialog(
    source: YearMonth,
    candidates: List<CategoryLimit>,
    saving: Boolean,
    error: String?,
    onClose: () -> Unit,
    onCopy: (Set<String>) -> Unit,
) {
    var selected by rememberSaveable(source.toString()) {
        mutableStateOf(ArrayList(candidates.map { it.name }))
    }
    val selectedNames = candidates.map { it.name }.filter { it in selected }.toSet()
    ArcanumSheet(
        onDismissRequest = { if (!saving) onClose() },
        title = { Text("Reaproveitar limites") },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                Text(
                    if (candidates.isEmpty()) "Todos os limites de ${monthLabel(source).lowercase()} já foram configurados."
                    else "Escolha quais categorias de ${monthLabel(source).lowercase()} quer adicionar ao mês em exibição.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                candidates.forEach { limit ->
                    val checked = limit.name in selectedNames
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .toggleable(checked, enabled = !saving, role = Role.Checkbox) { enabled ->
                                selected = ArrayList(if (enabled) selected + limit.name else selected - limit.name)
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(checked, onCheckedChange = null, enabled = !saving)
                        Text(limit.name, Modifier.weight(1f))
                        Text(formatMoney(limit.cents))
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            SheetButton(
                onClick = { onCopy(selectedNames) },
                enabled = selectedNames.isNotEmpty() && !saving,
            ) { Text(if (saving) "Copiando…" else "Copiar (${selectedNames.size})") }
        },
        dismissButton = {
            TextButton(onClick = onClose, enabled = !saving) { Text("Cancelar") }
        },
    )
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
