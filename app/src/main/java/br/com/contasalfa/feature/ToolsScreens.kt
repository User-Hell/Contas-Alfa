package br.com.contasalfa.feature

import androidx.compose.foundation.selection.toggleable

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.outlined.Settings
import br.com.contasalfa.app.AppTab
import br.com.contasalfa.app.ArcanumLineIcons
import br.com.contasalfa.app.incomeAccent
import androidx.compose.ui.graphics.Color
import br.com.contasalfa.R
import br.com.contasalfa.app.CARDS_ROUTE
import br.com.contasalfa.app.ColorRole
import br.com.contasalfa.app.roleColor
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.finance.*
import br.com.contasalfa.mascot.MascotAvatar
import br.com.contasalfa.mascot.MascotPresentation
import br.com.contasalfa.tools.ToolSetting
import br.com.contasalfa.tools.ToolSettings

internal enum class ToolPage(val route: String, val title: String, val subtitle: String, val icon: ImageVector) {
    CARDS(CARDS_ROUTE, "Cartões e parcelas", "Faturas e compras no crédito", Icons.Outlined.List),
    DUE("tool-due", "Vencimentos e lembretes", "Contas e faturas a pagar", Icons.Outlined.DateRange),
    PLAN("tool-plan", "Alertas do plano", "Limites, compromissos e renda", Icons.Outlined.Info),
    PROJECTION("tool-projection", "Projeção de compras", "Quando seu orçamento comporta a compra", Icons.Outlined.ShoppingCart),
    FREQUENT("tool-frequent", "Frequentes e sugestões", "Atalhos com base no seu histórico", Icons.Outlined.Star),
}

@Composable
internal fun ToolsButton(open: () -> Unit) {
    Surface(onClick = open, modifier = Modifier.size(46.dp),
        shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(ArcanumLineIcons.Menu, contentDescription = "Abrir menu Ferramentas", modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
internal fun ToolsDrawer(
    count: Int, cardCount: Int, budget: MonthlyBudget?, activeTab: AppTab, exposed: Boolean,
    fixedSummary: String?, goalSummary: String?, reserveSummary: String?,
    onPrimary: (AppTab) -> Unit, activeRoute: String?, groupStates: Pair<Boolean, Boolean>,
    setGroup: (Boolean, Boolean) -> Unit, onSettings: () -> Unit, available: Long?,
    openDestination: (String) -> Unit, close: () -> Unit, select: (ToolPage) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val surface = colors.surfaceContainer
    val field = colors.surfaceContainerHigh
    val muted = colors.onSurfaceVariant
    val icons = ArcanumLineIcons
    val green = incomeAccent()
    val warning = roleColor(ColorRole.WARNING, colors.tertiary)
    ModalDrawerSheet(
        modifier = Modifier.widthIn(max = 318.dp).fillMaxWidth(.84f),
        drawerShape = RoundedCornerShape(0.dp),
        drawerContainerColor = colors.background,
        drawerContentColor = colors.onSurface,
    ) {
        var query by remember(exposed) { mutableStateOf("") }
        val focus = androidx.compose.ui.platform.LocalFocusManager.current
        fun normalized(value: String) = java.text.Normalizer.normalize(value.lowercase(), java.text.Normalizer.Form.NFD)
            .filterNot { it.category == CharCategory.NON_SPACING_MARK }
        val term = normalized(query.trim())
        val drawerSemantics = if (exposed) Modifier else Modifier.clearAndSetSemantics {}
        Column(drawerSemantics.imePadding().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icons.Shield, null, Modifier.size(22.dp), tint = colors.primary)
                Text(stringResource(R.string.app_name), Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = close) { Icon(icons.Close, "Fechar menu Ferramentas") }
            }
            OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                shape = RoundedCornerShape(16.dp), label = { Text("Buscar ferramenta") },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { focus.clearFocus(); query = "" }) {
                        Icon(icons.Close, "Limpar busca de ferramentas")
                    }
                })
            if (term.isEmpty()) {
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = surface) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Disponível real", style = MaterialTheme.typography.labelMedium, color = muted)
                        Text(available?.let(::formatMoney) ?: "—", style = MaterialTheme.typography.titleLarge)
                        if (budget != null && !budget.neutral && budget.realBalanceCents >= 0L) {
                            val ratio = budget.arc.toFloat().coerceIn(0f, 1f)
                            LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth().height(5.dp),
                                color = green, trackColor = field)
                            Text("${kotlin.math.round(budget.arc * 100).toInt()}% livre",
                                style = MaterialTheme.typography.labelMedium, color = br.com.contasalfa.app.readableRoleColor(green, surface))
                        }
                    }
                }
                listOf(AppTab.HOME to "Home", AppTab.EXTRACT to "Extrato", AppTab.PLANNING to "Planejar", AppTab.SHOPPING to "Compras")
                    .chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (tab, label) ->
                                val active = activeTab == tab && activeRoute == tab.route
                                Surface(onClick = { onPrimary(tab) }, modifier = Modifier.weight(1f).semantics { selected = active },
                                    shape = RoundedCornerShape(16.dp), color = if (active) field else surface,
                                    contentColor = if (active) colors.primary else colors.onSurface) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(tab.icon, null, Modifier.size(20.dp), tint = if (active) colors.primary else muted)
                                        Text(label, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
            }
            val organization = listOf(
                DrawerEntry("Cartões", CARDS_ROUTE, icons.Card, colors.tertiary, "$cardCount cartões"),
                DrawerEntry("Histórico de aquisições", "acquisition-history", icons.List, colors.tertiary),
                DrawerEntry("Fixos e recorrências", FIXED_CENTER_ROUTE, icons.Repeat, warning,
                    fixedSummary),
                DrawerEntry("Assinaturas", SUBSCRIPTIONS_ROUTE, icons.Repeat, warning),
                DrawerEntry("Histórico de recorrências", FIXED_HISTORY_ROUTE, icons.List, muted),
                DrawerEntry("Limites", "drawer-limits", icons.Gauge, colors.primary,
                    budget?.let { summary ->
                        val limit = summary.plannedEverydayLimitCents?.takeIf { it > 0 } ?: return@let null
                        val remaining = summary.limitRemainingCents ?: return@let null
                        "${(limitUsageRatio(limit - remaining, limit) * 100).toInt()}% usado"
                    }),
                DrawerEntry("Metas", "financial-goals", icons.Target, colors.error, goalSummary),
                DrawerEntry("Reserva", "emergency-reserve", icons.Shield, green, reserveSummary),
            )
            val insights = listOf(
                DrawerEntry("Análises", br.com.contasalfa.app.OVERVIEW_ROUTE, icons.Chart, colors.primary),
                DrawerEntry("Análise de gastos", br.com.contasalfa.app.SPENDING_ANALYSIS_ROUTE, icons.Chart, colors.primary),
                DrawerEntry("Calendário", br.com.contasalfa.app.CALENDAR_ROUTE, icons.Calendar, green),
                DrawerEntry("Histórico e fatura", br.com.contasalfa.app.HISTORY_ROUTE, icons.Card, colors.tertiary),
                DrawerEntry("Projeções", ToolPage.PROJECTION.route, icons.Trend, colors.tertiary),
                DrawerEntry("Simulador", br.com.contasalfa.app.GENERAL_SIMULATOR_ROUTE, icons.Sliders, warning),
                DrawerEntry("Diagnóstico", br.com.contasalfa.app.DIAGNOSTICS_ROUTE, icons.Diagnostic, colors.error),
            )
            val otherTools = ToolPage.entries.filterNot { it == ToolPage.CARDS || it == ToolPage.PROJECTION }
            val matching = (organization + insights).filter { normalized(it.title).contains(term) }
            val pages = otherTools.filter { normalized(it.title).contains(term) }
            val settingsMatch = "ajustes".contains(term)
            if (term.isEmpty()) {
                DrawerSection("Organização financeira", groupStates.first, { setGroup(true, !groupStates.first) }) {
                    organization.forEach { entry -> DrawerDestination(entry, entry.route == activeRoute, surface, muted) { openDestination(entry.route) } }
                }
                DrawerSection("Inteligência financeira", groupStates.second, { setGroup(false, !groupStates.second) }) {
                    insights.forEach { entry -> DrawerDestination(entry, entry.route == activeRoute, surface, muted) { openDestination(entry.route) } }
                }
            } else {
                val results = matching.size + pages.size + if (settingsMatch) 1 else 0
                if (results == 0) {
                    ReadingNote("Nenhuma ferramenta encontrada.")
                    ContextAction(modifier = Modifier.fillMaxWidth(), onClick = { focus.clearFocus(); query = "" }) {
                        Text("Ver todas as ferramentas")
                    }
                }
                matching.forEach { entry ->
                    DrawerDestination(entry, entry.route == activeRoute, surface, muted) {
                        focus.clearFocus()
                        openDestination(entry.route)
                    }
                }
            }
            if (term.isEmpty()) Text("FERRAMENTAS", Modifier.padding(start = 6.dp, top = 10.dp), color = muted, style = MaterialTheme.typography.labelMedium)
            pages.forEach { page ->
                val icon = when (page) {
                    ToolPage.DUE -> icons.Calendar
                    ToolPage.PLAN -> icons.Diagnostic
                    else -> icons.Chart
                }
                val summary = count.takeIf { page == ToolPage.DUE && it > 0 }?.toString()
                DrawerDestination(DrawerEntry(page.title, page.route, icon, colors.primary, summary),
                    activeRoute == page.route, surface, muted) { focus.clearFocus(); select(page) }
            }
            if (settingsMatch) DrawerDestination(DrawerEntry("Ajustes", "settings", icons.Settings, colors.primary),
                activeRoute == "settings", surface, muted) { focus.clearFocus(); onSettings() }
        }
    }
}

private data class DrawerEntry(val title: String, val route: String, val icon: ImageVector, val tint: Color, val summary: String? = null)

@Composable
private fun DrawerSection(title: String, expanded: Boolean, toggle: () -> Unit, content: @Composable () -> Unit) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    ContextAction(onClick = toggle, modifier = Modifier.fillMaxWidth().semantics {
        stateDescription = if (expanded) "Expandido" else "Recolhido"
    }, contentPadding = PaddingValues(horizontal = 6.dp)) {
        Text(title.uppercase(), Modifier.weight(1f), color = tint, style = MaterialTheme.typography.labelMedium)
        Icon(if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown, null, tint = tint)
    }
    if (expanded) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
}

@Composable
private fun DrawerDestination(entry: DrawerEntry, active: Boolean, surface: Color, muted: Color, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth().semantics { selected = active },
        shape = RoundedCornerShape(16.dp), color = if (active) MaterialTheme.colorScheme.surfaceVariant else surface,
        contentColor = MaterialTheme.colorScheme.onSurface) {
        Row(Modifier.heightIn(min = 54.dp).padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            val tone = if(active) MaterialTheme.colorScheme.primary else entry.tint
            Box(Modifier.size(34.dp).background(tone.copy(alpha=.10f),RoundedCornerShape(11.dp)),contentAlignment=Alignment.Center) {
                Icon(entry.icon,null,Modifier.size(19.dp),tint=if(active)tone else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                Text(entry.title,style=MaterialTheme.typography.titleSmall)
                entry.summary?.let { Text(it,style=MaterialTheme.typography.bodySmall,color=muted) }
            }
            Icon(br.com.contasalfa.app.ArcanumLineIcons.ChevronRight,null,Modifier.size(16.dp),tint=muted)
        }
    }
}

@Composable
internal fun PlanNotice(
    overrun: Long,
    onClick: (() -> Unit)? = null,
    compact: Boolean = false,
    distribution: MonthlyBudget? = null,
) {
    if (overrun <= 0 && compact) return
    SectionCard {
        if (!compact) SectionHeading("Plano do mês", Icons.Outlined.Info)
        if (distribution != null) PlanDistribution(distribution)
        if (overrun > 0) {
            Text(planWarning(overrun), color = roleColor(ColorRole.WARNING, MaterialTheme.colorScheme.error),
                style = MaterialTheme.typography.titleSmall)
            Text("Gojo · $PLAN_MASCOT", style = MaterialTheme.typography.bodySmall)
            if (onClick != null) ArcanumActionRow("Alertas do plano", onClick)
        } else Text("O plano cabe na renda prevista.")
    }
}

@Composable
internal fun UpcomingPaymentsCard(
    payments: List<UpcomingPayment>,
    today: java.time.LocalDate,
    open: () -> Unit,
    openDay: (java.time.LocalDate) -> Unit,
    openMonth: () -> Unit,
) = ReferenceTheme(ReferencePalette.SWISS) {
    val upcoming = payments.sortedBy { it.due }.take(3)
    val colors = MaterialTheme.colorScheme
    SectionCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.DateRange, null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
                    Text("Próximos vencimentos", style = MaterialTheme.typography.labelLarge)
                }
                if (upcoming.isNotEmpty()) {
                    Text(formatMoney(upcoming.sumOf { it.cents }), style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"))
                    Text(if (payments.size > upcoming.size) "Primeiros ${upcoming.size} de ${payments.size} vencimentos"
                        else if (upcoming.size == 1) "1 vencimento" else "${upcoming.size} vencimentos",
                        style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant,
                        modifier = Modifier.testTag("due-subtotal"))
                }
            }
            if (!compactTextSpace()) androidx.compose.material3.OutlinedButton(onClick = open) { Text("Ver todos ›") }
        }
        if (upcoming.isEmpty()) ArcanumEmptyMessage("Nenhum vencimento próximo.")
        upcoming.forEachIndexed { index, payment ->
            val days = java.time.temporal.ChronoUnit.DAYS.between(today, payment.due)
            val relative = when (days) {
                0L -> "Hoje"
                1L -> "Amanhã"
                -1L -> "Ontem"
                else -> if (days < 0) "Há ${-days} dias" else "Em $days dias"
            }
            val emphasis = when {
                days < 0L -> colors.error
                days <= 2L -> colors.primary
                else -> colors.onSurfaceVariant
            }
            if (index == 0) androidx.compose.material3.HorizontalDivider()
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("due-item-$index")
                .clickable(onClickLabel = "Abrir dia do vencimento") { openDay(payment.due) }
                .drawBehind {
                    val x = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Ltr) 4.5.dp.toPx()
                        else size.width - 4.5.dp.toPx()
                    drawLine(colors.outlineVariant, Offset(x, if (index == 0) center.y else 0f),
                        Offset(x, if (index == upcoming.lastIndex) center.y else size.height))
                }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(9.dp).background(emphasis, androidx.compose.foundation.shape.CircleShape))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(payment.title, style = MaterialTheme.typography.titleSmall)
                    Text(payment.due.format(toolDateFormat), style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant)
                    if (compactTextSpace()) {
                        Text(formatMoney(payment.cents), style = MaterialTheme.typography.titleSmall)
                        Text(if (days < 0L) "Em atraso · $relative" else relative,
                            style = MaterialTheme.typography.labelMedium, color = emphasis)
                    }
                }
                if (!compactTextSpace()) Column(horizontalAlignment = Alignment.End) {
                    Text(formatMoney(payment.cents), style = MaterialTheme.typography.titleSmall)
                    Text(relative, style = MaterialTheme.typography.bodySmall, color = emphasis)
                }
            }
        }
        androidx.compose.material3.HorizontalDivider()
        if (compactTextSpace()) ArcanumActionRow("Ver todos ›", open)
        ArcanumActionRow("Detalhes do mês", openMonth)
    }
}

@Composable
private fun PaymentLine(payment: UpcomingPayment) {
    val colors = MaterialTheme.colorScheme
    val today = br.com.contasalfa.DemoEnvironment.today()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Surface(color = if (payment.due < today) colors.errorContainer else colors.primaryContainer,
            shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.padding(9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(payment.due.dayOfMonth.toString(), style = MaterialTheme.typography.titleSmall)
                Text(monthLabel(java.time.YearMonth.from(payment.due)).take(3), style = MaterialTheme.typography.labelSmall)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(payment.title, style = MaterialTheme.typography.titleSmall)
            Text(formatMoney(payment.cents), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            if (payment.due <= today) Text(if (payment.due == today) "Vence hoje" else "Em atraso",
                color = colors.error, style = MaterialTheme.typography.labelMedium)
            if (payment.due.year != today.year) Text(payment.due.format(toolDateFormat), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ToolSwitch(label: String, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
        .toggleable(enabled, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = change)
        .semantics { contentDescription = label }.padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface)
        Switch(checked = enabled, onCheckedChange = null)
    }
}

@Composable
internal fun ToolDetail(
    page: ToolPage, config: ToolSettings, budget: MonthlyBudget?, due: List<UpcomingPayment>,
    projection: ShoppingProjection?, frequent: List<TransactionEntity>,
    back: () -> Unit, toggle: (ToolSetting, Boolean) -> Unit, setLead: (String?, Int?) -> Unit, simulate: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    FinanceScreen(null, referencePalette = if (page == ToolPage.PROJECTION) ReferencePalette.SWISS else null) {
        ArcanumInternalHeader(if (page == ToolPage.PROJECTION) "Horizonte financeiro" else page.title, back)
        val setting = when (page) {
            ToolPage.DUE -> ToolSetting.DUE
            ToolPage.PLAN -> ToolSetting.PLAN
            ToolPage.PROJECTION -> ToolSetting.PROJECTION
            ToolPage.FREQUENT -> ToolSetting.FREQUENT
            ToolPage.CARDS -> return@FinanceScreen
        }
        if (page == ToolPage.PROJECTION) {
            budget?.let { ForecastRail(it, simulate) }
            projection?.let { FinancialProjectionCard(it, horizonPage = true) } ?: ArcanumEmptyMessage("Sem projeção disponível.")
        }
        SectionCard {
            ToolSwitch(setting.title, setting in config.enabled) { toggle(setting, it) }
            if (page == ToolPage.DUE) ArcanumActionRow("Antecedência padrão · ${config.leadDays} dias") { editing = "" }
        }
        when (page) {
            ToolPage.DUE -> SectionCard {
                if (due.isEmpty()) ArcanumEmptyMessage("Nenhum vencimento próximo.")
                due.forEachIndexed { position, payment ->
                    if (position > 0) HorizontalDivider()
                    PaymentLine(payment)
                    val lead = config.lead(payment.preferenceKey)
                    ArcanumActionRow(if (lead < 0) "Mais detalhes · sem lembrete" else "Mais detalhes · lembrar $lead dias antes") {
                        editing = payment.preferenceKey
                    }
                }
            }
            ToolPage.PLAN -> {
                if (budget != null) PlanNotice(budget.planOverrunCents)
                ReadingNote("Quando o plano passa da renda prevista, o app avisa no máximo uma vez por dia.")
            }
            ToolPage.PROJECTION -> Unit
            ToolPage.FREQUENT -> SectionCard {
                if (frequent.isEmpty()) {
                    ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Repeat, "Nenhum atalho ainda",
                        "Repita a descrição, o valor e a categoria de um lançamento para criar uma sugestão.")
                } else {
                    PanelTitle("Atalhos no novo lançamento", br.com.contasalfa.app.ArcanumLineIcons.Repeat)
                }
                frequent.forEachIndexed { index, entry ->
                    if (index > 0) HorizontalDivider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(ArcanumLineIcons.Repeat, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(entry.description, style = MaterialTheme.typography.titleSmall)
                            if (entry.category.isNotBlank()) Text(entry.category, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatMoney(entry.amountCents), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            ToolPage.CARDS -> Unit
        }
    }
    editing?.let { key ->
        val payment = due.firstOrNull { it.preferenceKey == key }
        LeadDaysSheet(payment?.title ?: "Antecedência padrão", config.overrides[key] ?: config.leadDays,
            allowDefault = key.isNotEmpty(), due = payment?.due, defaultLead = config.leadDays, close = { editing = null }) { days ->
            setLead(key.ifEmpty { null }, days)
            editing = null
        }
    }
}

@Composable
private fun LeadDaysSheet(
    title: String, initial: Int, allowDefault: Boolean, close: () -> Unit,
    due: java.time.LocalDate? = null, defaultLead: Int = initial, save: (Int?) -> Unit,
) {
    var value by rememberSaveable(title, initial) { mutableStateOf(initial.takeIf { it >= 0 }?.toString().orEmpty()) }
    val days = value.toIntOrNull()?.takeIf { it in 0..30 }
    ArcanumSheet(onDismissRequest = close, title = { Text(title) }, text = {
        FormLabel(if (allowDefault) "Apenas este compromisso" else "Para compromissos sem ajuste próprio", ArcanumLineIcons.Calendar)
        if (due != null) OverviewLine("Vencimento", "", due.format(toolDateFormat))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0, 1, 3, 7).forEach { preset ->
                val active = days == preset
                Surface(onClick = { value = preset.toString() },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { selected = active },
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(if (preset == 0) "No dia" else "${preset}d", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        LeadDaysField(value, { value = it }, "Dias de antecedência")
        if (days == null) ReadingNote("Informe de 0 a 30 dias.", warning = true)
        else if (due != null) ReadingNote("Início da janela de aviso · ${due.minusDays(days.toLong()).format(toolDateFormat)}")
        else ReadingNote(if (days == 0) "Avisar no vencimento." else "A janela de aviso começa ${if (days == 1) "um dia" else "$days dias"} antes do vencimento.")
        if (allowDefault) ArcanumActionRow("Usar antecedência padrão · $defaultLead dias") { save(null) }
    }, confirmButton = {
        SheetButton(enabled = days != null, onClick = { days?.let(save) }) { Text("Salvar lembrete") }
    }, dismissButton = { ContextAction(onClick = close) { Text("Cancelar") } })
}

@Composable
internal fun LeadDaysField(value: String, change: (String) -> Unit, label: String) {
    AlfaField(value, { change(it.filter(Char::isDigit).take(2)) }, label = { Text(label) },
        modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}

@Composable
internal fun NotificationPreferences(
    config: ToolSettings,
    toggle: (ToolSetting, Boolean) -> Unit,
    setLead: (Int) -> Unit,
    onReminderTime: (Int) -> Unit,
    back: () -> Unit,
    tools: (() -> Unit)?,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(onBack = back)
    FinanceScreen(title = null) {
        ReferenceHeader(back, tools) { Text("Notificações", style = MaterialTheme.typography.titleMedium) }
        FinanceCard {
            FormLabel("Notificações locais", ArcanumLineIcons.Calendar)
            Text("Agendamento offline no dispositivo", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            val context = androidx.compose.ui.platform.LocalContext.current
            val minute = config.reminderMinute ?: br.com.contasalfa.tools.DEFAULT_REMINDER_MINUTE
            var picking by rememberSaveable { mutableStateOf(false) }
            if (picking) androidx.compose.runtime.DisposableEffect(context) {
                val picker = android.app.TimePickerDialog(context, { _, h, m ->
                    onReminderTime(h * 60 + m)
                    picking = false
                }, minute / 60, minute % 60, true)
                picker.setOnDismissListener { picking = false }
                picker.setTitle("Horário dos lembretes")
                picker.show()
                picker.getButton(android.content.DialogInterface.BUTTON_POSITIVE)?.text = "Salvar horário"
                picker.getButton(android.content.DialogInterface.BUTTON_NEGATIVE)?.text = "Cancelar"
                onDispose { picker.setOnDismissListener(null); picker.dismiss() }
            }
            Surface(onClick = { picking = true }, modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Horário padrão", style = MaterialTheme.typography.labelMedium)
                        Text(if (config.reminderMinute == null) "Definir horário"
                            else "%02d:%02d".format(java.util.Locale.ROOT, minute / 60, minute % 60),
                            style = MaterialTheme.typography.titleLarge)
                        Text(if (config.reminderMinute == null) "Horário automático anterior" else "Hora local do dispositivo",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Icon(ArcanumLineIcons.Edit, null, Modifier.size(20.dp))
                }
            }
            HorizontalDivider()
            listOf(ToolSetting.DUE, ToolSetting.PLAN).forEach { setting ->
                ToolSwitch(setting.title, setting in config.enabled) { toggle(setting, it) }
            }
            ArcanumActionRow("Antecedência padrão · ${config.leadDays} dias") { editing = true }
        }
    }
    if (editing) LeadDaysSheet("Antecedência padrão", config.leadDays, false, { editing = false }) { days ->
        days?.let(setLead)
        editing = false
    }
}
