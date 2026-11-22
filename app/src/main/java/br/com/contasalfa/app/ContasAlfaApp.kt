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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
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
    HOME("home", "Início", Icons.Default.Home),
    TRANSACTIONS("transactions", "Lançamentos", Icons.Default.List),
    HISTORY("history", "Histórico", Icons.Default.DateRange),
    LISTS("lists", "Listas", Icons.Default.Star),
    PLANNING("planning", "Planejar", Icons.Default.DateRange),
    SETTINGS("settings", "Ajustes", Icons.Default.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContasAlfaApp(model: FinanceViewModel = viewModel()) {
    val nav = rememberNavController()
    val currentEntry by nav.currentBackStackEntryAsState()
    val route = currentEntry?.destination?.route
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

    fun openEditor(id: Long = 0L, type: TransactionType = TransactionType.EXPENSE) {
        model.clearEditorError()
        editorType = type
        editorId = id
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
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    shape = AlfaTokens.Pill,
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 5.dp,
                ) {
                    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        val slots = listOf(Destination.HOME, Destination.TRANSACTIONS,
                            null, Destination.PLANNING, Destination.LISTS)
                        slots.forEach { destination ->
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                if (destination == null) {
                                    FilledIconButton(onClick = { openEditor() }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Default.Add, "Novo lançamento")
                                    }
                                } else {
                                    val selected = route == destination.route ||
                                        destination == Destination.TRANSACTIONS && route == Destination.HISTORY.route
                                    val color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    val highlight by animateColorAsState(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else androidx.compose.ui.graphics.Color.Transparent,
                                        tween(160), label = "Aba ativa",
                                    )
                                    Column(
                                        Modifier.fillMaxWidth().height(56.dp).clip(AlfaTokens.Pill).background(highlight)
                                            .semantics { this.selected = selected }
                                            .clickable(role = Role.Tab) {
                                                viewingHistory = false
                                                if (route != destination.route) select(destination)
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(destination.icon, null, Modifier.size(21.dp), tint = color)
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
        NavHost(
            nav, Destination.HOME.route, Modifier.padding(padding),
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
        ) {
            composable(Destination.HOME.route) {
                val month by model.currentMonth.collectAsStateWithLifecycle()
                val summary by model.summary.collectAsStateWithLifecycle()
                val budget = summary?.takeIf { it.month == month }
                if (budget == null) {
                    Loading()
                } else {
                    val transactions by model.transactions.collectAsStateWithLifecycle()
                    val enabled by model.mascotEnabled.collectAsStateWithLifecycle()
                    HomeScreen(
                        summary = budget,
                        month = month,
                        onBudget = { select(Destination.PLANNING) },
                        onSettings = { select(Destination.SETTINGS) },
                        recent = transactions.take(4),
                        onViewTransactions = { viewingHistory = false; select(Destination.TRANSACTIONS) },
                        onEditTransaction = { openEditor(it) },
                        onAddExpense = { openEditor() },
                        onAddIncome = { openEditor(type = TransactionType.INCOME) },
                        showMascot = enabled,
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
                    onHistory = { select(Destination.HISTORY) },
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
                        onSaveStatement = { expected, paid -> model.saveStatement(month, expected, paid) },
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
                val month by model.currentMonth.collectAsStateWithLifecycle()
                val summary by model.summary.collectAsStateWithLifecycle()
                val settingsState by model.settingsState.collectAsStateWithLifecycle()
                val budget = summary?.takeIf { it.month == month }
                if (budget == null) {
                    Loading()
                } else {
                    PlanningScreen(
                        month, budget.limitCents,
                        { model.saveBudget(month, it) },
                        saving = settingsState.saving, error = settingsState.error,
                        spentCents = budget.spentCents,
                        savingsTarget = budget.savingsTargetCents,
                        savedCents = budget.savedCents,
                        onSaveSavings = { target, saved -> model.saveSavings(month, target, saved) },
                    )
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
    val categories by model.categories.collectAsStateWithLifecycle()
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
