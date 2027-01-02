package br.com.contasalfa.feature

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import br.com.contasalfa.data.ReserveAccountBalance
import br.com.contasalfa.data.EMERGENCY_RESERVE_ID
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
    fixedRegistration: FixedRegistrationAccess? = null,
    limitRegistration: LimitRegistrationAccess? = null,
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
    onGoals: (() -> Unit)? = null,
    onReserve: (() -> Unit)? = null,
    onAdjustPlan: (() -> Unit)? = null,
    limitPresentation: Map<String, br.com.contasalfa.data.LimitPresentation> = emptyMap(),
    onLimitPresentation: (String, br.com.contasalfa.data.LimitPresentation?) -> Unit = { _, _ -> },
    onLimitEntries: ((String) -> Unit)? = null,
    objectives: List<ReserveAccountBalance> = emptyList(),
    onObjective: (String) -> Unit = {},
    onSimulator: (() -> Unit)? = null,
    onProjections: (() -> Unit)? = null,
    onCalendar: (() -> Unit)? = null,
    onOpenLimits: (() -> Unit)? = null,
    onBackFromLimits: (() -> Unit)? = null,
    onBackFromRecords: (() -> Unit)? = null,
    onBackToHome: (() -> Unit)? = null,
) {
    val month = summary.month
    val budget = calculateMonthlyBudget(summary, br.com.contasalfa.DemoEnvironment.today())
    var configureLimit by rememberSaveable(month.toString()) { mutableStateOf<String?>(null) }
    var limitMenu by rememberSaveable(month.toString()) { mutableStateOf<String?>(null) }
    var removingLimit by rememberSaveable(month.toString()) { mutableStateOf<String?>(null) }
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
    val limitsOnly = onBackFromLimits != null
    val recordsOnly = onBackFromRecords != null
    val splitDestinations = onOpenLimits != null
    val back = onBackFromLimits ?: onBackFromRecords
    val showLegacyRecords = recordsOnly || !limitsOnly && !splitDestinations
    val screenTitle = when {
        limitsOnly -> null
        recordsOnly -> "Registros do plano"
        onTools == null -> "Planejar"
        else -> null
    }
    FinanceScreen(title = screenTitle) {
        if (limitsOnly && back != null) {
            ReferenceHeader(back, onTools) { MonthPill(month, true, onMonth) }

        } else if (back != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ArcanumBackButton(onClick = back)
                Text(monthLabel(month), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!limitsOnly && !recordsOnly) {
            val panels = rememberScreenModules("Planejamento mensal", "Distribuição do mês", "Seus objetivos", "Ferramentas")
            if (onTools != null) panels.Header("Planejar") {
                ReferenceHeader(onBackToHome, onTools) { MonthPill(month, true, onMonth) }
            } else Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { MonthPill(month, onMonth) }
            val distributed = budget.plannedIncomeCents - budget.freeMarginCents
            val distribution = listOf(
                "Contas fixas" to budget.plannedFixedCents,
                "Cartões e parcelas" to budget.plannedOtherObligationsCents,
                "Limites de gastos" to (budget.plannedEverydayLimitCents ?: 0L),
                "Dinheiro a guardar" to budget.plannedSavingsCents,
            )
            val planTint = if (budget.freeMarginCents < 0L) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurface
            panels.visible.forEach { index ->
                androidx.compose.runtime.key(index) {
                    panels.Block(index) {
                        when (index) {
                            0 -> {
                                SectionCard {
                                    val deficit = budget.freeMarginCents < 0L
                                    if (onTools == null || budget.plannedIncomeCents == 0L || deficit) {
                                        FormLabel("Planejamento mensal", br.com.contasalfa.app.ArcanumLineIcons.Chart)
                                    }
                                    if (budget.plannedIncomeCents > 0L || deficit) {
                                        StatusMark(if (deficit) "Plano furado" else "Plano equilibrado",
                                            ink = if (deficit) MaterialTheme.colorScheme.error else br.com.contasalfa.app.incomeAccent())
                                    }
                                    Text(if (deficit) "Déficit no plano" else "Disponível para distribuir",
                                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatMoney(budget.freeMarginCents), style = MaterialTheme.typography.titleLarge, color = planTint)
                                    if (budget.plannedIncomeCents > 0L) {
                                        val fraction = limitUsageRatio(distributed, budget.plannedIncomeCents)
                                        LinearProgressIndicator(progress = { fraction.coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth().height(8.dp),
                                            color = if (deficit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                                        Text("${kotlin.math.round(fraction * 100).toInt()}% distribuído",
                                            style = MaterialTheme.typography.labelMedium, color = planTint)
                                    }
                                    OverviewLine("Entradas previstas", "", formatMoney(budget.plannedIncomeCents))
                                    OverviewLine("Total planejado", "", formatMoney(distributed))
                                    SheetButton(onClick = {
                                        if (onAdjustPlan != null) onAdjustPlan()
                                        else scrollScope.launch { planPosition.bringIntoView() }
                                    }) { Text("Ajustar plano") }
                                }
                                PlanNotice(budget.planOverrunCents, onPlanTool, compact = true)
                            }
                            1 -> {
                                SectionCard {
                                    PanelTitle("Distribuição do mês",br.com.contasalfa.app.ArcanumLineIcons.Chart) {
                                        onAdjustPlan?.let { adjust -> androidx.compose.material3.FilledTonalButton(onClick = adjust) { Text("Ajustar") } }
                                    }
                                    distribution.forEachIndexed { index, (label, cents) ->
                                        val colors = MaterialTheme.colorScheme
                                        val tint = if (br.com.contasalfa.app.LocalLinha.current)
                                            listOf(0xFFE7B0D5, 0xFFAE96FC, 0xFFE9C77D, 0xFF79C9AD).map { androidx.compose.ui.graphics.Color(it) }[index]
                                        else listOf(colors.primary, colors.secondary, colors.tertiary, colors.primary)[index]
                                        val open = when (index) {
                                            0 -> onAdjustPlan
                                            1 -> onCards
                                            2 -> onOpenLimits
                                            else -> onAdjustPlan
                                        }
                                        val share = if (budget.plannedIncomeCents > 0L)
                                            limitUsageRatio(cents, budget.plannedIncomeCents).coerceIn(0f, 1f) else 0f
                                        Column(Modifier.fillMaxWidth().then(if (open == null) Modifier else Modifier.clickable(onClick = open))
                                            .heightIn(min = 56.dp).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                ReferenceItemGlyph(label, Modifier.size(22.dp), tint)
                                                Column(Modifier.weight(1f)) {
                                                    Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                                                    Text(formatMoney(cents), style = MaterialTheme.typography.titleSmall)
                                                }
                                                if (open != null) Icon(br.com.contasalfa.app.ArcanumLineIcons.ChevronRight, null,
                                                    modifier = Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                                            }
                                            LinearProgressIndicator(progress = { share }, modifier = Modifier.fillMaxWidth().height(6.dp),
                                                color = tint, trackColor = colors.surfaceContainerHighest)
                                        }
                                    }
                                }
                            }
                            2 -> {
                                if (onGoals != null && onReserve != null) SectionCard {
                                    SectionLabel("Seus objetivos",objectives.size)
                                    objectives.forEach { (account, saved) ->
                                        val reserve = account.id == EMERGENCY_RESERVE_ID
                                        val ratio = limitUsageRatio(saved, account.targetCents).coerceIn(0f, 1f)
                                        HorizontalDivider()
                                        Surface(onClick = { onObjective(account.id) }, modifier = Modifier.fillMaxWidth(),
                                            color = MaterialTheme.colorScheme.surface) {
                                            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically) {
                                                    Text(account.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                                    if (!reserve && account.targetCents > 0)
                                                        Text("${(ratio * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                                }
                                                Text(formatMoney(saved), style = MaterialTheme.typography.titleLarge)
                                                if (!reserve && account.targetCents > 0) {
                                                    Text("de ${formatMoney(account.targetCents)}", style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    LinearProgressIndicator(progress = { ratio },
                                                        modifier = Modifier.fillMaxWidth().height(5.dp))
                                                }
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = onGoals, modifier = Modifier.weight(1f)) { Text("Ver metas") }
                                        OutlinedButton(onClick = onReserve, modifier = Modifier.weight(1f)) { Text("Ver reserva") }
                                    }
                                }
                            }
                            3 -> {
                                if (onSimulator != null && onProjections != null && onCalendar != null && onGoals != null) {
                                    SectionCard {
                                        PanelTitle("Ferramentas",br.com.contasalfa.app.ArcanumLineIcons.Sliders)
                                        val openLimits = onOpenLimits ?: { scrollScope.launch { limitsPosition.bringIntoView() }; Unit }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            PlanningTool("Limites", "Orçamento por categoria", Icons.Default.Settings, openLimits, Modifier.weight(1f))
                                            PlanningTool("Metas", "Acompanhar objetivos", Icons.Default.Star, onGoals, Modifier.weight(1f))
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            PlanningTool("Simulador", "Testar hipóteses", Icons.Default.Info, onSimulator, Modifier.weight(1f))
                                            PlanningTool("Projeções", "Ver próximos meses", Icons.Default.List, onProjections, Modifier.weight(1f))
                                        }
                                        PlanningTool("Calendário", "Vencimentos e eventos", Icons.Default.DateRange, onCalendar, Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (showLegacyRecords) {
            OutlinedButton(onClick = onCards, modifier = Modifier.fillMaxWidth().bringIntoViewRequester(planPosition)) { Text("Cartões") }
            FixedCard(fixed, true, {}, { creatingFixed = true }, onFixedPaid, onEndFixed,
                budget.statementCents, summary.creditPaid, onStatementPaid, saving, onManageFixed = onManageFixed,
                onMarkFixed = onMarkFixed, onManageStatement = onManageStatement, competence = month)
            if (fixed.isNotEmpty()) Text("A competência define o plano. A data do pagamento define o mês do saldo real.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (limitsOnly || !splitDestinations) {
            var limitOrder by rememberSaveable { mutableStateOf(0) }
            var selectedLimitName by rememberSaveable(month.toString()) { mutableStateOf<String?>(null) }
            val categoryUsage = remember(limits, transactions, limitOrder) {
                val usage = limits.map { limit -> limit to categorySpending(transactions, limit.name) }
                when (limitOrder) {
                    1 -> usage.sortedWith(compareBy<Pair<CategoryLimit, br.com.contasalfa.finance.CategoryLimitSpending>> {
                        it.first.cents - it.second.cents
                    }.thenBy { limitCategoryKey(it.first.name) })
                    2 -> usage.sortedWith(compareByDescending<Pair<CategoryLimit, br.com.contasalfa.finance.CategoryLimitSpending>> {
                        limitUsageRatio(it.second.cents, it.first.cents)
                    }.thenBy { limitCategoryKey(it.first.name) })
                    else -> usage.sortedBy { limitCategoryKey(it.first.name) }
                }
            }
            val selectedUsage = categoryUsage.firstOrNull { (limit, _) -> limit.name == selectedLimitName }
            val selectedLimit = selectedUsage?.first
            val colors = MaterialTheme.colorScheme
            var showBreakdown by rememberSaveable(month.toString()) { mutableStateOf(false) }
            var sorting by rememberSaveable { mutableStateOf(false) }
            val palette = if (br.com.contasalfa.app.LocalLinha.current) listOf(
                androidx.compose.ui.graphics.Color(0xFF79C9AD), androidx.compose.ui.graphics.Color(0xFF89B4FA),
                androidx.compose.ui.graphics.Color(0xFFE7B0D5), androidx.compose.ui.graphics.Color(0xFFE9C77D)
            ) else listOf(colors.primary, colors.tertiary, colors.secondary)
            if (limitsOnly && limitRegistration != null) {
                val rules by limitRegistration.rules.collectAsStateWithLifecycle(br.com.contasalfa.data.RegistrationRules())
                val week by limitRegistration.week.collectAsStateWithLifecycle(emptyList())
                var removeWeeklyKey by rememberSaveable { mutableStateOf<String?>(null) }
                val removeWeekly = removeWeeklyKey?.let { rules.weeklyLimits[it] }
                if (removeWeekly != null) ArcanumSheet(
                    onDismissRequest = { if (!saving) removeWeeklyKey = null },
                    title = { Text("Remover limite semanal?") },
                    text = {
                        MovementPanel(removeWeekly.name, br.com.contasalfa.app.ArcanumLineIcons.Calendar,
                            listOf("Período" to "Segunda a domingo",
                                "Utilizado" to formatMoney(categorySpending(week, removeWeekly.name).cents)),
                            "Limite semanal" to formatMoney(removeWeekly.cents))
                        ReadingNote("Apenas o limite semanal será removido. Os lançamentos permanecem.", warning = true)
                        error?.let { Text(it, color = colors.error) }
                    },
                    confirmButton = {
                        SheetButton(enabled = !saving, destructive = true, onClick = {
                            limitRegistration.weekly(removeWeekly.name, removeWeekly.cents, null) { removeWeeklyKey = null }
                        }) { Text("Remover") }
                    },
                    dismissButton = { ContextAction(enabled = !saving, onClick = { removeWeeklyKey = null }) { Text("Cancelar") } },
                )
                if (rules.weeklyLimits.isNotEmpty()) {
                    SectionCard {
                        PanelTitle("Limites semanais",br.com.contasalfa.app.ArcanumLineIcons.Calendar)
                        Text("Segunda a domingo", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        rules.weeklyLimits.values.sortedBy { it.name }.forEachIndexed { index, limit ->
                            if (index > 0) androidx.compose.material3.HorizontalDivider()
                            val spending = categorySpending(week, limit.name)
                            val used = spending.cents
                            val room = limit.cents - used
                            val tone = if (room < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            AmountLine(limit.name, formatMoney(limit.cents), "Utilizado · ${formatMoney(used)}")
                            LinearProgressIndicator(progress = { (used.toFloat() / limit.cents.coerceAtLeast(1L)).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp), color = tone)
                            AmountLine(if (room < 0) "Acima do limite" else "Disponível na semana",
                                formatMoney(kotlin.math.abs(room)), strong = true, ink = tone)
                            if (spending.entries.isNotEmpty()) {
                                var expanded by rememberSaveable(limit.name) { mutableStateOf(false) }
                                ArcanumActionRow(if (expanded) "Ocultar gastos da semana" else "Ver gastos da semana") {
                                    expanded = !expanded
                                }
                                if (expanded) spending.entries.sortedByDescending { it.dateEpochDay }.forEach { entry ->
                                    OverviewLine(entry.description.ifBlank { limit.name },
                                        java.time.LocalDate.ofEpochDay(entry.dateEpochDay).format(transactionDateFormat),
                                        formatMoney(entry.amountCents))
                                }
                            }
                            ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !saving, onClick = { removeWeeklyKey = limitCategoryKey(limit.name) }) {
                                Text("Remover limite semanal")
                            }
                        }
                    }
                }
            }
            fun categoryColor(name: String) = limitPresentation[limitCategoryKey(name)]?.color?.let {
                androidx.compose.ui.graphics.Color(it or 0xff000000.toInt())
            } ?: palette[limits.indexOfFirst { it.name == name }.coerceAtLeast(0) % palette.size]
            fun select(name: String) { selectedLimitName = name.takeUnless { it == selectedLimitName } }
            val budgetLimit = selectedLimit?.cents ?: summary.limitCents
            val budgetUsed = selectedUsage?.second?.cents ?: summary.categoryLimitUsedCents ?: 0L
            val beyondBudget = budgetLimit != null && budgetUsed > budgetLimit
            if (limits.isEmpty() && budgetLimit == null) {
                ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Gauge, "Sem limites definidos",
                    "Escolha quanto pode gastar em cada categoria e veja o que ainda resta.",
                    Modifier.bringIntoViewRequester(limitsPosition),
                    primaryLabel = "Adicionar limite", onPrimary = { editing = "" },
                    secondaryLabel = "Sugerir categorias", onSecondary = { suggesting = true })
            } else
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                color = if (beyondBudget) colors.errorContainer else colors.surfaceContainerLow) {
              Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().bringIntoViewRequester(limitsPosition)) {
                    SectionHeading(if (limitsOnly) "Orçamento de gastos" else "Limites do dia a dia", Icons.Default.DateRange, if (limitsOnly) "+ Limite" else "Adicionar") {
                        editing = ""
                    }
                }
                val effective = budgetLimit
                val used = budgetUsed
                val surfaceColor = if (beyondBudget) colors.errorContainer else colors.surfaceContainerLow
                val emphasis = br.com.contasalfa.app.readableRoleColor(if (beyondBudget) colors.error else colors.primary, surfaceColor)
                Text(selectedLimit?.name ?: "Limite total", style = MaterialTheme.typography.labelLarge)
                Text(effective?.let(::formatMoney) ?: "Sem limite", style = MaterialTheme.typography.titleLarge)
                if (effective != null && effective > 0L) {
                    val segments = if (selectedUsage != null) listOf(selectedUsage) else categoryUsage
                    val free = (effective - segments.sumOf { it.second.cents }).coerceAtLeast(0L)
                    Row(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(8.dp)),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        segments.forEach { (limit, spending) ->
                            if (spending.cents > 0L) Box(Modifier.fillMaxHeight().weight(spending.cents.toFloat())
                                .background(if (selectedLimit != null && used > effective) colors.error else categoryColor(limit.name))
                                .clickable(onClickLabel = limit.name) { select(limit.name) })
                        }
                        if (free > 0L) Box(Modifier.fillMaxHeight().weight(free.toFloat()).background(colors.outlineVariant))
                    }
                }
                Text("Utilizado: ${formatMoney(used)}", style = MaterialTheme.typography.bodyMedium)
                if (effective != null) {
                    val remaining = effective - used
                    Text(if (remaining < 0) "Excedido: ${formatMoney(-remaining)}" else "Restante: ${formatMoney(remaining)}",
                        color = emphasis, style = MaterialTheme.typography.titleSmall)
                    if (effective > 0L) Text("${(limitUsageRatio(used, effective) * 100).toInt()}% do limite",
                        style = MaterialTheme.typography.labelMedium)
                }
                if (selectedLimit != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ContextAction(onClick = { selectedLimitName = null }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Ver geral") }
                    androidx.compose.material3.Button(onClick = { editing = selectedLimit.name },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Ajustar") }
                }
                if (categoryUsage.isNotEmpty()) {
                    HorizontalDivider(color = colors.outlineVariant)
                    val selectedIndex = categoryUsage.indexOfFirst { it.first.name == selectedLimitName }
                    FilterChipRow(categoryUsage.map { it.first.name },
                        if (selectedIndex >= 0) setOf(selectedIndex) else emptySet(),
                        leadingColors = categoryUsage.map { categoryColor(it.first.name) },
                    ) { index ->
                        select(categoryUsage[index].first.name)
                    }
                }
                val baseCents = summary.categoryLimitBaseCents
                if (baseCents != null) {
                    androidx.compose.material3.FilledTonalButton(onClick = { showBreakdown = !showBreakdown }) {
                        Text(if (showBreakdown) "Ocultar detalhes do orçamento" else "Detalhes do orçamento")
                    }
                    if (showBreakdown) {
                        OverviewLine("Limite-base", "Valor reservado no plano", formatMoney(baseCents))
                        OverviewLine("Restante por categoria", "Soma dos saldos positivos",
                            formatMoney(summary.categoryLimitRemainingCents ?: 0L))
                    }
                }
                summary.limitCents?.takeIf { limits.isEmpty() }?.let { previous ->
                    Text("Limite anterior: ${formatMoney(previous)}. Distribua esse valor entre as categorias que quiser.")
                }
                if (limits.isEmpty()) {
                    Text("Sem limites por categoria", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.material3.FilledTonalButton(onClick = { suggesting = true }) { Text("Sugerir categorias") }
                }
              }
            }
            if (copyCandidates.isNotEmpty()) {
                ArcanumActionRow("Reaproveitar limites de ${monthLabel(previousMonth).lowercase()}",
                    { copyPreview = true }, enabled = !saving)
            }
            copiedLimits?.let { count ->
                ReadingNote(when (count) {
                    0 -> "Nenhum limite novo para copiar."
                    1 -> "1 limite copiado."
                    else -> "$count limites copiados."
                })
            }
            if (categoryUsage.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Categorias", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Box {
                        androidx.compose.material3.FilledTonalButton(onClick = { sorting = true }) { Text("Organizar") }
                        DropdownMenu(expanded = sorting, onDismissRequest = { sorting = false }) {
                            listOf("Nome", "Restante", "Uso").forEachIndexed { index, label ->
                                DropdownMenuItem(text = { Text(label) }, onClick = {
                                    sorting = false
                                    limitOrder = index
                                }, leadingIcon = if (limitOrder == index) ({
                                    Icon(Icons.Default.Check, contentDescription = "Ordenação atual")
                                }) else null)
                            }
                        }
                    }
                }
                val columns = if (compactTextSpace()) 1 else 2
                categoryUsage.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (limit, spending) ->
                            val active = selectedLimitName == limit.name
                            val remaining = limit.cents - spending.cents
                            val tint = if (remaining < 0) colors.error else categoryColor(limit.name)
                            val fraction = limitUsageRatio(spending.cents, limit.cents)
                            Surface(
                                onClick = { select(limit.name) },
                                modifier = Modifier.weight(1f).heightIn(min = 172.dp).semantics { selected = active },
                                shape = RoundedCornerShape(14.dp),
                                color = if (remaining < 0) colors.errorContainer else colors.surfaceContainer,
                                contentColor = if (remaining < 0) colors.onErrorContainer else colors.onSurface,
                                border = if (active) BorderStroke(2.dp, tint) else null,
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween) {
                                        LimitGlyph(limit.symbol)
                                        Box {
                                            IconButton(onClick = { limitMenu = limit.name }) {
                                                Icon(Icons.Default.MoreVert, contentDescription = "Opções de ${limit.name}")
                                            }
                                            DropdownMenu(expanded = limitMenu == limit.name, onDismissRequest = { limitMenu = null }) {
                                                DropdownMenuItem(text = { Text("Editar limite e ícone") }, onClick = {
                                                    limitMenu = null
                                                    editing = limit.name
                                                })
                                                if (onLimitEntries != null) {
                                                    DropdownMenuItem(text = { Text("Ver lançamentos") }, onClick = {
                                                        limitMenu = null
                                                        onLimitEntries(limit.name)
                                                    })
                                                }
                                                DropdownMenuItem(text = { Text("Cor e aviso") }, onClick = {
                                                    limitMenu = null
                                                    configureLimit = limit.name
                                                })
                                                DropdownMenuItem(text = { Text("Remover") }, onClick = {
                                                    limitMenu = null
                                                    removingLimit = limit.name
                                                })
                                            }
                                        }
                                    }
                                    Text(limit.name, style = MaterialTheme.typography.titleSmall)
                                    val tile = if (remaining < 0) colors.errorContainer else colors.surfaceContainer
                                    val ink = br.com.contasalfa.app.readableRoleColor(tint, tile)
                                    androidx.compose.material3.LinearProgressIndicator(progress = { fraction.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(6.dp), color = ink, trackColor = colors.outlineVariant)
                                    Text("${(fraction * 100).toInt()}% utilizado", style = MaterialTheme.typography.labelSmall)
                                    Text(if (remaining < 0) "Excedido" else "Restante", style = MaterialTheme.typography.labelMedium)
                                    Text(formatMoney(remaining), style = MaterialTheme.typography.titleSmall, color = ink)
                                    if (remaining >= 0 && limitPresentation[limitCategoryKey(limit.name)]?.warns(spending.cents, limit.cents) == true) {
                                        Text("Faixa de atenção", style = MaterialTheme.typography.labelSmall)
                                    }
                                    HorizontalDivider()
                                    Text("Limite: ${formatMoney(limit.cents)}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        if (columns == 2 && row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                selectedUsage?.let { (limit, spending) ->
                    LimitRow(limit.name, spending.cents, limit.cents, spending.entries, icon = limit.symbol)
                    androidx.compose.material3.FilledTonalButton(onClick = { editing = limit.name }) { Text("Ajustar ${limit.name}") }
                    androidx.compose.material3.FilledTonalButton(onClick = { configureLimit = limit.name }) { Text("Cor e aviso de ${limit.name}") }
                }
            }
            if (limitsOnly && (limits.isNotEmpty() || budgetLimit != null)) OutlinedButton(
                onClick = { editing = "" }, enabled = !saving, modifier = Modifier.fillMaxWidth(),
            ) { Text("Adicionar limite") }
        }
        if (showLegacyRecords) {
            SavingsSettings(month, summary.savingsTargetCents, summary.savedCents, saving, onSaveSavings)
            projection?.let { FinancialProjectionCard(it) }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    removingLimit?.let { name ->
        limits.firstOrNull { it.name == name }?.let { limit ->
            LimitRemoval(limit, saving, error, { removingLimit = null }) {
                onSaveLimit(CategoryLimitChange(limit.name, limit.name, null, limit.symbol, limit.recurring)) {
                    removingLimit = null
                }
            }
        }
    }
    configureLimit?.let { name ->
        LimitPresentationEditor(name, limitPresentation[limitCategoryKey(name)], { configureLimit = null }) { value ->
            onLimitPresentation(name, value)
            configureLimit = null
        }
    }
    if (creatingFixed) FixedRegistration(fixedRegistration, busy = saving, error = error, close = { creatingFixed = false }) { draft ->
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
                transactions = transactions, scheduledLimits = scheduledLimits, registration = limitRegistration,
            )
        }
    }
}

@Composable
private fun PlanningTool(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    onOpen: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onOpen, modifier = modifier.heightIn(min = 64.dp),
        shape = RoundedCornerShape(12.dp), color = colors.surfaceContainerHigh) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(17.dp), tint = colors.primary)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(detail, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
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
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MovementPanel("Categorias disponíveis", br.com.contasalfa.app.ArcanumLineIcons.Calendar,
                    listOf("Origem" to monthLabel(source), "Destino" to monthLabel(source.plusMonths(1))),
                    "Selecionadas" to "${selectedNames.size} de ${candidates.size}")
                if (candidates.isEmpty()) ArcanumEmptyMessage("Todos os limites de ${monthLabel(source).lowercase()} já foram configurados.")
                else ContextAction(enabled = !saving, onClick = {
                    selected = if (selectedNames.size == candidates.size) arrayListOf() else ArrayList(candidates.map { it.name })
                }) { Text(if (selectedNames.size == candidates.size) "Limpar seleção" else "Selecionar todas") }
                candidates.forEach { limit ->
                    val checked = limit.name in selectedNames
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(if (checked) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface)
                            .toggleable(checked, enabled = !saving, role = Role.Checkbox) { enabled ->
                                selected = ArrayList(if (enabled) selected + limit.name else selected - limit.name)
                            }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(checked, onCheckedChange = null, enabled = !saving)
                        Column(Modifier.weight(1f)) {
                            Text(limit.name, style = MaterialTheme.typography.titleSmall)
                            Text(formatMoney(limit.cents), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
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
            ContextAction(onClick = onClose, enabled = !saving) { Text("Cancelar") }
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
    val parsedSaved = if (savedInput.isBlank()) 0L else br.com.contasalfa.finance.parseSettlementMoney(savedInput)
    SectionCard {
        PanelTitle("Meta de dinheiro guardado",br.com.contasalfa.app.ArcanumLineIcons.Target)
        val targetError = targetInput.isNotBlank() && parsedTarget == null
        if (!targetError && parsedSaved != null && parsedTarget != null) {
            val fraction = limitUsageRatio(parsedSaved, parsedTarget)
            val gap = parsedTarget - parsedSaved
            AmountLine(when {
                gap > 0 -> "Falta guardar"
                gap < 0 -> "Acima da meta"
                else -> "Meta atingida"
            }, formatMoney(if (gap == 0L) parsedSaved else kotlin.math.abs(gap)),
                "${(fraction * 100).toInt()}% da meta", strong = true, ink = MaterialTheme.colorScheme.primary)
            LinearProgressIndicator(progress = { fraction.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        }
        AlfaField(targetInput, { targetInput = it }, label = { Text("Meta opcional") },
            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        if (targetError) ReadingNote("Informe uma meta válida ou deixe em branco.", warning = true)
        AlfaField(savedInput, { savedInput = it }, label = { Text("Já guardei no mês") },
            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            supportingText = { Text("Esse valor é separado do dinheiro disponível.") })
        if (parsedSaved == null) ReadingNote("Informe o valor já guardado ou zero.", warning = true)
        SheetButton(
            onClick = { parsedSaved?.let { onSave(parsedTarget, it) } },
            enabled = !busy && parsedSaved != null && (targetInput.isBlank() || parsedTarget != null),
        ) { Text("Salvar reserva") }
        if (targetInput != target?.let(::moneyInput).orEmpty() || savedInput != moneyInput(saved)) {
            ContextAction(onClick = {
                targetInput = target?.let(::moneyInput).orEmpty()
                savedInput = moneyInput(saved)
            }, modifier = Modifier.fillMaxWidth(), enabled = !busy) { Text("Restaurar campos") }
        }
    }
}
