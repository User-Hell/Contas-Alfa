package br.com.contasalfa.feature

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import br.com.contasalfa.finance.writeTransactionCsv
import br.com.contasalfa.finance.matchesSearch
import br.com.contasalfa.finance.parseMoney
import br.com.contasalfa.finance.transactionSearchKey
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import br.com.contasalfa.mascot.MascotAvatar
import br.com.contasalfa.mascot.MascotExpression
import br.com.contasalfa.mascot.MascotPresentation
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import br.com.contasalfa.app.AlfaTokens
import br.com.contasalfa.app.incomeAccent
import br.com.contasalfa.app.LocalBottomBarClearance
import java.time.format.DateTimeFormatter
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.isManagedPayment
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.formatMoney
import java.time.LocalDate

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TransactionsScreen(
    transactions: List<TransactionEntity>,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
    showMascot: Boolean = true,
    summary: MonthlySummary? = null,
    month: YearMonth = summary?.month ?: YearMonth.now(),
    loading: Boolean = false,
    onMonthChange: ((YearMonth) -> Unit)? = null,
    onViewOverview: (() -> Unit)? = null,
    onViewHistory: (() -> Unit)? = null,
    onViewCalendar: (() -> Unit)? = null,
    initialCategory: String? = null,
    initialExpensesOnly: Boolean = false,
    initialDay: LocalDate? = null,
    onDelete: ((Long) -> Unit)? = null,
    pendingFixed: List<FixedCommitment> = emptyList(),
    onPayFixed: ((String) -> Unit)? = null,
    paymentError: String? = null,
) {
    var type by rememberSaveable {
        mutableStateOf(if (initialExpensesOnly) TransactionType.EXPENSE else null)
    }
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    var dateFilter by rememberSaveable { mutableStateOf(initialDay?.toString()) }
    val byType = remember(transactions, type) { transactions.filter { type == null || it.type == type } }
    val categories = remember(byType, pendingFixed, type) {
        val recorded = byType.map { it.category }.filter { it != "Sem categoria" }
        (recorded + if (pendingFixed.isNotEmpty() && type != TransactionType.INCOME) listOf("Fixos") else emptyList())
            .distinct().sorted()
    }
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    val activeCategory = category
    val today = LocalDate.now()
    val budget = remember(summary, transactions, month, today) {
        val inputs = summary ?: MonthlySummary(
            month,
            transactions.sumOf { if (it.type == TransactionType.EXPENSE) it.amountCents else 0L },
            transactions.sumOf { if (it.type == TransactionType.INCOME) it.amountCents else 0L },
            null,
        )
        calculateMonthlyBudget(inputs, today)
    }
    val filteredDate = dateFilter?.let(LocalDate::parse)?.takeIf { YearMonth.from(it) == month }
    val query = remember(search) { transactionSearchKey(search) }
    val exactAmount = remember(search) { parseMoney(search) }
    val groups = remember(byType, activeCategory, filteredDate, query, exactAmount) {
        byType.asSequence()
            .filter { filteredDate == null || it.dateEpochDay == filteredDate.toEpochDay() }
            .filter { activeCategory == null || it.category == activeCategory }
            .filter { it.matchesSearch(query, exactAmount) }
            .groupBy { it.dateEpochDay }
    }
    val visible = remember(groups) { groups.values.flatten() }
    val visiblePending = if (filteredDate == null && type != TransactionType.INCOME &&
        (activeCategory == null || activeCategory == "Fixos")
    ) {
        pendingFixed.filter {
            transactionSearchKey(it.name).contains(query) ||
                transactionSearchKey("Fixos pendentes").contains(query) ||
                it.cents == exactAmount
        }
    } else emptyList()
    val resolver = LocalContext.current.contentResolver
    val exportScope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var exporting by remember { mutableStateOf(false) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        exporting = false
        if (uri != null) {
            exporting = true
            exportScope.launch {
                val message = try {
                    withContext(Dispatchers.IO) {
                        checkNotNull(resolver.openOutputStream(uri)).bufferedWriter(Charsets.UTF_8).use {
                            writeTransactionCsv(it, visible)
                        }
                    }
                    "Extrato exportado."
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    "Não foi possível exportar o extrato."
                } finally {
                    exporting = false
                }
                snackbar.showSnackbar(message)
            }
        }
    }
    Box(modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("ledger-list"),
        contentPadding = PaddingValues(
            start = AlfaTokens.ScreenPadding, end = AlfaTokens.ScreenPadding,
            top = AlfaTokens.ScreenPadding, bottom = AlfaTokens.ScreenPadding + LocalBottomBarClearance.current,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Lançamentos", Modifier.weight(1f), style = AlfaTokens.Title)
                AssistChip(
                    onClick = { export.launch("arcanum-extrato-${filteredDate ?: month}.csv") },
                    enabled = visible.isNotEmpty() && !exporting,
                    label = { Text("Exportar") },
                    leadingIcon = { Icon(Icons.Outlined.Share, null, Modifier.size(16.dp)) },
                )
            }
        }
        if (onMonthChange != null || onViewOverview != null || onViewHistory != null || onViewCalendar != null) item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onMonthChange != null) MonthPill(month) {
                    dateFilter = null
                    onMonthChange(it)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onViewOverview != null) AssistChip(onClick = onViewOverview, label = { Text("Análises do mês") })
                    if (onViewHistory != null) AssistChip(onClick = onViewHistory, label = { Text("Histórico e fatura") })
                    if (onViewCalendar != null) AssistChip(onClick = onViewCalendar, label = { Text("Calendário") })
                }
            }
        }
        if (filteredDate != null) item {
            FilterChip(
                selected = true, onClick = { dateFilter = null },
                label = { Text("Dia ${filteredDate.format(transactionDateFormat)} ×") },
            )
        }
        if (loading) {
            item {
                Box(Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            return@LazyColumn
        }
        item {
            LedgerBalance(budget.spareCents, summary?.incomeCents ?: budget.incomeCents, budget.realizedSpendingCents)
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Buscar lançamentos") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = if (search.isNotEmpty()) {
                    { IconButton(onClick = { search = "" }) { Icon(Icons.Default.Close, "Limpar busca") } }
                } else null,
                modifier = Modifier.fillMaxWidth().testTag("ledger-search"),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
            )
        }
        item {
        val filters = listOf(null, TransactionType.INCOME, TransactionType.EXPENSE)
        AlfaSegments(listOf("Todos", "Entradas", "Saídas"), filters.indexOf(type)) {
            type = filters[it]
            category = null
        }
        }
        if (categories.isNotEmpty() || activeCategory != null) item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (activeCategory != null) {
                    FilterChip(selected = true, onClick = { category = null },
                        label = { Text("$activeCategory ×") })
                }
                categories.filterNot { it == activeCategory }.forEach { name ->
                    CategoryTag(name, name == activeCategory) {
                        category = if (name == activeCategory) null else name
                    }
                }
            }
        }
        paymentError?.let { message ->
            item(key = "fixed-error") { Text(message, color = MaterialTheme.colorScheme.error) }
        }
        if (visiblePending.isNotEmpty()) {
            item(key = "pending-heading") {
                Text("Fixos pendentes", Modifier.padding(top = 7.dp, start = 4.dp),
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
            items(visiblePending, key = { "pending-${it.id}" }) { fixed ->
                FixedPaymentRow(fixed.name, "− ${formatMoney(fixed.cents)}", false, onPayFixed != null,
                    onPaid = { if (it) onPayFixed?.invoke(fixed.id) })
            }
        }
        groups.forEach { (day, entries) ->
            val date = LocalDate.ofEpochDay(day)
            val label = when (date) {
                today -> "Hoje"
                today.minusDays(1) -> "Ontem"
                else -> date.format(DateTimeFormatter.ofPattern("d MMM", brazil))
            }
            item(key = "day-$day") {
                Row(
                    Modifier.fillMaxWidth().padding(top = 7.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        if (entries.size == 1) "1 lançamento" else "${entries.size} lançamentos",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(entries, key = { it.id }) { entry ->
                TransactionList(listOf(entry), onEdit, showDate = false,
                    requestDelete = onDelete?.let { { id -> deleting = id } })
            }
        }
        if (groups.isEmpty() && visiblePending.isEmpty()) item {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showMascot) {
                    MascotAvatar(MascotPresentation(MascotExpression.CONFIDENT, ""), Modifier.size(72.dp))
                }
                val filtering = type != null || activeCategory != null || filteredDate != null || query.isNotEmpty()
                Text(if (transactions.isEmpty() && !filtering) "Nenhum lançamento neste mês" else "Nada com esses filtros",
                    style = MaterialTheme.typography.titleMedium)
                if (transactions.isEmpty()) Text(
                    if (showMascot) "Gojo: quando gastar, lança no +. Eu tô de olho." else "Use o + para começar.",
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (filtering) TextButton(onClick = {
                    search = ""
                    category = null
                    dateFilter = null
                    type = null
                }) { Text("Limpar filtros") }
            }
        }
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter)
        .padding(bottom = LocalBottomBarClearance.current))
    }
    deleting?.let { id ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Excluir lançamento?") },
            text = { Text("Se for parcelado, todas as parcelas serão removidas.") },
            confirmButton = { TextButton(onClick = { deleting = null; onDelete?.invoke(id) }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun LedgerBalance(spare: Long, income: Long, expenses: Long) {
    val colors = MaterialTheme.colorScheme
    val positive = incomeAccent()
    val accent = if (spare < 0) colors.error else colors.primary
    val scale = maxOf(income, expenses, 1L).toFloat()
    ArcanumPanel(accent) {
        Text("Saldo do mês", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        Text(formatMoney(spare), style = AlfaTokens.Title,
            color = if (spare < 0) colors.error else colors.onSurface)
        Text("Inclui os compromissos pendentes", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LedgerMetric("Entradas recebidas", income, scale, positive, Modifier.weight(1f))
            LedgerMetric("Saídas realizadas", expenses, scale, colors.error, Modifier.weight(1f))
        }
    }
}

@Composable
private fun LedgerMetric(label: String, amount: Long, scale: Float, tint: Color, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Text(formatMoney(amount), style = MaterialTheme.typography.titleSmall, color = tint)
        LinearProgressIndicator(
            progress = { amount / scale },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(AlfaTokens.Pill),
            color = tint, trackColor = colors.outlineVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransactionList(
    transactions: List<TransactionEntity>,
    onEdit: ((Long) -> Unit)? = null,
    showDate: Boolean = true,
    requestDelete: ((Long) -> Unit)? = null,
) {
    if (transactions.isEmpty()) {
        Text("Nenhum lançamento encontrado.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    transactions.forEachIndexed { index, transaction ->
        val income = transaction.type == TransactionType.INCOME
        val sign = if (income) "+" else "−"
        val colors = MaterialTheme.colorScheme
        val tint = when {
            income -> incomeAccent()
            transaction.isManagedPayment -> colors.primary
            else -> colors.error
        }
        val card = if (showDate) Modifier else Modifier.clip(AlfaTokens.Card)
            .border(1.dp, colors.outlineVariant, AlfaTokens.Card)
        val deleteEntry = requestDelete?.takeUnless { transaction.isManagedPayment }
        val action = if (onEdit != null && !transaction.isManagedPayment) {
            Modifier.clickable(onClickLabel = "Editar lançamento") { onEdit(transaction.id) }
        } else Modifier
        val row: @Composable () -> Unit = {
        var menuOpen by rememberSaveable(transaction.id) { mutableStateOf(false) }
        Row(
            modifier = Modifier.fillMaxWidth().then(card).background(colors.surface)
                .then(action).padding(start = if (showDate) 0.dp else 11.dp, end = 5.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(38.dp).background(lerp(colors.surface, tint, .15f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (transaction.isManagedPayment) Icon(Icons.Default.Check, null, Modifier.size(17.dp), tint = tint)
                else Text(sign, style = MaterialTheme.typography.titleMedium, color = tint)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(transaction.description.ifBlank {
                    transaction.category.takeUnless { it == "Sem categoria" }.orEmpty()
                        .ifBlank { if (income) "Entrada" else "Gasto" }
                }, style = MaterialTheme.typography.titleSmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (transaction.category != "Sem categoria" && transaction.description.isNotBlank()) CategoryTag(transaction.category)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "$sign ${formatMoney(transaction.amountCents)}",
                    color = if (income) tint else colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                )
                if (showDate) Text(LocalDate.ofEpochDay(transaction.dateEpochDay).format(transactionDateFormat),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (deleteEntry != null) {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Opções do lançamento")
                    }
                    if (menuOpen) AlertDialog(
                        onDismissRequest = { menuOpen = false },
                        title = { Text("Opções do lançamento") },
                        confirmButton = {
                            if (onEdit != null) TextButton(onClick = {
                                menuOpen = false
                                onEdit(transaction.id)
                            }) { Text("Editar") }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                menuOpen = false
                                deleteEntry(transaction.id)
                            }) { Text("Excluir") }
                        },
                    )
                }
            }
        }
        }
        if (deleteEntry == null) {
            row()
        } else {
            androidx.compose.runtime.key(transaction.id) {
                val swipeState = rememberSwipeToDismissBoxState(confirmValueChange = { target ->
                    if (target == SwipeToDismissBoxValue.EndToStart) deleteEntry(transaction.id)
                    false
                })
                SwipeToDismissBox(
                    state = swipeState, enableDismissFromStartToEnd = false,
                    modifier = Modifier.clip(AlfaTokens.Card),
                    backgroundContent = {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer)
                            .padding(end = 16.dp), contentAlignment = Alignment.CenterEnd) {
                            Text("Excluir", color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    },
                ) { row() }
            }
        }
        if (index < transactions.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
