package br.com.contasalfa.feature

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.AlertDialog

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
            ArcanumBackButton(onClick = back)
            Text(monthLabel(month), style = MaterialTheme.typography.titleMedium)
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
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically) {
                                        if (onTools == null || budget.plannedIncomeCents == 0L || budget.freeMarginCents < 0L) {
                                            Text("Planejamento mensal", style = MaterialTheme.typography.titleMedium)
                                        }
                                        if (budget.plannedIncomeCents > 0L || budget.freeMarginCents < 0L) {
                                            Text(if (budget.freeMarginCents < 0) "Plano furado" else "Plano equilibrado",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (budget.freeMarginCents < 0L) MaterialTheme.colorScheme.error
                                                    else br.com.contasalfa.app.incomeAccent())
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Column(Modifier.weight(1f)) {
                                            Text(if (budget.freeMarginCents < 0) "Déficit no plano" else "Disponível para distribuir")
                                            Text(formatMoney(budget.freeMarginCents), style = MaterialTheme.typography.headlineMedium,
                                                color = planTint)
                                            androidx.compose.material3.Button(onClick = {
                                                if (onAdjustPlan != null) onAdjustPlan()
                                                else scrollScope.launch { planPosition.bringIntoView() }
                                            }) { Text("Ajustar plano") }
                                        }
                                        if (budget.plannedIncomeCents > 0) {
                                            val fraction = limitUsageRatio(distributed, budget.plannedIncomeCents)
                                            Box(Modifier.size(108.dp), contentAlignment = Alignment.Center) {
                                                CircularProgressIndicator(
                                                    progress = { fraction.coerceIn(0f, 1f) },
                                                    modifier = Modifier.fillMaxSize().padding(4.dp),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                    strokeWidth = 11.dp,
                                                )
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text("${kotlin.math.round(fraction * 100).toInt()}%")
                                                    Text("distribuído", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                    HorizontalDivider()
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Column(Modifier.weight(1f)) {
                                            Text("Entradas previstas", style = MaterialTheme.typography.labelMedium)
                                            Text(formatMoney(budget.plannedIncomeCents), style = MaterialTheme.typography.titleSmall)
                                        }
                                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                            Text("Total planejado", style = MaterialTheme.typography.labelMedium)
                                            Text(formatMoney(distributed), style = MaterialTheme.typography.titleSmall)
                                        }
                                    }
                                }
                                PlanNotice(budget.planOverrunCents, onPlanTool, compact = true)
                            }
                            1 -> {
                                SectionCard {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Text("Distribuição do mês", style = MaterialTheme.typography.titleMedium)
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
                                        Box(Modifier.fillMaxWidth().then(if (open == null) Modifier else Modifier.clickable(onClick = open))) {
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                ReferenceItemGlyph(label, Modifier.size(16.dp), tint)
                                                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                                                Text(formatMoney(cents), style = MaterialTheme.typography.titleSmall)
                                            }
                                        }
                                        val share = if (budget.plannedIncomeCents > 0L)
                                            limitUsageRatio(cents, budget.plannedIncomeCents).coerceIn(0f, 1f) else 0f
                                        Box(Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(9.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)) {
                                            if (share > 0f) Box(Modifier.fillMaxWidth(share).fillMaxHeight()
                                                .background(tint, RoundedCornerShape(9.dp)))
                                        }
                                    }
                                }
                            }
                            2 -> {
                                if (onGoals != null && onReserve != null) SectionCard {
                                    Text("Seus objetivos", style = MaterialTheme.typography.titleMedium)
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
                                        Text("Ferramentas", style = MaterialTheme.typography.titleMedium)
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
                if (removeWeekly != null) AlertDialog(
                    onDismissRequest = { if (!saving) removeWeeklyKey = null },
                    title = { Text("Remover limite semanal?") },
                    text = { Text(removeWeekly.name) },
                    confirmButton = {
                        ContextAction(enabled = !saving, onClick = {
                            limitRegistration.weekly(removeWeekly.name, removeWeekly.cents, null) { removeWeeklyKey = null }
                        }) { Text("Remover") }
                    },
                    dismissButton = { ContextAction(enabled = !saving, onClick = { removeWeeklyKey = null }) { Text("Cancelar") } },
                )
                if (rules.weeklyLimits.isNotEmpty()) {
                    SectionCard {
                        Text("Limites semanais", style = MaterialTheme.typography.titleMedium)
                        Text("Segunda a domingo", style = MaterialTheme.typography.bodyMedium)
                        rules.weeklyLimits.values.sortedBy { it.name }.forEach { limit ->
                            val used = categorySpending(week, limit.name).cents
                            OverviewLine(limit.name, "${formatMoney(used)} de ${formatMoney(limit.cents)}",
                                formatMoney(limit.cents - used))
                            ContextAction(enabled = !saving, onClick = { removeWeeklyKey = limitCategoryKey(limit.name) }) {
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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(selectedLimit?.name ?: "Limite total", style = MaterialTheme.typography.labelSmall)
                        Text(effective?.let(::formatMoney) ?: "Sem limite", style = MaterialTheme.typography.headlineSmall)
                        Text("Utilizado: ${formatMoney(used)}")
                        if (effective != null) {
                            val remaining = effective - used
                            Text(if (remaining < 0) "Excedido: ${formatMoney(-remaining)}"
                                else "Restante: ${formatMoney(remaining)}",
                                color = if (remaining < 0) colors.error else colors.onSurfaceVariant)
                        }
                        if (selectedLimit != null) {
                            androidx.compose.material3.FilledTonalButton(onClick = { selectedLimitName = null }) { Text("Ver geral") }
                            androidx.compose.material3.FilledTonalButton(onClick = { editing = selectedLimit.name }) { Text("Ajustar") }
                        }
                    }
                    if (effective != null && effective > 0) {
                        val segments = if (selectedUsage != null) listOf(selectedUsage) else categoryUsage
                        val plotted = segments.sumOf { it.second.cents }
                        val free = (effective - plotted).coerceAtLeast(0L)
                        Surface(shape = RoundedCornerShape(20.dp), color = colors.background,
                            border = BorderStroke(1.dp, colors.outlineVariant)) {
                            Column(Modifier.width(96.dp).padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Column(Modifier.fillMaxWidth().height(146.dp).clip(RoundedCornerShape(12.dp)), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    if (free > 0) Box(Modifier.fillMaxWidth().weight(free.toFloat())
                                        .background(br.com.contasalfa.app.incomeAccent().copy(alpha = .55f)))
                                    segments.asReversed().forEach { (limit, spending) ->
                                        if (spending.cents > 0) Box(Modifier.fillMaxWidth().weight(spending.cents.toFloat()).clip(RoundedCornerShape(6.dp))
                                            .background(if (selectedLimit != null && used > effective) colors.error
                                                else categoryColor(limit.name))
                                            .clickable(onClickLabel = limit.name) { select(limit.name) })
                                    }
                                }
                                Text("${(limitUsageRatio(used, effective) * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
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
              }
            }
            if (categoryUsage.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Categorias", style = MaterialTheme.typography.titleMedium)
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
                categoryUsage.chunked(2).forEach { row ->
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
                                    Text(limit.name, maxLines = 2, style = MaterialTheme.typography.labelLarge)
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(progress = { fraction.coerceIn(0f, 1f) },
                                                modifier = Modifier.fillMaxSize(), color = tint, strokeWidth = 5.dp)
                                            Text("${(fraction * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                                        }
                                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                            Text(formatMoney(remaining), style = MaterialTheme.typography.labelMedium, color = tint)
                                            Text(if (remaining < 0) "Excedido" else "Restante", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    if (remaining >= 0 && limitPresentation[limitCategoryKey(limit.name)]?.warns(spending.cents, limit.cents) == true) {
                                        Text("Faixa de atenção", style = MaterialTheme.typography.labelSmall)
                                    }
                                    HorizontalDivider()
                                    Text("Limite: ${formatMoney(limit.cents)}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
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
            AlertDialog(onDismissRequest = { if (!saving) removingLimit = null }, title = { Text("Remover limite?") },
                text = {
                    Column {
                        Text("Remover o limite de ${limit.name}. Os lançamentos da categoria serão preservados.")
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                },
                confirmButton = {
                    ContextAction(enabled = !saving, onClick = {
                        onSaveLimit(CategoryLimitChange(limit.name, limit.name, null, limit.symbol, limit.recurring)) {
                            removingLimit = null
                        }
                    }) { Text("Remover") }
                },
                dismissButton = { ContextAction(enabled = !saving, onClick = { removingLimit = null }) { Text("Cancelar") } })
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
