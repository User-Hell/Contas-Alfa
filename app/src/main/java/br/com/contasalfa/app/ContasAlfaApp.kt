package br.com.contasalfa.app

import br.com.contasalfa.data.HomeModule
import android.Manifest
import android.animation.ValueAnimator
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.ui.platform.LocalContext
import br.com.contasalfa.feature.ToolDetail
import br.com.contasalfa.feature.ToolPage
import br.com.contasalfa.feature.ToolsDrawer
import br.com.contasalfa.tools.ToolSetting
import br.com.contasalfa.tools.canNotify
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import br.com.contasalfa.data.CategoryLimit
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.MonthlyLedger
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.feature.HistoryScreen
import br.com.contasalfa.feature.CalendarScreen
import br.com.contasalfa.feature.HomeScreen
import br.com.contasalfa.feature.ReserveLedgerPanel
import br.com.contasalfa.feature.FinanceScreen
import br.com.contasalfa.feature.FixedCenter
import br.com.contasalfa.feature.FIXED_CENTER_ROUTE
import br.com.contasalfa.feature.SUBSCRIPTIONS_ROUTE
import br.com.contasalfa.feature.SubscriptionsScreen
import br.com.contasalfa.feature.PLAN_EDITOR_ROUTE
import br.com.contasalfa.feature.PLAN_LIMITS_ROUTE
import br.com.contasalfa.feature.PLAN_RECORDS_ROUTE
import br.com.contasalfa.feature.PlanEditor
import br.com.contasalfa.feature.FIXED_HISTORY_ROUTE
import br.com.contasalfa.feature.FixedRealizationHistory
import br.com.contasalfa.feature.ObligationPaymentSheet
import br.com.contasalfa.feature.CardsScreen
import br.com.contasalfa.feature.CardHomeTile
import br.com.contasalfa.data.CardSnapshot
import br.com.contasalfa.feature.InsightsScreen
import br.com.contasalfa.feature.PlanningScreen
import br.com.contasalfa.feature.SettingsScreen
import br.com.contasalfa.feature.DataSettings
import java.util.concurrent.TimeUnit
import br.com.contasalfa.feature.ShoppingScreen
import br.com.contasalfa.feature.ArcanumSheet
import br.com.contasalfa.feature.TransactionEditorScreen
import br.com.contasalfa.feature.TransactionsScreen
import br.com.contasalfa.finance.CalendarEventSource
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.limitedCreditExposure
import java.time.YearMonth
import java.time.LocalDate
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContasAlfaApp(
    model: FinanceViewModel = viewModel(),
    onStartDemo: () -> Unit = {},
    onExitDemo: () -> Unit = {},
    nav: androidx.navigation.NavHostController = rememberNavController(),
) {
    val navigation by model.navigation.collectAsStateWithLifecycle()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val hiddenTabs = remember { androidx.compose.runtime.mutableStateListOf<Any>() }
    val cards by model.cards.state.collectAsStateWithLifecycle(initialValue = CardSnapshot())
    val currentMonth by model.currentMonth.collectAsStateWithLifecycle()
    var selectedMonth by rememberSaveable { mutableStateOf<String?>(null) }
    val overviewMonth = selectedMonth?.let(YearMonth::parse) ?: currentMonth
    val changeMonth: (YearMonth) -> Unit = { selectedMonth = it.toString() }

    var checkoutVisible by remember { mutableStateOf(false) }
    var shoppingDetailId by rememberSaveable { mutableStateOf<Long?>(null) }
    val showTabs = route in setOf(AppTab.HOME.route, AppTab.EXTRACT.route, EXTRACT_DETAIL_ROUTE,
        AppTab.SHOPPING.route, AppTab.PLANNING.route, OVERVIEW_ROUTE, CARDS_ROUTE, CALENDAR_ROUTE, FIXED_CENTER_ROUTE) &&
        hiddenTabs.isEmpty() && !(route == AppTab.SHOPPING.route && (checkoutVisible || shoppingDetailId != null))
    var extractMonth by rememberSaveable { mutableStateOf<String?>(null) }
    var categoryFocus by rememberSaveable { mutableStateOf<String?>(null) }
    var calendarDateFocus by rememberSaveable { mutableStateOf<String?>(null) }
    var dateFocus by rememberSaveable { mutableStateOf<String?>(null) }
    var expensesOnly by rememberSaveable { mutableStateOf(false) }
    var filterRequest by rememberSaveable { mutableStateOf(0) }
    var reportMonth by rememberSaveable { mutableStateOf<String?>(null) }
    var calendarStartsInHabits by rememberSaveable { mutableStateOf(false) }
    var calendarCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var calendarCardMonth by rememberSaveable { mutableStateOf<String?>(null) }
    var editorId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editorCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var editorType by rememberSaveable { mutableStateOf(TransactionType.EXPENSE) }

    var selectedFixed by remember { mutableStateOf<FixedCommitment?>(null) }
    var fixedAppearance by remember { mutableStateOf<FixedCommitment?>(null) }
    var selectedStatement by rememberSaveable { mutableStateOf<String?>(null) }
    val manageFixed: (FixedCommitment) -> Unit = { item ->
        model.clearPaymentError()
        selectedFixed = item
    }
    val markFixed: (FixedCommitment, Boolean) -> Unit = { item, paid ->
        if (paid && item.variableAmount) manageFixed(item)
        else model.setCommitmentPaid(item.competence, item.id, paid)
    }
    val manageStatement: (YearMonth) -> Unit = { month ->
        model.clearPaymentError()
        selectedStatement = month.toString()
    }

    fun closeTabDetails() {
        val tabRoutes = AppTab.entries.filterNot { it == AppTab.ANALYSIS }.mapTo(mutableSetOf()) { it.route }
        while (nav.currentDestination?.route !in tabRoutes) {
            // Detail destinations belong to the current visit, never to a saved tab.
            if (!nav.popBackStack()) break
        }
    }

    fun openTab(tab: AppTab) {
        closeTabDetails()
        if (nav.currentDestination?.route == tab.route) return
        nav.navigate(tab.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openDetail(destination: String) {
        nav.navigate(destination) { launchSingleTop = true }
    }

    fun openExtract(month: YearMonth, category: String? = null, fromReport: Boolean = false, day: LocalDate? = null) {
        extractMonth = month.toString()
        categoryFocus = category
        dateFocus = day?.toString()
        expensesOnly = category != null
        filterRequest++
        if (fromReport) openDetail(EXTRACT_DETAIL_ROUTE) else openTab(AppTab.EXTRACT)
    }

    fun openPlanning(limits: Boolean) {
        if (limits) openDetail("planning-limits/$overviewMonth") else openTab(AppTab.PLANNING)
    }

    fun openReport(month: YearMonth, destination: String, calendarHabits: Boolean = false, calendarDay: LocalDate? = null) {
        reportMonth = month.toString()
        if (destination == CALENDAR_ROUTE) {
            calendarStartsInHabits = calendarHabits
            calendarDateFocus = calendarDay?.toString()
        }
        openDetail(destination)
    }

    fun fixedRegistration(month: YearMonth) = br.com.contasalfa.feature.FixedRegistrationAccess(
        month, { draft, suppressReminder, done -> model.registerFixed(month, draft, suppressReminder, done) }, model::undoFixedRegistration,
    )

    fun limitRegistration(month: YearMonth) = br.com.contasalfa.feature.LimitRegistrationAccess(
        { change, done -> model.registerLimit(month, change, done) },
        { change, done -> model.undoLimitRegistration(month, change, done) },
        model.registrationRules,
        model.registrationWeek(br.com.contasalfa.DemoEnvironment.today()),
        model::changeWeeklyLimit,
    )

    fun openEditor(id: Long = 0L, type: TransactionType = TransactionType.EXPENSE, cardId: String? = null) {
        model.clearEditorError()
        editorType = type
        editorCardId = cardId
        editorId = id
    }

    val coroutineScope = rememberCoroutineScope()
    val feedback = remember { SnackbarHostState() }
    val editorFeedback by model.editorState.collectAsStateWithLifecycle()
    LaunchedEffect(editorId, editorFeedback.error) {
        if (editorId == null) editorFeedback.error?.let { message ->
            feedback.showSnackbar(message)
            model.clearEditorError()
        }
    }

    val tools = model.tools
    val config by tools.settings.collectAsStateWithLifecycle()
    val due by model.payments.collectAsStateWithLifecycle()
    val currentSummary by model.summary.collectAsStateWithLifecycle()
    val currentBudget = currentSummary?.let { calculateMonthlyBudget(it, br.com.contasalfa.DemoEnvironment.today()) }
    val mascotVisible by model.mascotEnabled.collectAsStateWithLifecycle()
    val balancesHidden by model.privateHome.collectAsStateWithLifecycle()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val showTools: () -> Unit = { coroutineScope.launch { drawer.open() } }
    val context = LocalContext.current
    val mediaPreferences by model.kyuMedia.collectAsStateWithLifecycle()
    val motion by model.kyuReduceMotion.collectAsStateWithLifecycle()
    val avatarFor: (br.com.contasalfa.mascot.MascotExpression) -> br.com.contasalfa.mascot.AvatarStyle = { expression ->
        val options = mediaPreferences[expression] ?: br.com.contasalfa.mascot.KyuMediaOptions()
        val slots = br.com.contasalfa.mascot.availableMascotSlots(context, expression)
        val slot = model.mediaSession.select(expression, options, slots)
        br.com.contasalfa.mascot.AvatarStyle(slot, options.crops[slot] ?: br.com.contasalfa.mascot.AvatarCrop(),
            motion || !ValueAnimator.areAnimatorsEnabled())
    }
    var awaiting by rememberSaveable { mutableStateOf<String?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        awaiting?.let { if (granted) tools.setEnabled(ToolSetting.valueOf(it), true) }
        awaiting = null
        if (!granted) coroutineScope.launch { feedback.showSnackbar("Permissão para notificações desativada.") }
    }
    val toggleTool: (ToolSetting, Boolean) -> Unit = { setting, enabled ->
        val notification = setting == ToolSetting.PLAN || setting == ToolSetting.DUE
        if (enabled && notification && !context.canNotify()) {
            if (Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                awaiting = setting.name
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                coroutineScope.launch { feedback.showSnackbar("Ative as notificações do Arcanum nos ajustes do Android.") }
            }
        } else tools.setEnabled(setting, enabled)
    }
    BackHandler(drawer.isOpen) { coroutineScope.launch { drawer.close() } }
    ModalNavigationDrawer(
        drawerState = drawer,
        scrimColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = .67f),
        gesturesEnabled = true,
        drawerContent = {
            val drawerVisible = drawer.isOpen || drawer.targetValue == DrawerValue.Open
            val monthData = if (drawerVisible) planningMonth(model, overviewMonth) else null
            val drawerBudget = monthData?.let { calculateMonthlyBudget(it.summary, br.com.contasalfa.DemoEnvironment.today()) }
            val groups by model.drawerGroups.collectAsStateWithLifecycle()
            val weekEnd = br.com.contasalfa.DemoEnvironment.today().plusDays(7)
            val goals = if (drawerVisible && balancesHidden == false) {
                model.reserveLedger.state.collectAsStateWithLifecycle(initialValue = emptyList()).value
            } else emptyList()
            val reserve = goals.firstOrNull { it.account.id == br.com.contasalfa.data.EMERGENCY_RESERVE_ID }
            val activeGoals = goals.filter { it.account.id != br.com.contasalfa.data.EMERGENCY_RESERVE_ID &&
                it.account.status == br.com.contasalfa.finance.GoalStatus.ACTIVE.name }
            val fixed = monthData?.commitments.orEmpty().filter {
                !it.income && it.installment == null && it.displayCompetence == overviewMonth
            }
            val fixedSummary = if (monthData == null) null else "${fixed.count { it.settled }} de ${fixed.size} pagos"
            ToolsDrawer(
                exposed = drawerVisible,
                count = due.count { it.due <= weekEnd },
                cardCount = cards.cards.size,
                budget = drawerBudget.takeIf { balancesHidden == false },
                fixedSummary = fixedSummary,
                goalSummary = activeGoals.takeIf { it.isNotEmpty() }?.let { "${it.size} ativas" },
                reserveSummary = reserve?.savedCents?.let(::formatMoney),
                activeTab = AppTab.fromRoute(route),
                onPrimary = { tab ->
                    coroutineScope.launch { drawer.close(); openTab(tab) }
                },
                onSettings = { coroutineScope.launch { drawer.close(); openDetail(SETTINGS_ROUTE) } },
                available = drawerBudget?.availability?.nowCents?.takeIf { balancesHidden == false },
                activeRoute = when {
                    route == PLAN_LIMITS_ROUTE -> "drawer-limits"
                    route == "goal-details/{id}" -> "financial-goals"
                    else -> route
                },
                groupStates = groups, setGroup = model::setDrawerGroup,
                openDestination = { destination ->
                    coroutineScope.launch {
                        drawer.close()
                        when (destination) {
                            "drawer-limits" -> openPlanning(true)
                            OVERVIEW_ROUTE, CALENDAR_ROUTE, DIAGNOSTICS_ROUTE, HISTORY_ROUTE, SPENDING_ANALYSIS_ROUTE -> openReport(overviewMonth, destination)
                            else -> openDetail(destination)
                        }
                    }
                },
                close = { coroutineScope.launch { drawer.close() } },
            ) { page ->
                coroutineScope.launch {
                    drawer.close()
                    openDetail(page.route)
                }
            }
        },
    ) {
        Scaffold(
            topBar = {
                if (br.com.contasalfa.DemoEnvironment.active) br.com.contasalfa.feature.DemoBanner(onExitDemo)
            },
            snackbarHost = { SnackbarHost(feedback) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showTabs) {
                    val active = if (route == OVERVIEW_ROUTE && AppTab.ANALYSIS in navigation.tabs) AppTab.ANALYSIS else AppTab.fromRoute(if (ToolPage.entries.any { it.route == route }) nav.previousBackStackEntry?.destination?.route else route)
                    val selectTab: (AppTab)->Unit = select@{ tab ->
                        if (tab == AppTab.ANALYSIS) {
                            if (route != OVERVIEW_ROUTE) {
                                closeTabDetails()
                                openReport(overviewMonth, OVERVIEW_ROUTE)
                            }
                            return@select
                        }
                        if (tab == AppTab.EXTRACT &&
                            (route == OVERVIEW_ROUTE || route == HISTORY_ROUTE || route == CALENDAR_ROUTE ||
                                route == SPENDING_ANALYSIS_ROUTE || route == GENERAL_SIMULATOR_ROUTE)) {
                            openExtract(reportMonth?.let(YearMonth::parse) ?: currentMonth)
                        } else if (tab == AppTab.EXTRACT && (route == AppTab.HOME.route || route == AppTab.PLANNING.route) &&
                            (extractMonth?.let(YearMonth::parse) ?: currentMonth) != overviewMonth
                        ) {
                            openExtract(overviewMonth)
                        } else openTab(tab)
                    }
                    if(LocalR2.current==null) AppBottomBar(active,navigation,onSelect=selectTab)
                    else LookNavigation(active,navigation,route==CARDS_ROUTE,
                        {if(route!=CARDS_ROUTE)openDetail(CARDS_ROUTE)},{openEditor()},selectTab)
                }
            },
        ) { padding ->
            val overlay = LocalR2.current==null && navigation.floating && showTabs && route != AppTab.SHOPPING.route
            val bottom = padding.calculateBottomPadding()
            CompositionLocalProvider(
                LocalHiddenTabs provides hiddenTabs,
                LocalBottomBarClearance provides if (overlay) bottom else 0.dp,
                br.com.contasalfa.feature.LocalToolsMenu provides showTools,
                br.com.contasalfa.feature.LocalPageBack provides { nav.popBackStack(); Unit },
            ) {
                NavHost(
                    nav, AppTab.HOME.route, Modifier.padding(top = padding.calculateTopPadding(), bottom = if (overlay) 0.dp else bottom),
                    enterTransition = { if (ValueAnimator.areAnimatorsEnabled()) fadeIn(tween(135)) else EnterTransition.None },
                    exitTransition = { if (ValueAnimator.areAnimatorsEnabled()) fadeOut(tween(85)) else ExitTransition.None },
                ) {
                    composable(AppTab.HOME.route) {
                        val light = !LocalAlfaDark.current
                        val data = planningMonth(model, overviewMonth)
                        val privateHome by model.privateHome.collectAsStateWithLifecycle()
                        val lastBackup by model.backups.lastBackup.collectAsStateWithLifecycle()
                        val needsBackup = !br.com.contasalfa.DemoEnvironment.active && System.currentTimeMillis() - maxOf(lastBackup, model.backups.initializedAt) > TimeUnit.DAYS.toMillis(14)
                        val homeLayout by model.homeLayout.collectAsStateWithLifecycle()
                        val organizations by model.homeModules.collectAsStateWithLifecycle()
                        val displays by model.homeDisplay.collectAsStateWithLifecycle()
                        val layout = homeLayout
                        if (data == null || privateHome == null || layout == null || organizations[layout] == null || displays[layout] == null) {
                            Loading()
                        } else {
                            val enabled by model.mascotEnabled.collectAsStateWithLifecycle()
                            val planningState by model.settingsState.collectAsStateWithLifecycle()
                            val modules = organizations.getValue(layout)
                            val calendar = if (privateHome == false && HomeModule.AGENDA in modules) {
                                remember(model, overviewMonth) { model.monthCalendar(overviewMonth) }
                                    .collectAsStateWithLifecycle(initialValue = null).value
                            } else null
                            val phrases by model.kyuPhrases.collectAsStateWithLifecycle()
                            HomeScreen(
                                avatarFor = avatarFor,
                                phraseFor = { presentation ->
                                    model.phraseSession.text(presentation, phrases[presentation.expression] ?: br.com.contasalfa.mascot.KyuPhrases())
                                },
                                creditExposure = remember(cards) { cards.limitedCreditExposure() },
                                onCards = { openDetail(CARDS_ROUTE) },
                                calendar = calendar,
                                onCalendar = { openReport(overviewMonth, CALENDAR_ROUTE) },
                                onCalendarDay = { day ->
                                    openReport(overviewMonth, CALENDAR_ROUTE)
                                    openExtract(overviewMonth, fromReport = true, day = day)
                                },
                                summary = data.summary,
                                month = overviewMonth,
                                onBudget = { openPlanning(limits = false) },
                                onFixedCenter = { openDetail(FIXED_CENTER_ROUTE) },
                                onAdjustLimits = { openPlanning(limits = true) },
                                onSaveLimit = { change, done -> model.saveCategoryLimits(overviewMonth, listOf(change), done) },
                                scheduledLimits = remember(model, overviewMonth) { model.scheduledCategoryLimits(overviewMonth) },
                                planningBusy = planningState.saving,
                                planningError = planningState.error,
                                onToggleTheme = { model.setLightTheme(!light) },
                                onSettings = { openDetail(SETTINGS_ROUTE) },
                                recent = data.transactions,
                                statementDetails = data.statementDetails,
                                cardInvoicesOutstandingCents = data.cardInvoicesOutstandingCents,
                                limitUsage = data.homeLimitUsage,
                                onViewTransactions = { openExtract(overviewMonth) },
                                onViewOverview = { openReport(overviewMonth, OVERVIEW_ROUTE) },
                                onEditTransaction = { openEditor(it) },
                                onAddExpense = { openEditor() },
                                onAddIncome = { openEditor(type = TransactionType.INCOME) },
                                showMascot = enabled,
                                privateHome = privateHome == true,
                                layout = layout,
                                agendaList = model.agendaList.collectAsStateWithLifecycle().value,
                                onAgendaList = model::setAgendaList,
                                modules = modules,
                                display = displays.getValue(layout),
                                onModulesChange = { order, display -> model.setHomeModules(layout, order, display) },
                                onLayoutChange = model::setHomeLayout,
                                onPrivateHomeChange = model::setPrivateHome,
                                limits = data.limits,
                                fixed = data.commitments,
                                onMonth = changeMonth,
                                onFixedPaid = { id, paid -> model.setCommitmentPaid(overviewMonth, id, paid) },
                                onManageFixed = manageFixed,
                                onMarkFixed = markFixed,
                                onManageStatement = { manageStatement(overviewMonth) },
                                onCreateFixed = { model.addCommitment(overviewMonth, it) },
                                fixedRegistration = fixedRegistration(overviewMonth),
                                limitRegistration = limitRegistration(overviewMonth),
                                onCreditPaid = { model.setStatementPaid(overviewMonth, it) },
                                onStatement = { openReport(overviewMonth, HISTORY_ROUTE) },
                                cardShortcut = { CardHomeTile(cards, overviewMonth) { openDetail(CARDS_ROUTE) } },
                                onTools = showTools,
                                onPlanTool = { openDetail(ToolPage.PLAN.route) },
                                onDueTool = { openDetail(ToolPage.DUE.route) },
                                upcoming = due,
                                onUpcomingDay = { day ->
                                    val competence = br.com.contasalfa.finance.financialCompetence(day, data.summary.financialMonthStartDay)
                                    openReport(competence, CALENDAR_ROUTE, calendarDay = day)
                                },
                                onBackupReminder = if (needsBackup) ({ openDetail(SETTINGS_ROUTE) }) else null,
                            )
                        }
                    }

                    composable(AppTab.EXTRACT.route) {
                        val month = extractMonth?.let(YearMonth::parse) ?: currentMonth
                        ExtractRoute(
                            model, month, filterRequest, categoryFocus, expensesOnly,
                            onBack = { openTab(AppTab.HOME) },
                            onMonthChange = { extractMonth = it.toString() },
                            onViewOverview = { openReport(month, OVERVIEW_ROUTE) },
                            onViewHistory = { openReport(month, HISTORY_ROUTE) },
                            onViewCalendar = { openReport(month, CALENDAR_ROUTE) },
                            onTools = showTools,
                            onEdit = { openEditor(it) },
                        )
                    }

                    composable(EXTRACT_DETAIL_ROUTE) {
                        BackHandler(enabled = route == EXTRACT_DETAIL_ROUTE && !drawer.isOpen && editorId == null) {
                            nav.popBackStack()
                        }
                        ExtractRoute(
                            model, extractMonth?.let(YearMonth::parse) ?: currentMonth,
                            filterRequest, categoryFocus, expensesOnly,
                            day = dateFocus?.let(LocalDate::parse),
                            onBack = { nav.popBackStack() },
                            onMonthChange = { extractMonth = it.toString() },
                            onEdit = { openEditor(it) },
                        )
                    }

                    composable(CALENDAR_ROUTE) {
                        val month = reportMonth?.let(YearMonth::parse) ?: currentMonth
                        val data = key(month) {
                            remember(model, month) { model.monthCalendar(month) }
                                .collectAsStateWithLifecycle(initialValue = null).value
                        }
                        val projectionFilter by model.calendarProjectionFilter.collectAsStateWithLifecycle(
                            initialValue = br.com.contasalfa.finance.CalendarProjectionFilter.ALL,
                        )
                        val calendarContext by model.calendarContext.collectAsStateWithLifecycle(
                            initialValue = br.com.contasalfa.data.CalendarPreferences(),
                        )
                        val calendarState by model.settingsState.collectAsStateWithLifecycle()
                        if (data == null) Loading() else CalendarScreen(
                            month, data,
                            back = { nav.popBackStack() }, tools = showTools,
                            context = calendarContext,
                            cards = cards.cards.map { it.id to it.name },
                            onContext = model::updateCalendarContext,
                            contextError = calendarState.error,
                            shopping = model.shopping,
                            savedProjectionFilter = projectionFilter,
                            onProjectionFilter = model::setCalendarProjectionFilter,
                            habitCategory = model.habitCategory.collectAsStateWithLifecycle(initialValue = null).value,
                            onHabitCategory = model::setHabitCategory,
                            initialHabits = calendarStartsInHabits,
                            initialDate = calendarDateFocus?.let(LocalDate::parse),
                            onOpenDiagnostics = { openReport(month, OVERVIEW_ROUTE) },
                            onMonthChange = { calendarDateFocus = null; reportMonth = it.toString() },
                            onOpenDay = { date -> openExtract(month, fromReport = true, day = date) },
                            onOpenEvent = { source ->
                                when (source) {
                                    is CalendarEventSource.LedgerEntry -> openEditor(source.id)
                                    is CalendarEventSource.Commitment -> manageFixed(source.item)
                                    is CalendarEventSource.Statement -> manageStatement(source.month)
                                    is CalendarEventSource.CardBill -> {
                                        calendarCardId = source.cardId
                                        calendarCardMonth = source.month.toString()
                                        openDetail(CARDS_ROUTE)
                                    }
                                }
                            },
                        )
                    }

                    listOf(OVERVIEW_ROUTE, DIAGNOSTICS_ROUTE, SPENDING_ANALYSIS_ROUTE).forEach { analysisRoute ->
                        composable(analysisRoute) {
                            val month = reportMonth?.let(YearMonth::parse) ?: currentMonth
                            val data = remember(model, month) { model.analysisLedger(month, includeDiagnostics = true) }
                                .collectAsStateWithLifecycle(initialValue = null).value
                            if (data == null || data.summary.month != month) {
                                FinanceScreen(title = "Análises", modifier = Modifier.testTag("analysis-screen")) {
                                    Loading()
                                }
                            } else {
                                val previous = key(month) {
                                    remember(model, month) { model.analysisLedger(month.minusMonths(1)) }
                                        .collectAsStateWithLifecycle(initialValue = null).value
                                }
                                val trend = key(month) {
                                    remember(model, month) { model.realizedTrend(month) }
                                        .collectAsStateWithLifecycle(initialValue = emptyList()).value
                                }
                                val sensitivity by model.insightSensitivity.collectAsStateWithLifecycle(
                                    initialValue = br.com.contasalfa.finance.InsightSensitivity(),
                                )
                                val insightCalendar = if (analysisRoute == OVERVIEW_ROUTE) {
                                    remember(model, month) { model.monthCalendar(month) }
                                        .collectAsStateWithLifecycle(initialValue = null).value
                                } else null
                                InsightsScreen(
                                    calendar = insightCalendar,
                                    onBackToSummary = { if (!nav.popBackStack()) openTab(AppTab.HOME) },
                                    onTools = showTools,
                                    limitUsage = data.homeLimitUsage,
                                    onEditPlan = if (month == overviewMonth) ({ openDetail(PLAN_EDITOR_ROUTE) }) else null,
                                    sensitivity = sensitivity,
                                    startsInDiagnostics = analysisRoute == DIAGNOSTICS_ROUTE,
                                    startsInSpending = analysisRoute == SPENDING_ANALYSIS_ROUTE,
                                    onSaveSensitivity = model::setInsightSensitivity,
                                    recordedInsights = model.insightHistory.collectAsStateWithLifecycle(initialValue = emptyList()).value,
                                    onRecordInsights = model::recordInsightHistory,
                                    modifier = Modifier.testTag("analysis-screen"),
                                    trend = trend,
                                    fullTrend = remember(model, month) { model.fullRealizedTrend(month) },
                                    summary = data.summary, transactions = data.transactions,
                                    diagnosticDetails = data.diagnostics,
                                    onOpenProtection = { openDetail("emergency-reserve") },
                                    onOpenCommitments = { openReport(month, CALENDAR_ROUTE) },
                                    previous = previous?.summary?.takeIf { it.month == month.minusMonths(1) },
                                    previousTransactions = previous?.takeIf { it.summary.month == month.minusMonths(1) }?.transactions,
                                    onOpenSpendingDay = { day, category -> openExtract(month, category, fromReport = true, day = day) },
                                    onMonthChange = { reportMonth = it.toString() },
                                    maxMonth = maxOf(currentMonth, month),
                                    onOpenHistory = { openReport(month, HISTORY_ROUTE) },
                                    onOpenSimulator = { openDetail(GENERAL_SIMULATOR_ROUTE) },
                                    onOpenProjections = { openDetail(ToolPage.PROJECTION.route) },
                                    onOpenCalendarHabits = { openReport(month, CALENDAR_ROUTE, calendarHabits = true) },
                                    onOpenTransactions = { category -> openExtract(month, category, fromReport = true) },
                                )
                            }
                        }

                    }

                    composable(GENERAL_SIMULATOR_ROUTE) {
                        val reference by model.scenarioReference.collectAsStateWithLifecycle()
                        br.com.contasalfa.feature.GeneralSimulatorScreen(model.scenarioStore, reference, cards)
                    }

                    composable(HISTORY_ROUTE) {
                        val month = reportMonth?.let(YearMonth::parse) ?: currentMonth
                        val data = ledgerMonth(model, month)
                        if (data == null || data.summary.month != month) {
                            FinanceScreen(title = "Histórico", modifier = Modifier.testTag("history-screen")) { Loading() }
                        } else {
                            val recent by model.recentMonths.collectAsStateWithLifecycle()
                            val statementState by model.settingsState.collectAsStateWithLifecycle()
                            val closingState by model.closingState.collectAsStateWithLifecycle()
                            val closing = key(month) {
                                remember(model, month) { model.monthlyClosing(month) }
                                    .collectAsStateWithLifecycle(initialValue = null).value
                            }
                            HistoryScreen(
                                month, { reportMonth = it.toString() }, data.summary, data.transactions,
                                modifier = Modifier.testTag("history-screen"),
                                recentMonths = recent, onViewTransactions = { openExtract(month, fromReport = true) },
                                onSaveStatement = { expected, recurring -> model.saveStatement(month, expected, recurring) },
                                onStatementPaid = { model.setStatementPaid(month, it) },
                                onManageStatement = { manageStatement(month) },
                                statementSaving = statementState.saving, statementError = statementState.error,
                                closing = closing, closingSaving = closingState.saving, closingError = closingState.error,
                                onCapturePlan = { model.captureOriginalPlan(month) },
                            )
                        }
                    }

                    composable(AppTab.SHOPPING.route) {
                        val projection = if (ToolSetting.PROJECTION in config.enabled) {
                            model.projection.collectAsStateWithLifecycle().value
                        } else null
                        ShoppingScreen(model.shopping, currentBudget?.availability?.nowCents, projection, showTools,
                            onCheckoutVisibility = { checkoutVisible = it },
                            onBackToHome = { openTab(AppTab.HOME) }, detailId = shoppingDetailId, onProductDetailChanged = { shoppingDetailId = it })
                    }

                    composable(CARDS_ROUTE) {
                        val cardMonth = calendarCardMonth?.let(YearMonth::parse) ?: overviewMonth
                        val changeCardMonth: (YearMonth) -> Unit = if (calendarCardId == null) changeMonth
                            else ({ calendarCardMonth = it.toString() })
                        DisposableEffect(Unit) {
                            onDispose {
                                if (nav.currentDestination?.route != CARDS_ROUTE) {
                                    calendarCardId = null
                                    calendarCardMonth = null
                                }
                            }
                        }
                        CardsScreen(model.cards, cards, cardMonth, changeCardMonth, model::commitments,
                            model::monthSummary, config.overrides,
                            { key, days -> tools.setLead(key, days) }, initialCardId = calendarCardId,
                            invoiceMinimums = model.registrationRules.collectAsStateWithLifecycle(br.com.contasalfa.data.RegistrationRules()).value.invoiceMinimums,
                            setInvoiceMinimum = model::setInvoiceMinimum,
                            tools = showTools,
                            newPurchase = { openEditor(cardId = it) },
                        ) { nav.popBackStack() }
                    }

                    ToolPage.entries.filter { it != ToolPage.CARDS }.forEach { page ->
                        composable(page.route) {
                            val projection = if (page == ToolPage.PROJECTION) model.projection.collectAsStateWithLifecycle().value else null
                            val frequent = if (page == ToolPage.FREQUENT) model.suggestions.collectAsStateWithLifecycle().value.frequent
                                else emptyList()
                            val budget = if (page == ToolPage.PLAN) {
                                ledgerMonth(model, overviewMonth)?.summary?.let { calculateMonthlyBudget(it, br.com.contasalfa.DemoEnvironment.today()) }
                            } else currentBudget
                            ToolDetail(page, config, budget, due, projection, frequent,
                                back = { nav.popBackStack() }, toggle = toggleTool, setLead = tools::setLead,
                                simulate = { openDetail(GENERAL_SIMULATOR_ROUTE) })
                        }
                    }

                    composable(SETTINGS_ROUTE) {
                        val enabled by model.mascotEnabled.collectAsStateWithLifecycle()
                        val accent by model.accentSeed.collectAsStateWithLifecycle()
                        val light by model.lightTheme.collectAsStateWithLifecycle()
                        val state by model.settingsState.collectAsStateWithLifecycle()
                        SettingsScreen(enabled, model::setMascotEnabled, light, model::setLightTheme, state.error,
                            accent, model::setAccentSeed,
                            back = { nav.popBackStack() }, tools = showTools,
                            onOpenNavigation = { openDetail("navigation-settings") },
                            notificationConfig = config,
                            onNotificationChange = toggleTool,
                            onLeadDays = { tools.setLead(null, it) },
                            onReminderTime = tools::setReminderMinute,
                            previewHome = { openTab(AppTab.HOME) },
                            currentKyu = {
                                val source = planningMonth(model, overviewMonth)
                                val choices by model.kyuPhrases.collectAsStateWithLifecycle()
                                source?.let {
                                    val budget = br.com.contasalfa.finance.calculateMonthlyBudget(it.summary, br.com.contasalfa.DemoEnvironment.today())
                                    val kyu = br.com.contasalfa.feature.homePresentation(it.summary, budget, it.homeLimitUsage)
                                    val phrase = model.phraseSession.text(kyu, choices[kyu.expression] ?: br.com.contasalfa.mascot.KyuPhrases())
                                    Triple(kyu, avatarFor(kyu.expression), phrase)
                                }
                            },
                            onOpenDiagnostics = { openReport(overviewMonth, DIAGNOSTICS_ROUTE) },
                            onIconStyleChange = model::setIconStyle,
                            homeLayout = model.homeLayout.collectAsStateWithLifecycle().value,
                            onHomeLayout = model::setHomeLayout,
                            onOpenCharts = { openDetail("chart-preview") },
                            expressionEditor = if (br.com.contasalfa.DemoEnvironment.active) null else { expression ->
                                openDetail("kyu-expression/" + expression.name)
                            },
                            followsSystem = model.systemTheme.collectAsStateWithLifecycle().value,
                            themeSeeds = model.themeSeeds.collectAsStateWithLifecycle().value,
                            kyuReduceMotion = model.kyuReduceMotion.collectAsStateWithLifecycle().value,
                            setKyuReduceMotion = model::setKyuReduceMotion,
                            semanticColors = model.semanticColors.collectAsStateWithLifecycle().value,
                            applyAppearance = model::applyAppearance,
                            financialMonthStart = model.financialMonthStart.collectAsStateWithLifecycle().value,
                            agendaList = model.agendaList.collectAsStateWithLifecycle().value,
                            onAgendaList = model::setAgendaList,
                            onFinancialMonthStart = model::setFinancialMonthStart,
                            onOpenData = { openDetail("backup-settings") },
                            onOpenFixed = { openDetail(FIXED_CENTER_ROUTE) },
                            onOpenStorage = { openDetail("storage-settings") },
                            onOpenExports = if (br.com.contasalfa.DemoEnvironment.active) null else { { openExtract(overviewMonth, fromReport = true) } },
                            onAddCategory = { model.clearPaymentError(); openDetail("registration-category") },
                        )
                    }

                    composable("chart-preview") {
                        val ledger = ledgerMonth(model, overviewMonth)
                        br.com.contasalfa.feature.ChartPreviewScreen(ledger) { nav.popBackStack() }
                    }

                    composable("registration-category") {
                        br.com.contasalfa.feature.CategoryRegistration(model) { nav.popBackStack() }
                    }

                    composable("backup-settings") {
                        FinanceScreen(title = null) {
                            br.com.contasalfa.feature.ReferenceHeader({ nav.popBackStack() }, showTools) {
                                Text("Backup e restauração", style = MaterialTheme.typography.titleMedium)
                            }
                            if (br.com.contasalfa.DemoEnvironment.active) {
                                br.com.contasalfa.feature.DemoDataUnavailable()
                            } else DataSettings(model.backups)
                        }
                    }

                    composable("storage-settings") {
                        FinanceScreen(title = null) {
                            br.com.contasalfa.feature.ReferenceHeader({ nav.popBackStack() }, showTools) {
                                Text("Dados e aplicativo", style = MaterialTheme.typography.titleMedium)
                            }
                            br.com.contasalfa.feature.DemoModeSwitch(onStartDemo, onExitDemo)
                            if (br.com.contasalfa.DemoEnvironment.active) {
                                br.com.contasalfa.feature.DemoDataUnavailable()
                            } else DataSettings(model.backups, storageScreen = true) {
                                openExtract(overviewMonth, fromReport = true)
                            }
                        }
                    }

                    composable("navigation-settings") {
                        NavigationEditor(navigation, { nav.popBackStack() }) { model.setNavigation(it); nav.popBackStack() }
                    }
                    composable("kyu-expression/{name}") { entry ->
                        val expression = br.com.contasalfa.mascot.MascotExpression.entries.firstOrNull {
                            it.name == entry.arguments?.getString("name")
                        } ?: return@composable
                        val phrases by model.kyuPhrases.collectAsStateWithLifecycle()
                        val config = phrases[expression]
                        val media = model.kyuMedia.collectAsStateWithLifecycle().value[expression]
                        val reduced = model.kyuReduceMotion.collectAsStateWithLifecycle().value || !ValueAnimator.areAnimatorsEnabled()
                        if (config == null || media == null) Loading() else br.com.contasalfa.mascot.KyuExpressionEditor(
                            expression, config, media, reduced, { nav.popBackStack() },
                            model::committedKyuMedia, { value, options, commit -> model.savePhrases(expression, value, options, commit) },
                            switchExpression = { next ->
                                if (nav.popBackStack()) openDetail("kyu-expression/" + next.name)
                            })
                    }

                    composable(PLAN_EDITOR_ROUTE) {
                        val data = planningMonth(model, overviewMonth)
                        val state by model.settingsState.collectAsStateWithLifecycle()
                        var editingPercentages by rememberSaveable(overviewMonth.toString()) { mutableStateOf(false) }
                        if (data == null) Loading()
                        else {
                            if (editingPercentages) br.com.contasalfa.feature.PlanRegistration(
                                data.summary, state.saving, state.error,
                                close = { editingPercentages = false },
                                advanced = { editingPercentages = false },
                                save = { expected, next, done -> model.changeRegisteredPlan(overviewMonth, expected, next, done) },
                            )
                            PlanEditor(
                                data.summary, data.commitments, state.saving, state.error,
                                onPercentages = { editingPercentages = true },
                                onBack = { nav.popBackStack() },
                                onAddIncome = { draft -> model.addCommitment(overviewMonth, draft) },
                                fixedRegistration = fixedRegistration(overviewMonth),
                                onIncome = manageFixed,
                                onFixed = { openDetail(FIXED_CENTER_ROUTE) },
                                onCards = { openDetail(CARDS_ROUTE) },
                                onLimits = { openDetail("planning-limits/$overviewMonth") },
                                onOpenRecords = { openDetail("planning-records/$overviewMonth") },
                                onGoals = { openDetail("financial-goals") },
                                onSave = { target -> model.saveSavingsTarget(overviewMonth, target) { nav.popBackStack() } },
                            )
                        }
                    }

                    composable(FIXED_CENTER_ROUTE) {
                        val subscriptions by model.subscriptions.collectAsStateWithLifecycle(initialValue = emptyList())
                        val data = planningMonth(model, overviewMonth)
                        val state by model.settingsState.collectAsStateWithLifecycle()
                        if (data == null) Loading() else FixedCenter(
                            tools = showTools,
                            month = overviewMonth,
                            items = data.commitments.filter { it.installment == null },
                            onMonth = changeMonth,
                            onBack = { nav.popBackStack() },
                            onAdd = { model.addCommitment(overviewMonth, it) },
                            fixedRegistration = fixedRegistration(overviewMonth),
                            onManage = manageFixed,
                            onPaid = markFixed,
                            onHistory = { openDetail(FIXED_HISTORY_ROUTE) },
                            onSubscriptions = { openDetail(SUBSCRIPTIONS_ROUTE) },
                            subscriptionIds = subscriptions.mapTo(hashSetOf()) { it.id },
                            subscriptions = subscriptions,
                            onSubscriptionChange = model::markSubscription,
                            onLimits = {
                                nav.popBackStack()
                                openPlanning(limits = true)
                            },
                            busy = state.saving,
                            error = state.error,
                        )
                    }

                    composable(SUBSCRIPTIONS_ROUTE) {
                        val services by model.subscriptions.collectAsStateWithLifecycle(initialValue = null)
                        val state by model.settingsState.collectAsStateWithLifecycle()
                        val month = br.com.contasalfa.DemoEnvironment.month()
                        if (services == null) Loading() else SubscriptionsScreen(
                            checkNotNull(services), month, state.saving, state.error,
                            onBack = { nav.popBackStack() },
                            onAdd = { model.addCommitment(month, it) },
                            fixedRegistration = fixedRegistration(month),
                            onManage = manageFixed,
                            onEnd = { id -> model.endCommitment(month.plusMonths(1), id) {} },
                            onResume = model::resumeSubscription,
                            onHistory = { openDetail(FIXED_HISTORY_ROUTE) },
                        )
                    }

                    composable(FIXED_HISTORY_ROUTE) {
                        val financialMonthStart by model.financialMonthStart.collectAsStateWithLifecycle()
                        FixedRealizationHistory(overviewMonth.year, model::fixedRealizationHistory, { nav.popBackStack() }) { date ->
                            openExtract(br.com.contasalfa.finance.financialCompetence(date, financialMonthStart),
                                fromReport = true, day = date)
                        }
                    }

                    listOf("financial-goals", "emergency-reserve").forEach { destination ->
                        composable(destination) {
                            val data = planningMonth(model, overviewMonth)
                            val financialMonthStart by model.financialMonthStart.collectAsStateWithLifecycle()
                            if (data == null) Loading() else {
                                val emergency = destination == "emergency-reserve"
                                if (!emergency) {
                                    br.com.contasalfa.feature.GoalLedgerScreen(model.reserveLedger,
                                        calculateMonthlyBudget(data.summary, br.com.contasalfa.DemoEnvironment.today()),
                                        overviewMonth, financialMonthStart, changeMonth, { nav.popBackStack() }, showTools,
                                        onGoalDetails = { id -> nav.navigate("goal-details/${android.net.Uri.encode(id)}") })
                                } else FinanceScreen(title = null, referencePalette = br.com.contasalfa.feature.ReferencePalette.RESERVE) {
                                    br.com.contasalfa.feature.ReserveHeader("Reserva de emergência", overviewMonth, changeMonth) { nav.popBackStack() }
                                    val essentialSources = if (emergency) {
                                        key(overviewMonth) {
                                            remember(model, overviewMonth) { model.essentialSources(overviewMonth) }
                                                .collectAsStateWithLifecycle(initialValue = emptyList()).value
                                        }
                                    } else emptyList()
                                    ReserveLedgerPanel(model.reserveLedger,
                                        calculateMonthlyBudget(data.summary, br.com.contasalfa.DemoEnvironment.today()), overviewMonth,
                                        financialMonthStart, emergencyOnly = emergency, essentialSources = essentialSources,
                                        onGoalDetails = { id -> nav.navigate("goal-details/${android.net.Uri.encode(id)}") })
                                }
                            }
                        }
                    }

                    composable("acquisition-history") {
                        br.com.contasalfa.feature.AcquisitionHistory(model.shopping) { nav.popBackStack() }
                    }

                    composable("goal-details/{id}") { entry ->
                        val id = entry.arguments?.getString("id") ?: return@composable
                        val data = planningMonth(model, overviewMonth)
                        val start by model.financialMonthStart.collectAsStateWithLifecycle()
                        if (data == null) Loading() else FinanceScreen(title = null, referencePalette = br.com.contasalfa.feature.ReferencePalette.GOALS) {
                            br.com.contasalfa.feature.ReserveHeader("Detalhes da meta", overviewMonth, changeMonth) { nav.popBackStack() }
                            ReserveLedgerPanel(model.reserveLedger, calculateMonthlyBudget(data.summary, br.com.contasalfa.DemoEnvironment.today()),
                                overviewMonth, start, detailId = id)
                        }
                    }

                    listOf(AppTab.PLANNING.route, PLAN_LIMITS_ROUTE, PLAN_RECORDS_ROUTE).forEach { route ->
                        composable(route) { entry ->
                            val limitsOnly = route == PLAN_LIMITS_ROUTE
                            val recordsOnly = route == PLAN_RECORDS_ROUTE
                            val routePeriod = entry.arguments?.getString("month")
                            var limitsPeriod by rememberSaveable(routePeriod) { mutableStateOf(routePeriod) }
                            val planningPeriod = (if (limitsOnly) limitsPeriod else routePeriod)?.let(YearMonth::parse)
                                ?: overviewMonth
                            val state by model.settingsState.collectAsStateWithLifecycle()
                            val categories by model.categories.collectAsStateWithLifecycle()
                            val previousLimits = key(planningPeriod) {
                                remember(model, planningPeriod) { model.categoryLimits(planningPeriod.minusMonths(1)) }
                                    .collectAsStateWithLifecycle(initialValue = emptyList()).value
                            }
                            val data = planningMonth(model, planningPeriod)
                            if (data == null) {
                                Loading()
                            } else {
                                PlanningScreen(
                                    data.summary, data.limits, data.transactions, data.commitments, categories,
                                    if (limitsOnly) ({ limitsPeriod = it.toString() }) else changeMonth,
                                    onSaveLimit = { change, done -> model.saveCategoryLimits(planningPeriod, listOf(change), done) },
                                    scheduledLimits = remember(model, planningPeriod) { model.scheduledCategoryLimits(planningPeriod) },
                                    previousMonthLimits = previousLimits,
                                    onGoals = { openDetail("financial-goals") },
                                    onReserve = { openDetail("emergency-reserve") },
                                    onCopyLimits = { names, done -> model.copyLimitsFromPreviousMonth(planningPeriod, names, done) },
                                    showLimits = false,
                                    onOpenLimits = { openDetail("planning-limits/$planningPeriod") },
                                    onBackFromLimits = if (limitsOnly) ({ nav.popBackStack() }) else null,
                                    onBackToHome = { openTab(AppTab.HOME) },
                                    onBackFromRecords = if (recordsOnly) ({ nav.popBackStack() }) else null,
                                    onStatementPaid = { model.setStatementPaid(planningPeriod, it) },
                                    onSaveSavings = { target, saved -> model.saveSavings(planningPeriod, target, saved) },
                                    onFixedPaid = { id, paid -> model.setCommitmentPaid(planningPeriod, id, paid) },
                                    onManageFixed = manageFixed,
                                    onMarkFixed = markFixed,
                                    onManageStatement = { manageStatement(planningPeriod) },
                                    onCreateFixed = { model.addCommitment(planningPeriod, it) },
                                    fixedRegistration = fixedRegistration(planningPeriod),
                                    limitRegistration = limitRegistration(planningPeriod),
                                    onCards = { openDetail(CARDS_ROUTE) },
                                    onTools = showTools,
                                    onPlanTool = { openDetail(ToolPage.PLAN.route) },
                                    onAdjustPlan = { openDetail(PLAN_EDITOR_ROUTE) },
                                    onLimitEntries = { category -> openExtract(planningPeriod, category, fromReport = true) },
                                    objectives = model.reserveLedger.state.collectAsStateWithLifecycle(initialValue = emptyList()).value
                                        .filter { it.account.status == "ACTIVE" },
                                    onObjective = { id ->
                                        if (id == br.com.contasalfa.data.EMERGENCY_RESERVE_ID) openDetail(id)
                                        else nav.navigate("goal-details/${android.net.Uri.encode(id)}")
                                    },
                                    onSimulator = { openDetail(GENERAL_SIMULATOR_ROUTE) },
                                    onProjections = { openDetail(ToolPage.PROJECTION.route) },
                                    onCalendar = { openReport(planningPeriod, CALENDAR_ROUTE) },
                                    limitPresentation = model.limitPresentation.collectAsStateWithLifecycle(initialValue = emptyMap()).value,
                                    onLimitPresentation = { category, value ->
                                        model.setLimitPresentation(category, value)
                                        if (value?.warningPercent != null && !context.canNotify()) {
                                            if (Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(
                                                    context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else coroutineScope.launch { feedback.showSnackbar("Ative as notificações do Arcanum nos ajustes do Android.") }
                                        }
                                    },
                                    onEndFixed = { id ->
                                        val monthToEnd = planningPeriod
                                        model.endCommitment(monthToEnd, id) { undo ->
                                            feedback.currentSnackbarData?.dismiss()
                                            coroutineScope.launch {
                                                if (feedback.showSnackbar("Fixo encerrado", actionLabel = "Desfazer",
                                                        withDismissAction = true, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed
                                                ) undo()
                                            }
                                        }
                                    },
                                    saving = state.saving, error = state.error,
                                    projection = model.projection.collectAsStateWithLifecycle().value,
                                )
                            }
                        }
                    }
                }
            }
        }

    }

    selectedFixed?.let { item ->
        val state by model.settingsState.collectAsStateWithLifecycle()
        val month = item.competence
        val close = { selectedFixed = null }
        val rateHistory = key(item.seriesId) {
            remember(model, item.seriesId) { model.fixedRateHistory(item.seriesId) }
                .collectAsStateWithLifecycle(initialValue = null).value
        }
        ObligationPaymentSheet(
            item.name, item.displayCompetence, item.paidCents, item.remainingCents, item.plannedCents,
            item.settled, state.saving, state.error, close,
            onPayment = { amount, settled, date, note -> model.recordFixed(month, item.id, amount, settled, date, note, close) },
            variableAmount = item.variableAmount,
            fixedIncome = item.income.takeIf { item.transactionId == null },
            ruleNote = item.note,
            revisionAfter = maxOf(currentMonth, item.starts.minusMonths(1)),
            onEditAppearance = if (item.transactionId == null) ({
                model.clearPaymentError()
                selectedFixed = null
                fixedAppearance = item
            }) else null,
            allowPaymentNote = item.transactionId == null,
            payments = item.payments,
            rateHistory = rateHistory,
            onReverse = { date -> model.reverseFixed(month, item.id, date, close) },
            onEditAmount = if (item.transactionId == null) ({ amount -> model.editFixed(month, item.id, amount, close) }) else null,
            onReviseAmount = if (item.recurring) {
                { firstMonth, amount -> model.reviseFixed(firstMonth, item.seriesId, amount, close) }
            } else null,
            onCancelOccurrence = if (item.transactionId == null) ({ model.cancelFixed(month, item.id, close) }) else null,
            onEditEntry = item.transactionId?.let { id -> { close(); openEditor(id) } },
        )
    }
    fixedAppearance?.let { item ->
        val state by model.settingsState.collectAsStateWithLifecycle()
        val close = { fixedAppearance = null }
        br.com.contasalfa.feature.FixedAppearanceEditor(item, state.saving, state.error, close) { note, icon, color ->
            model.updateFixedAppearance(item.seriesId, note, icon, color, close)
        }
    }
    selectedStatement?.let { selection ->
        val month = YearMonth.parse(selection)
        val statement = remember(model, month) { model.statementObligation(month) }
            .collectAsStateWithLifecycle(initialValue = null).value
        val state by model.settingsState.collectAsStateWithLifecycle()
        val close = { selectedStatement = null }
        statement?.let {
            ObligationPaymentSheet(
                "Fatura do cartão", month, it.paidCents, it.remainingCents, it.plannedCents,
                it.settled, state.saving, state.error, close,
                onPayment = { amount, settled, date, _ -> model.recordStatement(month, amount, settled, date, close) },
                payments = it.payments,
                onReverse = { date -> model.reverseStatement(month, date, close) },
            )
        }
    }

    editorId?.let { id ->
        val state by model.editorState.collectAsStateWithLifecycle()
        val close = { editorId = null }
        if (id == 0L) {
            br.com.contasalfa.feature.TransactionRegistration(model, editorType, cards.cards, editorCardId, overviewMonth, close)
        } else ArcanumSheet(
            onDismissRequest = { if (!state.saving) close() },
            text = {
                EditorRoute(model, id, editorType, close, ToolSetting.FREQUENT in config.enabled, editorCardId) { inserted ->
                    feedback.currentSnackbarData?.dismiss()
                    coroutineScope.launch {
                        if (feedback.showSnackbar("Lançamento salvo", actionLabel = "Desfazer",
                                withDismissAction = true, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                            model.deleteTransaction(inserted) {}
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun ExtractRoute(
    model: FinanceViewModel,
    month: YearMonth,
    filterRequest: Int,
    category: String?,
    expensesOnly: Boolean,
    onMonthChange: (YearMonth) -> Unit,
    onEdit: (Long) -> Unit,
    onViewOverview: (() -> Unit)? = null,
    onViewHistory: (() -> Unit)? = null,
    onViewCalendar: (() -> Unit)? = null,
    day: LocalDate? = null,
    onBack: (() -> Unit)? = null,
    onTools: (() -> Unit)? = null,
) {
    val data = ledgerMonth(model, month)
    val limits by remember(model, month) { model.categoryLimits(month) }.collectAsStateWithLifecycle(emptyList())
    val presentation by model.limitPresentation.collectAsStateWithLifecycle(emptyMap())
    val enabled by model.mascotEnabled.collectAsStateWithLifecycle()
    val startDay by model.financialMonthStart.collectAsStateWithLifecycle()
    key(filterRequest, startDay) {
        TransactionsScreen(
            data?.transactions.orEmpty(), onEdit, onBack = onBack, showMascot = enabled,
            month = month, financialMonthStart = startDay, loading = data == null, expenseSources = data?.expenseSources.orEmpty(),
            onMonthChange = onMonthChange, onViewOverview = onViewOverview,
            onViewHistory = onViewHistory, onViewCalendar = onViewCalendar,
            initialCategory = category, initialExpensesOnly = expensesOnly, initialDay = day,
            categoryIcons = limits.associate { it.name.lowercase() to it.symbol } + presentation.values.mapNotNull {
                val name = it.categoryName
                val icon = it.categoryIcon
                if (name != null && icon != null) name.lowercase() to icon else null
            }.toMap(),
            categoryColors = presentation.values.mapNotNull {
                val name = it.categoryName
                val color = it.color
                if (name != null && color != null) name.lowercase() to color else null
            }.toMap(),
            onDelete = { model.deleteTransaction(it) {} },
            onTools = onTools,
        )
    }
}

@Composable
private fun ledgerMonth(model: FinanceViewModel, month: YearMonth): MonthlyLedger? = key(month) {
    remember(model, month) { model.monthLedger(month) }
        .collectAsStateWithLifecycle(initialValue = null).value
}

private data class PlanningMonth(
    val summary: MonthlySummary,
    val transactions: List<TransactionEntity>,
    val limits: List<CategoryLimit>,
    val commitments: List<FixedCommitment>,
    val statementDetails: List<TransactionEntity>,
    val homeLimitUsage: List<Pair<CategoryLimit, Long>>,
    val cardInvoicesOutstandingCents: Long,
)

@Composable
private fun planningMonth(model: FinanceViewModel, month: YearMonth): PlanningMonth? = key(month) {
    remember(model, month) {
        combine(model.monthLedger(month), model.categoryLimits(month), model.commitments(month)) { ledger, limits, commitments ->
            PlanningMonth(ledger.summary, ledger.transactions, limits, commitments, ledger.statementDetails,
                ledger.homeLimitUsage, ledger.cardInvoicesOutstandingCents)
        }
    }.collectAsStateWithLifecycle(initialValue = null).value
}

private data class LoadedTransaction(val transactions: List<TransactionEntity>)

@Composable
private fun EditorRoute(
    model: FinanceViewModel, id: Long, initialType: TransactionType, close: () -> Unit,
    suggestionsEnabled: Boolean, initialCardId: String?, onFrequentSaved: (Long) -> Unit,
) {
    val state by model.editorState.collectAsStateWithLifecycle()
    val group = if (id == 0L) {
        emptyList()
    } else {
        val lookup = remember(model, id) { model.observeTransaction(id).map(::LoadedTransaction) }
        val result by lookup.collectAsStateWithLifecycle(initialValue = null)
        if (result == null) {
            Loading()
            return
        }
        result?.transactions?.takeIf { it.isNotEmpty() } ?: run {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Button(onClick = close) { Text("Lançamento indisponível · Voltar") }
            }
            return
        }
    }

    val transaction = group.firstOrNull()?.let { first ->
        first.copy(id = id, amountCents = group.sumOf { it.amountCents })
    }
    val haptic = LocalHapticFeedback.current
    val categories by model.plannedCategories.collectAsStateWithLifecycle()
    val cards by model.cards.state.collectAsStateWithLifecycle(initialValue = CardSnapshot())
    val suggestions = if (suggestionsEnabled && id == 0L) model.suggestions.collectAsStateWithLifecycle().value else null
    TransactionEditorScreen(
        suggestions = suggestions,
        onFrequent = { model.addFrequent(it) { inserted -> close(); onFrequentSaved(inserted) } },
        cards = if (id == 0L) cards.cards else emptyList(),
        invoiceSnapshot = cards,
        onSaveCard = { card, cents, count, date, description, category ->
            model.saveCardPurchase(card, cents, count, date, description, category, close)
        },
        installmentCount = group.size.coerceAtLeast(1),
        savedCategories = categories,
        transaction = transaction,
        initialType = initialType,
        initialCardId = initialCardId,
        onSave = { cents, description, type, date, category, due, installments ->
            model.saveTransaction(
                TransactionEntity(cents, description, type, date.toEpochDay(), category, id),
                due, installments, { haptic.performHapticFeedback(HapticFeedbackType.LongPress); close() },
            )
        },
        onDelete = if (transaction == null) null else ({ model.deleteTransaction(id, close) }),
        onCancel = close,
        saving = state.saving,
        error = state.error,
    )
}

@Composable
private fun Loading() {
    br.com.contasalfa.feature.ReferenceLoading(Modifier.padding(AlfaTokens.ScreenPadding))
}
