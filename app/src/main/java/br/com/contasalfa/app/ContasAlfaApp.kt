package br.com.contasalfa.app

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import br.com.contasalfa.feature.PlanningScreen
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.filled.Star
import br.com.contasalfa.feature.ShoppingScreen
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Surface
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination

import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.feature.HistoryScreen
import br.com.contasalfa.feature.HomeScreen
import br.com.contasalfa.feature.SettingsScreen
import br.com.contasalfa.feature.TransactionEditorScreen
import br.com.contasalfa.feature.TransactionsScreen

import kotlinx.coroutines.flow.map

private enum class Destination(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Início", Icons.Outlined.Home),
    TRANSACTIONS("transactions", "Lançamentos", Icons.Outlined.List),
    HISTORY("history", "Histórico", Icons.Outlined.DateRange),
    LISTS("lists", "Listas", Icons.Default.Star),
    PLANNING("planning", "Planejar", Icons.Outlined.DateRange),
    SETTINGS("settings", "Ajustes", Icons.Outlined.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContasAlfaApp(model: FinanceViewModel = viewModel()) {
    val nav = rememberNavController()
    val currentEntry by nav.currentBackStackEntryAsState()
    val route = currentEntry?.destination?.route
    val currentMonth by model.currentMonth.collectAsStateWithLifecycle()
    var selectedMonth by rememberSaveable { mutableStateOf<String?>(null) }
    val overviewMonth = selectedMonth?.let(java.time.YearMonth::parse) ?: currentMonth
    val changeMonth: (java.time.YearMonth) -> Unit = { selectedMonth = it.toString() }
    val overviewSummary by remember(model, overviewMonth) { model.monthSummary(overviewMonth) }
        .collectAsStateWithLifecycle(initialValue = null)
    val overviewTransactions by remember(model, overviewMonth) { model.monthTransactions(overviewMonth) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val limits by remember(model, overviewMonth) { model.categoryLimits(overviewMonth) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val commitments by remember(model, overviewMonth) { model.commitments(overviewMonth) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var planningLimits by rememberSaveable { mutableStateOf(false) }
    var viewingHistory by rememberSaveable { mutableStateOf(false) }
    var editorId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editorType by rememberSaveable { mutableStateOf(TransactionType.EXPENSE) }

    fun select(destination: Destination) {
        nav.navigate(destination.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openPlanning(limits: Boolean) {
        planningLimits = limits
        select(Destination.PLANNING)
    }

    fun openEditor(id: Long = 0L, type: TransactionType = TransactionType.EXPENSE) {
        model.clearEditorError()
        editorType = type
        editorId = id
    }

    val createFixed: (String, Long, Boolean) -> Unit = { name, cents, income ->
        model.addCommitment(overviewMonth, name, cents, income)
    }
    val setFixedPaid: (String, Boolean) -> Unit = { id, paid ->
        model.setCommitmentPaid(overviewMonth, id, paid)
    }
    val feedback = remember { SnackbarHostState() }
    val editorFeedback by model.editorState.collectAsStateWithLifecycle()
    LaunchedEffect(editorId, editorFeedback.error) {
        if (editorId == null) editorFeedback.error?.let { message ->
            feedback.showSnackbar(message)
            model.clearEditorError()
        }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(feedback) },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (route != Destination.SETTINGS.route) {
                Surface(
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                        .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp),
                    shape = AlfaTokens.Pill,
                    color = if (LocalAlfaDark.current) MaterialTheme.colorScheme.surface.copy(alpha = .95f) else Color.White.copy(alpha = .96f),
                    shadowElevation = if (LocalAlfaDark.current) 8.dp else 16.dp,
                ) {
                    Row(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        val slots = listOf(Destination.HOME, Destination.TRANSACTIONS,
                            null, Destination.HISTORY, Destination.PLANNING)
                        slots.forEach { destination ->
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                if (destination == null) {
                                    FilledIconButton(onClick = { openEditor() }, modifier = Modifier.offset(y = (-2).dp).size(46.dp).shadow(5.dp, AlfaTokens.Pill),
                                        colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
                                            containerColor = MaterialTheme.colorScheme.onSurface,
                                            contentColor = MaterialTheme.colorScheme.surface,
                                        )) {
                                        Icon(Icons.Default.Add, "Novo lançamento")
                                    }
                                } else {
                                    val selected = route == destination.route ||
                                        destination == Destination.TRANSACTIONS && route == Destination.LISTS.route
                                    val color = if (selected) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    val highlight by animateColorAsState(
                                        if (selected) MaterialTheme.colorScheme.secondaryContainer
                                        else androidx.compose.ui.graphics.Color.Transparent,
                                        tween(160), label = "Aba ativa",
                                    )
                                    Column(
                                        Modifier.fillMaxWidth().height(48.dp).clip(AlfaTokens.Pill).background(highlight)
                                            .semantics { this.selected = selected }
                                            .clickable(role = Role.Tab) {
                                                viewingHistory = false
                                                if (destination == Destination.PLANNING) planningLimits = false
                                                if (route != destination.route) select(destination)
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        NavigationIcon(destination, color)
                                        Text(if (destination == Destination.TRANSACTIONS) "Extrato" else destination.label,
                                            maxLines = 1, color = color,
                                            style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        CompositionLocalProvider(LocalBottomBarClearance provides padding.calculateBottomPadding()) {
            NavHost(
                nav, Destination.HOME.route, Modifier.padding(top = padding.calculateTopPadding()),
                enterTransition = { fadeIn(tween(135)) },
                exitTransition = { fadeOut(tween(85)) },
            ) {
                composable(Destination.HOME.route) {
                    val budget = overviewSummary?.takeIf { it.month == overviewMonth }
                    if (budget == null) {
                        Loading()
                    } else {
                        val enabled by model.mascotEnabled.collectAsStateWithLifecycle()
                        val planningState by model.settingsState.collectAsStateWithLifecycle()
                        HomeScreen(
                            summary = budget,
                            month = overviewMonth,
                            onBudget = { openPlanning(limits = false) },
                            onAdjustLimits = { openPlanning(limits = true) },
                            onSaveLimit = { change, done -> model.saveCategoryLimits(overviewMonth, listOf(change), done) },
                            planningBusy = planningState.saving,
                            planningError = planningState.error,
                            onSettings = { select(Destination.SETTINGS) },
                            recent = overviewTransactions,
                            onViewTransactions = {
                                model.selectHistoryMonth(overviewMonth)
                                viewingHistory = overviewMonth != currentMonth
                                select(Destination.TRANSACTIONS)
                            },
                            onEditTransaction = { openEditor(it) },
                            onAddExpense = { openEditor() },
                            onAddIncome = { openEditor(type = TransactionType.INCOME) },
                            showMascot = enabled,
                            limits = limits,
                            fixed = commitments,
                            onMonth = changeMonth,
                            onFixedPaid = setFixedPaid,
                            onCreateFixed = createFixed,
                            onCreditPaid = { model.setStatementPaid(overviewMonth, it) },
                            onStatement = {
                                model.selectHistoryMonth(overviewMonth)
                                select(Destination.HISTORY)
                            },
                        )
                    }
                }

                composable(Destination.TRANSACTIONS.route) {
                    val transactions by (if (viewingHistory) model.historyTransactions else model.transactions)
                        .collectAsStateWithLifecycle()
                    val enabled by model.mascotEnabled.collectAsStateWithLifecycle()
                    val month by (if (viewingHistory) model.historyMonth else model.currentMonth)
                        .collectAsStateWithLifecycle()
                    val summary by (if (viewingHistory) model.historySummary else model.summary)
                        .collectAsStateWithLifecycle()
                    TransactionsScreen(transactions, { openEditor(it) }, showMascot = enabled,
                        summary = summary?.takeIf { it.month == month },
                        onLists = { select(Destination.LISTS) },
                        onDelete = { model.deleteTransaction(it) {} })
                }

                composable(Destination.HISTORY.route) {
                    val month by model.historyMonth.collectAsStateWithLifecycle()
                    val summary by model.historySummary.collectAsStateWithLifecycle()
                    val transactions by model.historyTransactions.collectAsStateWithLifecycle()
                    val recent by model.recentMonths.collectAsStateWithLifecycle()
                    val history = summary?.takeIf { it.month == month }
                    if (history == null) {
                        Loading()
                    } else {
                        val statementState by model.settingsState.collectAsStateWithLifecycle()
                        HistoryScreen(
                            month, model::selectHistoryMonth, history, transactions,
                            recentMonths = recent, onViewTransactions = { viewingHistory = true; select(Destination.TRANSACTIONS) },
                            onSaveStatement = { expected, recurring -> model.saveStatement(month, expected, recurring) },
                            onStatementPaid = { model.setStatementPaid(month, it) },
                            statementSaving = statementState.saving, statementError = statementState.error,
                        )
                    }
                }

                composable(Destination.LISTS.route) {
                    val summary by model.summary.collectAsStateWithLifecycle()
                    ShoppingScreen(model.shopping, summary?.availableCents)
                }

                composable(Destination.SETTINGS.route) {
                    val enabled by model.mascotEnabled.collectAsStateWithLifecycle()
                    val light by model.lightTheme.collectAsStateWithLifecycle()
                    val state by model.settingsState.collectAsStateWithLifecycle()
                    SettingsScreen(enabled, model::setMascotEnabled, light, model::setLightTheme, state.error)
                }

                composable(Destination.PLANNING.route) {
                    val state by model.settingsState.collectAsStateWithLifecycle()
                    val categories by model.categories.collectAsStateWithLifecycle()
                    val budget = overviewSummary?.takeIf { it.month == overviewMonth }
                    if (budget == null) {
                        Loading()
                    } else {
                        PlanningScreen(
                            budget, limits, overviewTransactions, commitments, categories, changeMonth,
                            onSaveLimit = { change, done -> model.saveCategoryLimits(overviewMonth, listOf(change), done) },
                            showLimits = planningLimits,
                            onStatementPaid = { model.setStatementPaid(overviewMonth, it) },
                            onSaveSavings = { target, saved -> model.saveSavings(overviewMonth, target, saved) },
                            onFixedPaid = setFixedPaid, onCreateFixed = createFixed,
                            onEndFixed = { model.endCommitment(overviewMonth, it) },
                            saving = state.saving, error = state.error,
                        )
                    }
                }
            }
        }
    }
    editorId?.let { id ->
        val state by model.editorState.collectAsStateWithLifecycle()
        val close = { editorId = null }
        ModalBottomSheet(
            onDismissRequest = { if (!state.saving) close() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = AlfaTokens.Sheet,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            EditorRoute(model, id, editorType, close)
        }
    }
}

@Composable
private fun NavigationIcon(destination: Destination, tint: Color) {
    val iconSize = Modifier.size(21.dp)
    when (destination) {
        Destination.HISTORY -> Canvas(iconSize) {
            val stroke = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round)
            val inset = 2.dp.toPx()
            for ((index, height) in listOf(.38f, .62f, .82f).withIndex()) {
                val x = size.width * (.22f + index * .28f)
                drawLine(tint, Offset(x, size.height - inset), Offset(x, size.height * (1f - height)),
                    strokeWidth = stroke.width, cap = stroke.cap)
            }
        }
        Destination.PLANNING -> {
            val backdrop = MaterialTheme.colorScheme.surface
            Canvas(iconSize) {
                val stroke = 1.7.dp.toPx()
                for ((index, position) in listOf(.35f, .68f, .46f).withIndex()) {
                    val y = size.height * (.2f + index * .3f)
                    drawLine(tint, Offset(size.width * .12f, y), Offset(size.width * .88f, y),
                        stroke, StrokeCap.Round)
                    val center = Offset(size.width * position, y)
                    drawCircle(backdrop, radius = 2.6.dp.toPx(), center = center)
                    drawCircle(tint, radius = 2.6.dp.toPx(), center = center, style = Stroke(stroke))
                }
            }
        }
        else -> Icon(destination.icon, null, iconSize, tint = tint)
    }
}

private data class LoadedTransaction(val transactions: List<TransactionEntity>)

@Composable
private fun EditorRoute(model: FinanceViewModel, id: Long, initialType: TransactionType, close: () -> Unit) {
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
    TransactionEditorScreen(
        installmentCount = group.size.coerceAtLeast(1),
        savedCategories = categories,
        transaction = transaction,
        initialType = initialType,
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
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}
