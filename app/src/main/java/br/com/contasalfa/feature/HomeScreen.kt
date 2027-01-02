package br.com.contasalfa.feature

import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.List
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.FixedDraft
import br.com.contasalfa.data.CategoryLimit
import br.com.contasalfa.data.CategoryLimitChange
import br.com.contasalfa.finance.ScheduledCategoryLimit
import kotlinx.coroutines.flow.Flow
import br.com.contasalfa.data.LimitIcon
import br.com.contasalfa.data.HomeDensity
import br.com.contasalfa.data.HomeDisplay
import br.com.contasalfa.data.originalDisplay
import br.com.contasalfa.data.HomeModule
import br.com.contasalfa.data.originalModules
import br.com.contasalfa.data.HomeLayout
import androidx.compose.material3.DropdownMenu
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.DropdownMenuItem
import br.com.contasalfa.app.ArcanumLineIcons
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.Settings
import br.com.contasalfa.app.LocalAlfaDark
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.material.icons.filled.Check
import br.com.contasalfa.app.incomeAccent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.app.ColorRole
import br.com.contasalfa.app.roleColor
import br.com.contasalfa.mascot.MascotAvatar
import br.com.contasalfa.mascot.MascotPresentation
import br.com.contasalfa.mascot.MascotExpression
import java.time.YearMonth
import java.time.LocalDate
import br.com.contasalfa.finance.MonthlyBudget
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.categorySpending
import br.com.contasalfa.app.AlfaTokens
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
internal fun HomeScreen(
    summary: MonthlySummary,
    month: YearMonth,
    onBudget: () -> Unit,
    onFixedCenter: () -> Unit = onBudget,
    onSettings: () -> Unit,
    onToggleTheme: (() -> Unit)? = null,
    recent: List<TransactionEntity>,
    onViewTransactions: () -> Unit,
    onViewOverview: () -> Unit,
    onEditTransaction: (Long) -> Unit,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    showMascot: Boolean,
    privateHome: Boolean,
    onPrivateHomeChange: (Boolean) -> Unit,
    creditExposure: br.com.contasalfa.finance.CardCreditExposure? = null,
    onCards: (() -> Unit)? = null,
    calendar: br.com.contasalfa.finance.FinancialCalendar? = null,
    onCalendar: () -> Unit = {},
    onCalendarDay: (LocalDate) -> Unit = {},
    onUpcomingDay: (LocalDate) -> Unit = onCalendarDay,
    layout: HomeLayout = HomeLayout.ESSENTIAL,
    avatarFor: (MascotExpression) -> br.com.contasalfa.mascot.AvatarStyle = { br.com.contasalfa.mascot.AvatarStyle() },
    phraseFor: (MascotPresentation) -> String = { it.message },
    modules: List<HomeModule> = layout.originalModules,
    display: HomeDisplay = layout.originalDisplay,
    onModulesChange: (List<HomeModule>, HomeDisplay) -> Unit = { _, _ -> },
    agendaList: Boolean = false,
    onAgendaList: (Boolean) -> Unit = {},
    onLayoutChange: (HomeLayout) -> Unit = {},
    limits: List<CategoryLimit>,
    onAdjustLimits: () -> Unit,
    onSaveLimit: (CategoryLimitChange, () -> Unit) -> Unit,
    scheduledLimits: Flow<Map<String, ScheduledCategoryLimit>>? = null,
    planningBusy: Boolean,
    planningError: String?,
    fixed: List<FixedCommitment>,
    onMonth: (YearMonth) -> Unit,
    onFixedPaid: (String, Boolean) -> Unit,
    onCreateFixed: (FixedDraft) -> Unit,
    fixedRegistration: FixedRegistrationAccess? = null,
    limitRegistration: LimitRegistrationAccess? = null,
    onCreditPaid: (Boolean) -> Unit,
    onStatement: () -> Unit,
    cardShortcut: @Composable () -> Unit = {},
    onBackupReminder: (() -> Unit)? = null,
    onTools: (() -> Unit)? = null,
    onPlanTool: (() -> Unit)? = null,
    onDueTool: (() -> Unit)? = null,
    upcoming: List<br.com.contasalfa.finance.UpcomingPayment> = emptyList(),
    onManageFixed: ((FixedCommitment) -> Unit)? = null,
    onMarkFixed: ((FixedCommitment, Boolean) -> Unit)? = null,
    onManageStatement: (() -> Unit)? = null,
    cardInvoicesOutstandingCents: Long = 0,
    limitUsage: List<Pair<CategoryLimit, Long>>? = null,
    statementDetails: List<TransactionEntity> = recent.filter { it.creditGroup != null },
) {
    val today = br.com.contasalfa.DemoEnvironment.today()
    val status = calculateMonthlyBudget(summary, today)
    // The old manual statement and the card wallet are separate ledger sources.
    val displayedInvoiceTotal = status.statementCents + (summary.cardInvoiceCents ?: summary.cardBookedCents)
    val displayedInvoiceOutstanding = status.statementOutstandingCents + cardInvoicesOutstandingCents
    val presentation = homePresentation(summary, status, limitUsage)
    val mood = presentation.expression
    val mascot = presentation.takeIf { showMascot }
    val allowance = status.plannedEverydayLimitCents
    val projectedBalance = status.plannedBalanceCents
    val obligations = status.paymentCount
    val paid = status.paymentsSettled
    val negative = status.realBalanceCents < 0L
    val colors = MaterialTheme.colorScheme
    var suggesting by rememberSaveable(month.toString()) { mutableStateOf(false) }
    var configuringLimit by rememberSaveable(month.toString()) { mutableStateOf<String?>(null) }
    var creatingFixed by rememberSaveable(month.toString()) { mutableStateOf(false) }
    var showSpending by rememberSaveable(month.toString()) { mutableStateOf(false) }
    FinanceScreen(title = null, modifier = Modifier.testTag("home-scroll")) {
        var organizing by rememberSaveable { mutableStateOf(false) }
        if (onToggleTheme != null) {
            Column(Modifier.fillMaxWidth()) {
                ModuleTrigger("Início") { organizing = true }
                ReferenceHeader(null, onTools, onToggleTheme) { MonthPill(month, true, onMonth) }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                onTools?.let { ToolsButton(it) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { MonthPill(month, true, onMonth) }
                IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, "Ajustes") }
            }
        }
        var layoutMenuOpen by rememberSaveable { mutableStateOf(false) }
        if (organizing) HomeModuleEditor(layout, modules, display,
            HomeModule.entries.filter { it != HomeModule.DUE || onDueTool != null }, { organizing = false }) { order, updated ->
            onModulesChange(order, updated)
            organizing = false
        }
        if (onBackupReminder != null) {
            androidx.compose.material3.FilledTonalButton(onClick = onBackupReminder) { Text("Fazer backup dos dados") }
        }
        val privacyAction: @Composable () -> Unit = {
            androidx.compose.material3.FilledTonalButton(onClick = { onPrivateHomeChange(!privateHome) }) {
                Text(if (privateHome) "Mostrar valores" else "Ocultar valores")
            }
        }
        val linha = br.com.contasalfa.app.LocalLinha.current
        val supportingText = buildList {
            if (!negative && status.receivedIncomeCents > 0L) {
                add("de ${formatMoney(status.receivedIncomeCents)}")
            }
            if (status.daysLeft > 0) add(if (status.daysLeft == 1) "1 dia" else "${status.daysLeft} dias")
        }.joinToString(" · ")
        if (privateHome) {
            SectionCard {
                if (showMascot) MascotAvatar(
                    MascotPresentation(MascotExpression.CONFIDENT, ""), Modifier.size(72.dp), framed = false,
                )
                Text("Valores ocultos", style = MaterialTheme.typography.titleLarge)
                privacyAction()
            }
        } else Column(
            Modifier.fillMaxWidth().then(if (!LocalAlfaDark.current) Modifier.background(
                androidx.compose.ui.graphics.Brush.linearGradient(0f to (br.com.contasalfa.app.LocalReferenceSwatch.current?.rail ?: colors.surfaceVariant), .77f to colors.background)
            ) else Modifier).padding(top = 4.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            AnimatedContent(mascot?.let(phraseFor), label = "Comentário do Kyu") { message ->
                if (message != null) GojoBubble(message)
            }
            Box(Modifier.fillMaxWidth()) {
                BudgetDial(status, mascot, mascot?.expression?.let(avatarFor) ?: br.com.contasalfa.mascot.AvatarStyle())
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (linha && !negative && status.amountLabel == "Saldo real") "Saldo real disponível" else status.amountLabel,
                style = MaterialTheme.typography.labelLarge,
                color = if (negative) colors.error else colors.onSurfaceVariant,
            )
            HomeAmount(status.amountCents, negative)
            if (!linha && supportingText.isNotEmpty()) Text(
                supportingText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(if (linha) 2.dp else 12.dp))
            val statusColor = when {
                linha && mood == MascotExpression.HURT && !LocalAlfaDark.current -> androidx.compose.ui.graphics.Color(0xFF815308)
                status.alert -> colors.error
                status.neutral -> colors.onSurfaceVariant
                else -> incomeAccent()
            }
            if (linha) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Surface(shape = AlfaTokens.Pill, color = lerp(colors.surface, statusColor, .14f)) {
                        Text(if (status.neutral || negative) status.label else "${mascot?.let { br.com.contasalfa.mascot.mascotLabel(it.expression) } ?: status.label} · ${kotlin.math.round(status.arc * 100).toInt()}%",
                            Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall, color = statusColor)
                    }
                    Text("Previsto ${formatMoney(projectedBalance)}", style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant)
                }
            } else Surface(shape = AlfaTokens.Pill, color = lerp(colors.surface, statusColor, .14f)) {
                Row(
                    Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (status.alert) Text("!", color = statusColor, fontWeight = FontWeight.Bold)
                    else if (!status.neutral) Icon(Icons.Default.Check, null, Modifier.size(15.dp), tint = statusColor)
                    Text(status.label, style = MaterialTheme.typography.labelLarge, color = statusColor)
                }
            }

        }
        val small=compactTextSpace()
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            QuickAction("Receita",HomeAction.Income,onAddIncome,Modifier.weight(1f))
            QuickAction("Gasto",HomeAction.Expense,onAddExpense,Modifier.weight(1f))
            if(!small){
                QuickAction("Calendário",HomeAction.Calendar,onCalendar,Modifier.weight(1f))
                QuickAction("Limites",HomeAction.Limits,onAdjustLimits,Modifier.weight(1f))
                QuickAction("Fixos",HomeAction.Fixed,onFixedCenter,Modifier.weight(1f))
            }
        }
        if(small) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            QuickAction("Calendário",HomeAction.Calendar,onCalendar,Modifier.weight(1f))
            QuickAction("Limites",HomeAction.Limits,onAdjustLimits,Modifier.weight(1f))
            QuickAction("Fixos",HomeAction.Fixed,onFixedCenter,Modifier.weight(1f))
        }
        if (privateHome) {
            if (planningError != null) Text(planningError, color = MaterialTheme.colorScheme.error)
            return@FinanceScreen
        }
        if (!privateHome) {
            onPlanTool?.let { PlanNotice(status.planOverrunCents, it, compact = true) }
        }
        if (layout == HomeLayout.AGENDA && HomeModule.AGENDA in modules) {
            HomeAgenda(calendar, false, onCalendar, onCalendarDay, agendaList, onAgendaList)
        }
        var showForecastDetails by rememberSaveable { mutableStateOf(false) }
        SectionCard(Modifier.testTag("home-forecast")) {
            SectionHeading("O mês em uma conta", Icons.Default.List, "Análises", onViewOverview)
            when (layout) {
                HomeLayout.BENTO -> {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Saldo previsto", style = MaterialTheme.typography.labelMedium)
                            Text(formatMoney(projectedBalance), style = MaterialTheme.typography.titleLarge)
                            androidx.compose.material3.FilledTonalButton(onClick = { showSpending = true }) { Text("Quanto posso gastar?") }
                        }
                        Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.matchParentSize()) {
                                val line = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                                val inset = Offset(line.width / 2, line.width / 2)
                                val area = Size(size.width - line.width, size.height - line.width)
                                drawArc(colors.outlineVariant, -90f, 360f, false, inset, area, style = line)
                                drawArc(colors.primary, -90f, status.arc * 360f, false, inset, area, style = line)
                            }
                            Text("${kotlin.math.round(status.arc * 100).toInt()}%", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    OverviewLine("Saldo real", "", formatMoney(status.realBalanceCents))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BentoForecastValue("A receber", status.futureIncomeCents, Modifier.weight(1f))
                        BentoForecastValue("A pagar", -status.periodOpenObligationsCents, Modifier.weight(1f))
                    }
                }
                HomeLayout.AGENDA -> {
                    OverviewLine("Saldo real", "", formatMoney(status.realBalanceCents))
                    val dates = agendaPreviewEvents(calendar).groupBy { it.date }.keys.sorted()
                    if (dates.isNotEmpty()) {
                        Text("Datas com valores em aberto", style = MaterialTheme.typography.labelMedium)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            dates.forEach { day ->
                                Surface(onClick = { onCalendarDay(day) }, shape = RoundedCornerShape(10.dp),
                                    color = colors.surfaceContainerHigh) {
                                    Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.titleSmall)
                                        Text(day.format(java.time.format.DateTimeFormatter.ofPattern("MMM", brazil)),
                                            style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> HomeForecastChart(status, essential = layout == HomeLayout.ESSENTIAL)
            }
            if (layout == HomeLayout.AGENDA) {
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                    color = colors.primary, contentColor = colors.onPrimary) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Saldo previsto", style = MaterialTheme.typography.labelMedium)
                        Text(formatMoney(projectedBalance), style = AlfaTokens.ResultAmount.copy(fontSize = 24.sp, lineHeight = 28.sp))
                    }
                }
            } else if (layout != HomeLayout.BENTO) {
                if (status.committedCents > 0L) OverviewLine("Valor comprometido", "Obrigações em aberto",
                    formatMoney(status.committedCents))
                androidx.compose.material3.HorizontalDivider(color = colors.outlineVariant)
                OverviewLine("Saldo previsto", "Inclui entradas previstas e obrigações do mês", formatMoney(projectedBalance))
            }
            if (layout != HomeLayout.BENTO) HomeForecastAction("Quanto posso gastar?") { showSpending = true }
            HomeForecastAction(if (showForecastDetails) "Recolher previsão" else "Detalhar previsão",
                if (showForecastDetails) "⌃" else "⌄") { showForecastDetails = !showForecastDetails }
            if (obligations > 0) {
                Text("$paid de $obligations compromissos pagos", Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
            if (linha && supportingText.isNotEmpty()) {
                Text(if (supportingText.startsWith("de ")) "Receita $supportingText" else supportingText,
                    style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            if (showForecastDetails) {
                OverviewLine("Entradas recebidas", "", formatMoney(status.receivedIncomeCents))
                if (status.futureIncomeCents > 0) {
                    OverviewLine("Entradas previstas", "Ainda a receber", formatMoney(status.futureIncomeCents))
                }
                if (status.realizedFixedCents > 0) {
                    OverviewLine("Fixos pagos", "", formatMoney(status.realizedFixedCents))
                }
                if (status.realizedOtherObligationsCents > 0) {
                    OverviewLine("Parcelas e faturas pagas", "", formatMoney(status.realizedOtherObligationsCents))
                }
                if (status.overdueObligationsCents > 0) {
                    OverviewLine("Em atraso", "Incluído no valor comprometido", formatMoney(status.overdueObligationsCents))
                }
                if (obligations > 0) {
                    LinearProgressIndicator(
                        progress = { (paid.toFloat() / obligations).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(AlfaTokens.Pill),
                        color = if (paid == obligations) incomeAccent() else colors.primary,
                        trackColor = colors.surfaceContainer,
                    )
                }
                OverviewLine("Dia a dia", if (allowance != null) "Limite planejado de ${formatMoney(allowance)}" else "Gastos avulsos",
                    "−" + formatMoney(status.everydayCents))
                if (status.reservedCents > 0) OverviewLine("Guardado", "Separado neste mês", formatMoney(status.reservedCents))
            }
        }
        androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box {
                ContextAction(onClick = { layoutMenuOpen = true }) {
                    Icon(ArcanumLineIcons.Sliders, null, Modifier.size(18.dp))
                    Text("Layout: ${layout.label}", Modifier.padding(start = 8.dp))
                }
                DropdownMenu(expanded = layoutMenuOpen, onDismissRequest = { layoutMenuOpen = false }) {
                    DropdownMenuItem(text = { Text("Organizar componentes") }, leadingIcon = { Icon(ArcanumLineIcons.Sliders, null) }, onClick = {
                        layoutMenuOpen = false
                        organizing = true
                    })
                    androidx.compose.material3.HorizontalDivider()
                    HomeLayout.entries.forEach { option ->
                        val glyph = when (option) {
                            HomeLayout.ESSENTIAL -> ArcanumLineIcons.Home
                            HomeLayout.BENTO -> ArcanumLineIcons.Gauge
                            HomeLayout.AGENDA -> ArcanumLineIcons.Calendar
                            HomeLayout.ANALYTICAL -> ArcanumLineIcons.Chart
                        }
                        DropdownMenuItem(modifier = Modifier.semantics { selected = option == layout },
                            text = {
                                Column(Modifier.padding(vertical = 6.dp)) {
                                    Text(option.label, style = MaterialTheme.typography.titleSmall)
                                    Text(option.focusLabel(), style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant)
                                }
                            }, leadingIcon = { Icon(glyph, null) },
                            trailingIcon = { if (option == layout) Icon(ArcanumLineIcons.Check, "Layout atual") },
                            onClick = {
                            layoutMenuOpen = false
                            onLayoutChange(option)
                        })
                    }
                }
            }
            privacyAction()
        }
        val renderModule: @Composable (HomeModule) -> Unit = { module ->
            key(layout, module) {
                when (module) {
                    HomeModule.OVERVIEW -> EssentialOverview(summary, status, recent, onViewOverview)
                    HomeModule.INVOICE -> HomeInvoiceAndMetrics(status, displayedInvoiceTotal, displayedInvoiceOutstanding, creditExposure, onCards ?: onStatement,
                        if (layout == HomeLayout.ANALYTICAL) onBudget else onFixedCenter,
                        compact = layout == HomeLayout.ANALYTICAL) { showSpending = true }
                    HomeModule.LIMITS -> HomeCategoryLimits(limitUsage ?: limits.map { it to br.com.contasalfa.finance.categorySpending(recent, it.name).cents },
                        display.limits, onAdjustLimits)
                    HomeModule.DUE -> onDueTool?.let { UpcomingPaymentsCard(upcoming, today, it, onUpcomingDay, onViewOverview) }
                    HomeModule.AGENDA -> HomeAgenda(calendar, layout == HomeLayout.ANALYTICAL,
                        onCalendar, onCalendarDay, agendaList, onAgendaList)
                    HomeModule.METRICS -> HomeAgendaMetrics(status, displayedInvoiceTotal, onCards ?: onStatement, onAdjustLimits, onFixedCenter) {
                        showSpending = true
                    }
                    HomeModule.RECENT -> SectionCard {
                        SectionHeading("Recentes", Icons.Default.List, "Ver todos", onViewTransactions)
                        TransactionList(recent.take(4), onEditTransaction)
                    }
                }
            }
        }
        val spacing = when (display.density) {
            HomeDensity.COMPACT -> 8.dp
            HomeDensity.BALANCED -> 16.dp
            HomeDensity.SPACIOUS -> 24.dp
        }
        val visibleModules = modules.filter {
            (it != HomeModule.DUE || onDueTool != null) && (it != HomeModule.AGENDA || layout != HomeLayout.AGENDA)
        }
        HomeModuleGrid(visibleModules, display.halfWidth, spacing, renderModule)
        var showDetails by rememberSaveable { mutableStateOf(false) }
        androidx.compose.material3.FilledTonalButton(onClick = { showDetails = !showDetails }) {
            Text(if (showDetails) "Recolher contas e cartões" else "Detalhes de contas e cartões")
        }
        if (showDetails) {
            cardShortcut()
            FixedCard(fixed, false, onBudget, { creatingFixed = true }, onFixedPaid,
                statementCents = status.statementCents, statementPaid = summary.creditPaid, onStatementPaid = onCreditPaid,
                busy = planningBusy, onManageFixed = onManageFixed,
                onMarkFixed = onMarkFixed, onManageStatement = onManageStatement, competence = month)
            SectionCard {
                SectionHeading("Limites por mês", Icons.Default.DateRange, "Ajustar", onAdjustLimits)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    limits.forEach { limit ->
                        key(limit.name) {
                            val spending = categorySpending(recent, limit.name)
                            LimitRow(limit.name, spending.cents, limit.cents, spending.entries,
                                onEditTransaction, icon = limit.symbol)
                        }
                    }
                    limitTemplates.filter { template ->
                        template.icon in homeLimitIcons && limits.none { it.name.equals(template.name, ignoreCase = true) }
                    }.forEach { template ->
                        key(template.name) {
                            val spent = categorySpending(recent, template.name).cents
                            LimitRow(template.name, spent, null, icon = template.icon,
                                onConfigure = { configuringLimit = template.name })
                        }
                    }
                    val uncategorized = categorySpending(recent, "Sem categoria")
                    if (uncategorized.cents > 0) {
                        LimitRow("Sem categoria", uncategorized.cents, null, uncategorized.entries, onEditTransaction)
                    }
                }
                if (limits.isEmpty()) {
                    androidx.compose.material3.FilledTonalButton(onClick = { suggesting = true }) { Text("Sugerir categorias") }
                }
            }
            StatementCard(summary, status, statementDetails, onEditTransaction, onCreditPaid, onStatement, onManageStatement)
            SectionCard {
                SectionHeading("Recentes", Icons.Default.List, "Ver todos", onViewTransactions)
                TransactionList(recent.take(4), onEditTransaction)
            }
        }
        val target = summary.savingsTargetCents
        if (target != null || summary.savedCents > 0) SectionCard {
            SectionHeading("Dinheiro guardado", Icons.Default.List, "Ajustar", onBudget)
            if (target != null) LimitRow("Meta do mês", summary.savedCents, target, expandable = false)
            else OverviewLine("Guardado no mês", "", formatMoney(summary.savedCents))
        }
        if (planningError != null && !suggesting && configuringLimit == null) {
            Text(planningError, color = MaterialTheme.colorScheme.error)
        }
    }
    if (privateHome) return
    if (showSpending) SpendingAvailabilitySheet(status.availability) { showSpending = false }
    if (suggesting) LimitSuggestions(limits, planningBusy, planningError, { suggesting = false }, onSaveLimit, recent, scheduledLimits)
    limitTemplates.firstOrNull { it.name == configuringLimit }?.let { template ->
        LimitEditor(limits, planningBusy, planningError, { configuringLimit = null }, onSaveLimit,
            suggestedName = template.name, suggestedCents = template.cents, suggestedIcon = template.icon,
            transactions = recent, scheduledLimits = scheduledLimits, registration = limitRegistration)
    }
    if (creatingFixed) FixedRegistration(fixedRegistration, busy = planningBusy, error = planningError, close = { creatingFixed = false }) { draft ->
        creatingFixed = false
        onCreateFixed(draft)
    }
}

private val homeLimitIcons = setOf(LimitIcon.GROCERIES, LimitIcon.TRANSPORT, LimitIcon.LEISURE)

@Composable
private fun GojoBubble(message: String) {
    val colors = MaterialTheme.colorScheme
    var expanded by rememberSaveable { mutableStateOf(false) }
    Surface(
        onClick = { expanded = !expanded },
        modifier = Modifier.widthIn(max = 290.dp).fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = colors.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Text(message, Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            color = colors.onSurface, style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center, minLines = 1,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomeAmount(cents: Long, alert: Boolean) {
    val amount = formatMoney(cents)
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val size = minOf(32f, maxWidth.value / (amount.length * .62f))
        Text(amount,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight(610), letterSpacing = (-.045f * size).sp, fontSize = size.sp, lineHeight = (size * 1.14f).sp, fontFeatureSettings = "tnum",
            ),
            color = if (alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

private enum class HomeAction { Expense, Income, Calendar, Fixed, Limits }

@Composable
private fun QuickAction(label: String, action: HomeAction, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val tint = when (action) {
        HomeAction.Expense -> colors.error
        HomeAction.Income -> incomeAccent()
        HomeAction.Calendar, HomeAction.Fixed, HomeAction.Limits -> colors.onSurface
    }
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = label },
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val labelSize = if(maxWidth<70.dp)10.5.sp else 11.sp
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(34.dp).background(lerp(colors.surface, tint, .10f), RoundedCornerShape(12.dp)).padding(5.dp)) {
                    val unit = size.width / 24
                    val stroke = 1.8.dp.toPx()
                    fun line(fromX: Float, fromY: Float, toX: Float, toY: Float) {
                        drawLine(tint, Offset(fromX * unit, fromY * unit), Offset(toX * unit, toY * unit),
                            stroke, StrokeCap.Round)
                    }
                    when (action) {
                        HomeAction.Expense -> line(5f, 12f, 19f, 12f)
                        HomeAction.Income -> {
                            line(5f, 12f, 19f, 12f)
                            line(12f, 5f, 12f, 19f)
                        }
                        HomeAction.Calendar -> {
                            line(4f, 5f, 20f, 5f)
                            line(4f, 5f, 4f, 20f)
                            line(20f, 5f, 20f, 20f)
                            line(4f, 20f, 20f, 20f)
                            line(4f, 10f, 20f, 10f)
                            line(8f, 3f, 8f, 7f)
                            line(16f, 3f, 16f, 7f)
                        }
                        HomeAction.Fixed -> {
                            line(4f, 8f, 20f, 8f)
                            line(16f, 4f, 20f, 8f)
                            line(16f, 12f, 20f, 8f)
                            line(20f, 16f, 4f, 16f)
                            line(8f, 12f, 4f, 16f)
                            line(8f, 20f, 4f, 16f)
                        }
                        HomeAction.Limits -> {
                            drawArc(tint, 145f, 250f, false, Offset(3 * unit, 3 * unit),
                                Size(18 * unit, 18 * unit), style = Stroke(stroke, cap = StrokeCap.Round))
                            line(12f, 13f, 16f, 8f)
                        }
                    }
                }
                Text(label, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurface, textAlign = TextAlign.Center, letterSpacing = 0.sp, fontSize = labelSize,
                    maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun BudgetDial(status: MonthlyBudget, mascot: MascotPresentation?,
    avatar: br.com.contasalfa.mascot.AvatarStyle = br.com.contasalfa.mascot.AvatarStyle()) {
    val negative = status.realBalanceCents < 0L
    val progress = animateFloatAsState(status.arc, tween(380), label = "Disponível")
    val colors = MaterialTheme.colorScheme
    val accent = if (negative) roleColor(ColorRole.WARNING, colors.error) else roleColor(ColorRole.ARC, if (br.com.contasalfa.app.LocalLinha.current) colors.primary else incomeAccent())
    val track = lerp(colors.surface, accent, if (negative) .30f else .23f)
    BoxWithConstraints(
        Modifier.fillMaxWidth().semantics {
            stateDescription = when {
                negative -> "Arco em alerta, sem sobra disponível"
                status.neutral -> "Arco neutro"
                else -> "${kotlin.math.round(status.arc * 100).toInt()}% da sobra disponível"
            }
        },
        contentAlignment = Alignment.TopCenter,
    ) {
        val diameter = (maxWidth * .69f).coerceAtMost(232.dp)
        val avatarSize = diameter * .46f
        Box(Modifier.size(diameter, diameter * .875f), contentAlignment = Alignment.TopCenter) {
            Canvas(Modifier.matchParentSize()) {
                val unit = size.width / 232f
                val stroke = 12f * unit
                val start = 135f
                val sweep = 270f
                val origin = Offset(size.width / 2f, size.width / 2f)
                drawCircle(accent.copy(alpha = .12f), 60f * unit, origin)
                repeat(13) { index ->
                    val angle = Math.toRadians(135.0 + 22.5 * index)
                    val direction = Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
                    drawLine(accent.copy(alpha = .5f), origin + direction * (93f * unit),
                        origin + direction * (97f * unit), strokeWidth = unit, cap = StrokeCap.Round)
                }
                val inset = stroke / 2
                val area = Size(size.width - stroke, size.width - stroke)
                val style = if (negative) Stroke(width = stroke, cap = StrokeCap.Butt,
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2f * unit, 2f * unit)))
                    else Stroke(width = stroke, cap = StrokeCap.Round)
                drawArc(if (negative) accent.copy(alpha = .66f) else track, start, sweep, false, Offset(inset, inset), area, style = style)
                if (!negative && progress.value > 0f) {
                    drawArc(accent, start, sweep * progress.value, false,
                        Offset(inset, inset), area, style = style)
                }
            }
            Box(
                Modifier.offset(y = (diameter - avatarSize) / 2).size(avatarSize),
                contentAlignment = Alignment.Center,
            ) {
                if (mascot != null) MascotAvatar(mascot, Modifier.matchParentSize(), framed = false, style = avatar)
                else if (!negative && !status.neutral) {
                    Text("${kotlin.math.round(status.arc * 100).toInt()}%", style = MaterialTheme.typography.titleLarge, color = accent)
                } else if (negative) {
                    Text("!", style = MaterialTheme.typography.titleLarge, color = accent)
                }
            }
        }
    }
}

@Composable
internal fun HomeModuleGrid(
    modules: List<HomeModule>,
    halfWidth: Set<HomeModule>,
    spacing: Dp,
    renderModule: @Composable (HomeModule) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val canSplit = maxWidth >= 340.dp && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.2f
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            val rows = buildList {
                var index = 0
                while (index < modules.size) {
                    val module = modules[index++]
                    val next = modules.getOrNull(index)
                    if (canSplit && module in halfWidth && next != null && next in halfWidth) {
                        add(listOf(module, next))
                        index++
                    } else add(listOf(module))
                }
            }
            rows.forEach { row ->
                key(row.first()) {
                    if (canSplit && row.first() in halfWidth) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                            row.forEach { module -> Box(Modifier.weight(1f)) { renderModule(module) } }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    } else renderModule(row.first())
                }
            }
        }
    }
}


@Composable
private fun BentoForecastValue(label: String, cents: Long, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatMoney(cents), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun HomeForecastAction(label: String, indicator: String = "›", onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp), color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(indicator, color = colors.onSurfaceVariant)
        }
    }
}

internal fun homePresentation(
    summary: MonthlySummary, status: MonthlyBudget, limitUsage: List<Pair<CategoryLimit, Long>>?,
): MascotPresentation {
    val exceeded = limitUsage?.firstOrNull { (limit, used) -> used > limit.cents }
    // The avatar reflects the reference thresholds. Budget alerts and real balances are independent.
    val mood = when {
        status.realBalanceCents < 0 -> MascotExpression.DISAPPOINTED
        exceeded != null || summary.overdrawnCategoryCount > 0 -> MascotExpression.HURT
        status.receivedIncomeCents > 0 && status.arc >= .55f -> MascotExpression.SIX_EYES
        status.receivedIncomeCents > 0 && status.arc < .25f -> MascotExpression.SERIOUS
        else -> MascotExpression.CONFIDENT
    }
    val message = if (mood == MascotExpression.HURT && exceeded != null)
        "Uma categoria pediu pausa. Veja quais lançamentos puxaram a categoria para cima." else status.mascot.message
    return MascotPresentation(mood, message)
}
