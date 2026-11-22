package br.com.contasalfa.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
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
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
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
    SETTINGS("settings", "Ajustes", Icons.Default.Settings),
}

@Composable
fun ContasAlfaApp(model: FinanceViewModel = viewModel()) {
    val nav = rememberNavController()
    val currentEntry by nav.currentBackStackEntryAsState()
    val route = currentEntry?.destination?.route

    fun select(destination: Destination) {
        nav.navigate(destination.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openEditor(id: Long = 0L, type: TransactionType = TransactionType.EXPENSE) {
        model.clearEditorError()
        nav.navigate("editor/$id?income=${type == TransactionType.INCOME}") { launchSingleTop = true }
    }

    Scaffold(
        floatingActionButton = {
            if (route == Destination.TRANSACTIONS.route) {
                FloatingActionButton(onClick = { openEditor() }) {
                    Icon(Icons.Default.Add, contentDescription = "Novo lançamento")
                }
            }
        },
        bottomBar = {
            if (Destination.entries.any { it.route == route }) {
                NavigationBar {
                    Destination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = route == destination.route,
                            onClick = { select(destination) },
                            icon = { Icon(destination.icon, contentDescription = null) },
                            label = { Text(destination.label, maxLines = 1) },
                        )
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
                    val presentation by model.mascotPresentation.collectAsStateWithLifecycle()
                    HomeScreen(
                        summary = budget,
                        month = month,
                        onBudget = { select(Destination.SETTINGS) },
                        recent = transactions.take(4),
                        onViewTransactions = { select(Destination.TRANSACTIONS) },
                        onEditTransaction = { openEditor(it) },
                        onAddExpense = { openEditor() },
                        onAddIncome = { openEditor(type = TransactionType.INCOME) },
                        mascot = presentation.takeIf { enabled },
                    )
                }
            }

            composable(Destination.TRANSACTIONS.route) {
                val transactions by model.transactions.collectAsStateWithLifecycle()
                TransactionsScreen(transactions, { openEditor(it) })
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
                    HistoryScreen(month, model::selectHistoryMonth, history, transactions, recentMonths = recent, onEdit = { openEditor(it) })
                }
            }

            composable(Destination.SETTINGS.route) {
                val month by model.currentMonth.collectAsStateWithLifecycle()
                val summary by model.summary.collectAsStateWithLifecycle()
                val enabled by model.mascotEnabled.collectAsStateWithLifecycle()
                val settingsState by model.settingsState.collectAsStateWithLifecycle()
                val budget = summary?.takeIf { it.month == month }
                if (budget == null) {
                    Loading()
                } else {
                    SettingsScreen(
                        month, budget.limitCents, enabled, model::setMascotEnabled,
                        { model.saveBudget(month, it) },
                        saving = settingsState.saving, error = settingsState.error,
                    )
                }
            }

            composable(
                "editor/{id}?income={income}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("income") { type = NavType.BoolType; defaultValue = false },
                ),
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                val close = { if (nav.currentBackStackEntry == entry) nav.popBackStack(); Unit }
                val type = if (entry.arguments?.getBoolean("income") == true) {
                    TransactionType.INCOME
                } else TransactionType.EXPENSE
                EditorRoute(model, id, type, close)
            }
        }
    }
}

private data class LoadedTransaction(val transaction: TransactionEntity?)

@Composable
private fun EditorRoute(model: FinanceViewModel, id: Long, initialType: TransactionType, close: () -> Unit) {
    val state by model.editorState.collectAsStateWithLifecycle()
    BackHandler(enabled = state.saving) {}
    val transaction = if (id == 0L) {
        null
    } else {
        val lookup = remember(model, id) { model.observeTransaction(id).map(::LoadedTransaction) }
        val result by lookup.collectAsStateWithLifecycle(initialValue = null)
        if (result == null) {
            Loading()
            return
        }
        result?.transaction ?: run {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Button(onClick = close) { Text("Lançamento indisponível · Voltar") }
            }
            return
        }
    }

    val categories by model.categories.collectAsStateWithLifecycle()
    TransactionEditorScreen(
        savedCategories = categories,
        transaction = transaction,
        initialType = initialType,
        onSave = { cents, description, type, date, category ->
            model.saveTransaction(
                TransactionEntity(cents, description, type, date.toEpochDay(), category, id),
                close,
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
