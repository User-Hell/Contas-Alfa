package br.com.contasalfa.feature
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer

import android.net.Uri
import java.io.OutputStream
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.material.icons.filled.Close
import br.com.contasalfa.app.ArcanumLineIcons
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
import androidx.compose.foundation.border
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
import androidx.compose.ui.unit.sp
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.defaultLimitIcon
import br.com.contasalfa.data.LedgerExpenseSource
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.isManagedPayment
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.summaryFromRealizedLedger
import br.com.contasalfa.finance.formatMoney
import java.time.LocalDate

private enum class LedgerFilterType(val label: String, val source: LedgerExpenseSource? = null) {
    ALL("Todos"),
    INCOME("Entradas"),
    EXPENSE("Saídas"),
    FIXED("Fixos", LedgerExpenseSource.FIXED),
    CARD("Cartão", LedgerExpenseSource.CARD),
    INSTALLMENT("Parcelas", LedgerExpenseSource.INSTALLMENT),
    EVERYDAY("Gastos avulsos", LedgerExpenseSource.EVERYDAY),
    SHOPPING("Compras", LedgerExpenseSource.SHOPPING),
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TransactionsScreen(
    transactions: List<TransactionEntity>,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
    showMascot: Boolean = true,
    month: YearMonth = br.com.contasalfa.DemoEnvironment.month(),
    loading: Boolean = false,
    onMonthChange: ((YearMonth) -> Unit)? = null,
    onViewOverview: (() -> Unit)? = null,
    onViewHistory: (() -> Unit)? = null,
    onViewCalendar: (() -> Unit)? = null,
    initialCategory: String? = null,
    initialExpensesOnly: Boolean = false,
    initialDay: LocalDate? = null,
    onDelete: ((Long) -> Unit)? = null,
    onTools: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    expenseSources: Map<Long, LedgerExpenseSource> = emptyMap(),
    financialMonthStart: Int = 1,
    categoryIcons: Map<String, br.com.contasalfa.data.LimitIcon> = emptyMap(),
    categoryColors: Map<String, Int> = emptyMap(),
) {
    var type by rememberSaveable {
        mutableStateOf(if (initialExpensesOnly) LedgerFilterType.EXPENSE else LedgerFilterType.ALL)
    }
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    val period = br.com.contasalfa.finance.FinancialMonth(month, financialMonthStart)
    val dayCount = (period.endExclusive.toEpochDay() - period.start.toEpochDay()).toInt()
    val initialOrdinal = initialDay?.takeIf { it in period }?.let { (it.toEpochDay() - period.start.toEpochDay()).toInt() + 1 }
    var firstDay by rememberSaveable { mutableStateOf(initialOrdinal) }
    var lastDay by rememberSaveable { mutableStateOf(initialOrdinal) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val byType = remember(transactions, type, expenseSources) {
        transactions.filter { entry ->
            when (type) {
                LedgerFilterType.ALL -> true
                LedgerFilterType.INCOME -> entry.type == TransactionType.INCOME
                LedgerFilterType.EXPENSE -> entry.type == TransactionType.EXPENSE
                else -> expenseSources[entry.id] == type.source
            }
        }
    }
    val categories = remember(transactions) { transactions.map { it.category }.filter { it != "Sem categoria" }.distinct().sorted() }
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    val activeCategory = category
    val today = br.com.contasalfa.DemoEnvironment.today()
    val firstDate = firstDay?.takeIf { it in 1..dayCount }?.let { period.start.plusDays(it.toLong() - 1) }
    val lastDate = lastDay?.takeIf { it in 1..dayCount }?.let { period.start.plusDays(it.toLong() - 1) }
    val query = remember(search) { transactionSearchKey(search) }
    val exactAmount = remember(search) { parseMoney(search) }
    val groups = remember(byType, activeCategory, firstDate, lastDate, query, exactAmount) {
        byType.asSequence()
            .filter { (firstDate == null || it.dateEpochDay >= firstDate.toEpochDay()) &&
                (lastDate == null || it.dateEpochDay <= lastDate.toEpochDay()) }
            .filter { activeCategory == null || it.category == activeCategory }
            .filter { it.matchesSearch(query, exactAmount) }
            .groupBy { it.dateEpochDay }
    }
    val visible = remember(groups) { groups.values.flatten() }
    val budget = remember(visible, month, today) {
        calculateMonthlyBudget(summaryFromRealizedLedger(month, visible), today)
    }
    val scope = listOfNotNull(
        type.label.takeUnless { type == LedgerFilterType.ALL },
        activeCategory,
        when {
            firstDate != null && firstDate == lastDate -> firstDate.format(transactionDateFormat)
            firstDate != null && lastDate != null -> "${firstDate.format(transactionDateFormat)} a ${lastDate.format(transactionDateFormat)}"
            firstDate != null -> "Desde ${firstDate.format(transactionDateFormat)}"
            lastDate != null -> "Até ${lastDate.format(transactionDateFormat)}"
            else -> null
        },
        search.trim().takeIf { query.isNotEmpty() }?.let { "Busca: $it" },
    )
    val filtering = scope.isNotEmpty()
    val clearFilters = {
        search = ""
        category = null
        firstDay = null
        lastDay = null
        type = LedgerFilterType.ALL
    }

    val resolver = LocalContext.current.contentResolver
    val exportScope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var exporting by remember { mutableStateOf(false) }
    var exportMenu by rememberSaveable { mutableStateOf(false) }
    fun exportTo(uri: Uri?, write: (OutputStream) -> Unit) {
        if (uri != null) {
            exporting = true
            exportScope.launch {
                val message = try {
                    withContext(Dispatchers.IO) {
                        checkNotNull(resolver.openOutputStream(uri, "wt")).use(write)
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
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        exportTo(uri) { output ->
            val writer = output.bufferedWriter(Charsets.UTF_8)
            writeTransactionCsv(writer, visible)
            writer.flush()
        }
    }
    val exportPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        exportTo(uri) { writeTransactionPdf(it, period, scope, visible, today) }
    }
    val ledgerModules = rememberScreenModules("Busca e opções", "Resultado das movimentações")
    Box(modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("ledger-list"),
        contentPadding = PaddingValues(
            start = AlfaTokens.ScreenPadding, end = AlfaTokens.ScreenPadding,
            top = if (onTools == null) 12.dp else 0.dp, bottom = AlfaTokens.ScreenPadding + LocalBottomBarClearance.current,
        ),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        item {
            if (onTools != null && onMonthChange != null) {
                ledgerModules.Header("Extrato") {
                ReferenceHeader(onBack, onTools) {
                    MonthPill(month, true) { target ->
                        firstDay = null
                        lastDay = null
                        onMonthChange(target)
                    }
                }
                }
            } else {
                if (onBack != null && onMonthChange != null && !loading) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Movimentações detalhadas", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        StatusMark(visible.size.toString())
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    onBack?.let { back ->
                        ArcanumBackButton(onClick = back, modifier = Modifier.testTag("report-ledger-detail"))
                    }
                    if (onMonthChange != null) MonthPill(month, true) { target ->
                        firstDay = null
                        lastDay = null
                        onMonthChange(target)
                    } else Text("Extrato", style = AlfaTokens.Title)
                    onTools?.let { ToolsButton(it) }
                }
            }
        }
        ledgerModules.visible.filter { !loading || it == 0 }.forEach { index ->
            item(key = "ledger-module-$index") {
                ledgerModules.Block(index) {
                    when (index) {
                        0 -> {

                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = search,
                                    onValueChange = { search = it },
                                    placeholder = { Text("Buscar lançamento ou categoria…", style = MaterialTheme.typography.bodySmall, maxLines = 1) },
                                    leadingIcon = { Icon(Icons.Default.Search, "Buscar lançamentos") },
                                    trailingIcon = if (search.isNotEmpty()) {
                                        { IconButton(onClick = { search = "" }) { Icon(Icons.Default.Close, "Limpar busca") } }
                                    } else null,
                                    modifier = Modifier.weight(1f).testTag("ledger-search"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(26.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                )
                                Box {
                                    IconButton(onClick = { exportMenu = true }) {
                                        Icon(Icons.Default.MoreVert, "Opções do extrato")
                                    }
                                    DropdownMenu(expanded = exportMenu, onDismissRequest = { exportMenu = false }) {
                                        onViewOverview?.let { open ->
                                            DropdownMenuItem(text = { Text("Análises do mês") }, onClick = { exportMenu = false; open() })
                                        }
                                        onViewHistory?.let { open ->
                                            DropdownMenuItem(text = { Text("Histórico e fatura") }, onClick = { exportMenu = false; open() })
                                        }
                                        onViewCalendar?.let { open ->
                                            DropdownMenuItem(text = { Text("Calendário") }, onClick = { exportMenu = false; open() })
                                        }
                                        if (!br.com.contasalfa.DemoEnvironment.active) DropdownMenuItem(text = { Text("Exportar CSV") },
                                            enabled = visible.isNotEmpty() && !exporting, onClick = {
                                                exportMenu = false
                                                exportCsv.launch("arcanum-extrato-$month.csv")
                                            })
                                        if (!br.com.contasalfa.DemoEnvironment.active) DropdownMenuItem(text = { Text("Exportar PDF") },
                                            enabled = visible.isNotEmpty() && !exporting, onClick = {
                                                exportMenu = false
                                                exportPdf.launch("arcanum-extrato-$month.pdf")
                                            })
                                    }
                                }
                            }
                        }
                        1 -> {

                            LedgerBalance(
                                budget.realBalanceCents, budget.receivedIncomeCents, budget.cashExpenseCents,
                                month = month, scope = scope.joinToString(" · "),
                            )
                            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                androidx.compose.material3.FilledTonalButton(modifier=Modifier.weight(1f),onClick = { showFilters = true }, shape = AlfaTokens.Card,contentPadding=androidx.compose.foundation.layout.PaddingValues(horizontal=8.dp,vertical=13.dp)) {
                                    val tint = MaterialTheme.colorScheme.primary
                                    Canvas(Modifier.size(18.dp)) {
                                        listOf(.32f, .68f).forEachIndexed { index, fraction ->
                                            val y = size.height * fraction
                                            drawLine(tint, Offset(size.width * .1f, y), Offset(size.width * .9f, y), 1.5.dp.toPx(), StrokeCap.Round)
                                            drawCircle(tint, 2.dp.toPx(), Offset(size.width * if (index == 0) .35f else .65f, y))
                                        }
                                    }
                                    Text("Filtros", Modifier.padding(start = 6.dp))
                                }
                                Button(onClick = { onEdit(0L) },modifier=Modifier.weight(1f),shape=AlfaTokens.Card,contentPadding=androidx.compose.foundation.layout.PaddingValues(horizontal=8.dp,vertical=13.dp)) { Text("+ Lançar") }
                            }
                            if(filtering) ContextAction(onClick=clearFilters,modifier=Modifier.fillMaxWidth().padding(top=8.dp)){Text("Limpar filtros")}
                        }
                    }
                }
            }
        }
        if (loading) {
            item { ReferenceLoading() }
            return@LazyColumn
        }
        groups.forEach { (day, entries) ->
            val date = LocalDate.ofEpochDay(day)
            val label = date.format(DateTimeFormatter.ofPattern("dd MMM", brazil)).removeSuffix(".")
            item(key = "day-$day") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, modifier = Modifier.weight(1f), fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val daily = calculateMonthlyBudget(summaryFromRealizedLedger(month, entries), today).realBalanceCents
                    Text(
                        (if (daily > 0) "+" else "") + formatMoney(daily),
                        fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(entries, key = { it.id }) { entry ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f))
                TransactionList(listOf(entry), onEdit, showDate = false, integrated = true,
                    requestDelete = onDelete?.let { { id -> deleting = id } },
                    categoryIcon = categoryIcons[entry.category.lowercase()],
                    categoryColor = categoryColors[entry.category.lowercase()],
                    sourceLabel = when (expenseSources[entry.id]) {
                        LedgerExpenseSource.EVERYDAY -> "Avulso"
                        else -> LedgerFilterType.entries.firstOrNull { it.source != null && it.source == expenseSources[entry.id] }?.label
                    })
            }
        }
        if (!loading && groups.isEmpty()) item {
            if (transactions.isEmpty()) {
                ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Cash, "Nada lançado em ${monthLabel(month).lowercase()}",
                    "Registre um gasto ou receita para ver o mês aqui.",
                    primaryLabel = "Novo lançamento", onPrimary = { onEdit(0L) })
            } else {
                ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Cash, "Nada com esses filtros",
                    "Amplie o recorte para encontrar seus lançamentos.",
                    secondaryLabel = "Limpar filtros", onSecondary = clearFilters)
            }
        }
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter)
        .padding(bottom = LocalBottomBarClearance.current))
    }
    if (showFilters) {
        LedgerFilterSheet(
            period, type, activeCategory, categories, firstDay, lastDay,
            onDismiss = { showFilters = false },
            onApply = { selectedType, selectedCategory, start, end ->
                type = selectedType
                category = selectedCategory
                firstDay = start
                lastDay = end
                showFilters = false
            },
        )
    }
    deleting?.let { id ->
        val entry = transactions.firstOrNull { it.id == id && !it.isManagedPayment }
        LedgerDeleteDialog(entry, entry?.creditGroup != null,
            dismiss = { deleting = null },
            confirm = { deleting = null; onDelete?.invoke(id) })

    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun LedgerFilterSheet(
    period: br.com.contasalfa.finance.FinancialMonth,
    type: LedgerFilterType,
    category: String?,
    categories: List<String>,
    firstDay: Int?,
    lastDay: Int?,
    onDismiss: () -> Unit,
    onApply: (LedgerFilterType, String?, Int?, Int?) -> Unit,
) = ReferenceTheme(ReferencePalette.VIOLET) {
    var selectedType by rememberSaveable { mutableStateOf(type) }
    var selectedCategory by rememberSaveable { mutableStateOf(category) }
    var start by rememberSaveable { mutableStateOf(firstDay?.toString().orEmpty()) }
    var end by rememberSaveable { mutableStateOf(lastDay?.toString().orEmpty()) }
    val monthDays = 1..(period.endExclusive.toEpochDay() - period.start.toEpochDay()).toInt()
    val startDay = start.toIntOrNull()
    val endDay = end.toIntOrNull()
    val valid = (start.isEmpty() || startDay != null && startDay in monthDays) && (end.isEmpty() || endDay != null && endDay in monthDays) &&
        (startDay == null || endDay == null || startDay <= endDay)

    ArcanumSheet(onDismissRequest = onDismiss, content = {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().heightIn(max = maxHeight).imePadding().navigationBarsPadding()
                .padding(horizontal = AlfaTokens.ScreenPadding)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Filtrar lançamentos", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    androidx.compose.material3.OutlinedButton(contentPadding = PaddingValues(horizontal = 10.dp), onClick = {
                        selectedType = LedgerFilterType.ALL
                        selectedCategory = null
                        start = ""
                        end = ""
                    }) { Text("Limpar") }
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LedgerFilterGroup("Período") {
                        ReadingNote("Dias 1 a ${monthDays.last} da competência, desde ${period.start.format(transactionDateFormat)}")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(start, { start = it }, Modifier.weight(1f), singleLine = true,
                                label = { Text("Dia inicial") },
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                            OutlinedTextField(end, { end = it }, Modifier.weight(1f), singleLine = true,
                                label = { Text("Dia final") },
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                        }
                        if (!valid) ReadingNote("Informe dias válidos em ordem crescente.", warning = true)
                    }
                    LedgerFilterGroup("Tipos") {
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            LedgerFilterType.entries.forEach { option ->
                                androidx.compose.material3.FilterChip(
                                    selected = selectedType == option, onClick = { selectedType = option },
                                    label = { Text(option.label, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }
                    }
                    if (categories.isNotEmpty() || selectedCategory != null) {
                        LedgerFilterGroup("Categoria") {
                            val choices = (categories + listOfNotNull(category)).distinct()
                            androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                choices.forEach { choice ->
                                    androidx.compose.material3.FilterChip(selected = selectedCategory == choice,
                                        onClick = { selectedCategory = choice.takeUnless { it == selectedCategory } },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        label = { Text(choice, style = MaterialTheme.typography.labelMedium) })
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(top = 8.dp))
                Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    SheetButton(enabled = valid, onClick = { onApply(selectedType, selectedCategory, startDay, endDay) }) {
                        Text("Aplicar filtros")
                    }
                    ContextAction(onClick = onDismiss) { Text("Cancelar") }
                }
            }
        }
    })
}

@Composable
private fun LedgerBalance(spare: Long, income: Long, expenses: Long, month: YearMonth, scope: String) {
    val colors = MaterialTheme.colorScheme
    val positive = incomeAccent()
    Surface(shape = RoundedCornerShape(20.dp), color = colors.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Resultado das movimentações", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant)
                Text(if (month == br.com.contasalfa.DemoEnvironment.month()) "Mês atual" else monthLabel(month),
                    Modifier.background(colors.surfaceVariant, AlfaTokens.Pill).padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall, color = colors.primary)
            }
            Text(formatMoney(spare), Modifier.testTag("ledger-result"), style = AlfaTokens.ResultAmount,
                color = if (spare < 0) colors.error else positive)
            if (scope.isNotEmpty()) Text("Filtros ativos: $scope",
                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().height(10.dp).clip(AlfaTokens.Pill).background(colors.surfaceVariant)
                .semantics { contentDescription = if (income > 0L && spare >= 0L) "Saldo restante e saídas sobre as entradas" else "Saídas do recorte" },
                horizontalArrangement = Arrangement.Start) {
                val remaining = spare.coerceAtLeast(0L)
                val spent = expenses.coerceAtLeast(0L)
                if (remaining > 0) Box(Modifier.weight(remaining.toFloat()).height(16.dp).background(positive))
                if (spent > 0) Box(Modifier.weight(spent.toFloat()).height(16.dp).background(colors.error))
            }
            if (expenses > 0L && spare < 0L) {
                Text(if (income <= 0L) "Saídas sem entradas no recorte" else "Saídas acima das entradas",
                    style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LedgerMetric("Entradas", income, positive, Modifier.weight(1f))
                LedgerMetric("Saídas", expenses, colors.error, Modifier.weight(1f), end = true)
            }
        }
    }
}

@Composable
private fun LedgerMetric(label: String, amount: Long, tint: Color, modifier: Modifier, end: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = if (end) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Text(formatMoney(amount), style = MaterialTheme.typography.titleSmall, color = tint)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransactionList(
    transactions: List<TransactionEntity>,
    onEdit: ((Long) -> Unit)? = null,
    showDate: Boolean = true,
    requestDelete: ((Long) -> Unit)? = null,
    integrated: Boolean = false,
    sourceLabel: String? = null,
    categoryIcon: br.com.contasalfa.data.LimitIcon? = null,
    categoryColor: Int? = null,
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
            else -> categoryColor?.let { Color(it or 0xff000000.toInt()) } ?: colors.error
        }
        val rowStyle = when {
            integrated -> Modifier.background(colors.background)
            showDate -> Modifier.background(colors.surface)
            else -> Modifier.clip(AlfaTokens.Card)
                .border(1.dp, colors.outlineVariant, AlfaTokens.Card).background(colors.surface)
        }
        val deleteEntry = requestDelete?.takeUnless { transaction.isManagedPayment }
        val action = if (onEdit != null && !transaction.isManagedPayment) {
            Modifier.clickable(onClickLabel = "Editar lançamento") { onEdit(transaction.id) }
        } else Modifier
        val row: @Composable () -> Unit = {
        val narrow = compactTextSpace() || formatMoney(transaction.amountCents).length > 13
        val amountBlock: @Composable () -> Unit = {
            Column(horizontalAlignment = if (narrow) Alignment.Start else Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    (if (transaction.isManagedPayment && !integrated) "" else "$sign ") + formatMoney(transaction.amountCents),
                    color = if (income) tint else colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                )
                if (showDate) Text(LocalDate.ofEpochDay(transaction.dateEpochDay).format(transactionDateFormat),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        var menuOpen by rememberSaveable(transaction.id) { mutableStateOf(false) }
        Row(
            modifier = Modifier.fillMaxWidth().then(rowStyle)
                .then(if (integrated && deleteEntry != null) {
                    Modifier.clickable(onClickLabel = "Opções do lançamento") { menuOpen = true }
                } else action).padding(start = if (showDate || integrated) 0.dp else 12.dp,
                    end = if (integrated) 0.dp else if (deleteEntry == null) 12.dp else 5.dp,
                    top = if (integrated) 11.dp else 10.dp, bottom = if (integrated) 11.dp else 10.dp),
            horizontalArrangement = Arrangement.spacedBy(if (integrated) 12.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val symbol = when {
                transaction.isManagedPayment -> ArcanumLineIcons.Check
                income -> ArcanumLineIcons.Plus
                else -> ArcanumLineIcons.category(categoryIcon ?: defaultLimitIcon(transaction.category))
            }
            br.com.contasalfa.app.ArcanumGlassIcon(symbol, if (integrated) 36.dp else 38.dp, accent = tint)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (integrated) 2.dp else 5.dp)) {
                Text(transaction.description.ifBlank {
                    transaction.category.takeUnless { it == "Sem categoria" }.orEmpty()
                        .ifBlank { if (income) "Entrada" else "Gasto" }
                }, color=colors.onSurface,style = MaterialTheme.typography.titleSmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (transaction.isManagedPayment && transaction.category == "Fixos") {
                    Text(if (income) "Fixo · Recebido" else "Fixo · Pago",
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                } else if (integrated) {
                    val detail = listOfNotNull(transaction.category.takeUnless { it == "Sem categoria" },
                        if (income) "Recebido" else sourceLabel).distinct().joinToString(" · ")
                    if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant)
                } else if (transaction.category != "Sem categoria" && transaction.description.isNotBlank()) {
                    CategoryTag(transaction.category)
                }
                if (narrow) amountBlock()
            }
            if (!narrow) amountBlock()
            if (deleteEntry != null) {
                Box {
                    if (!integrated) IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Opções do lançamento")
                    }
                    if (menuOpen) ArcanumSheet(
                        onDismissRequest = { menuOpen = false },
                        title = { Text("Opções do lançamento") },
                        text = {
                            MovementPanel(transaction.description.ifBlank { transaction.category.ifBlank { "Lançamento" } },
                                symbol, buildList {
                                    transaction.purchaseDay?.let { add("Compra" to LocalDate.ofEpochDay(it).format(transactionDateFormat)) }
                                    add((if (transaction.creditGroup != null) "Vencimento" else "Data") to
                                        LocalDate.ofEpochDay(transaction.dateEpochDay).format(transactionDateFormat))
                                    add("Categoria" to transaction.category.ifBlank { "Sem categoria" })
                                },
                                (if (income) "Entrada" else "Saída") to formatMoney(transaction.amountCents))
                        },
                        confirmButton = {
                            if (onEdit != null) SheetButton(onClick = {
                                menuOpen = false
                                onEdit(transaction.id)
                            }) {
                                Icon(ArcanumLineIcons.Edit, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Editar")
                            }
                        },
                        dismissButton = {
                            ContextAction(modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = colors.errorContainer, contentColor = colors.onErrorContainer), onClick = {
                                menuOpen = false
                                deleteEntry(transaction.id)
                            }) {
                                Icon(ArcanumLineIcons.Trash, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Excluir")
                            }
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
                        Box(Modifier.fillMaxSize().clearAndSetSemantics { }.background(MaterialTheme.colorScheme.errorContainer)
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

@Composable
private fun LedgerFilterGroup(title: String? = null, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
internal fun LedgerDeleteDialog(
    entry: TransactionEntity?, bundled: Boolean, dismiss: () -> Unit, confirm: () -> Unit,
    groupSize: Int? = null,
) {
    ArcanumSheet(
        onDismissRequest = dismiss,
        title = { Text("Excluir lançamento?") },
        text = {
            if (entry == null) ReadingNote("Este lançamento não está mais disponível.", warning = true)
            else {
                MovementPanel(entry.description.ifBlank { "Lançamento" }, ArcanumLineIcons.Trash,
                    buildList {
                        val dateLabel = when {
                            !bundled -> "Data"
                            groupSize != null -> "Primeiro vencimento"
                            else -> "Vencimento da parcela"
                        }
                        add(dateLabel to LocalDate.ofEpochDay(entry.dateEpochDay).format(transactionDateFormat))
                        add("Categoria" to entry.category.ifBlank { "Sem categoria" })
                        if (bundled && groupSize != null) add("Parcelas" to groupSize.toString())
                    },
                    when {
                        !bundled -> "Valor do lançamento"
                        groupSize != null -> "Total da compra"
                        else -> "Valor desta parcela"
                    } to formatMoney(entry.amountCents), modifier = Modifier.testTag("ledger-delete-summary"))
                ReadingNote(if (bundled) "Todas as parcelas serão removidas." else "O lançamento será removido do mês.", warning = true)
            }
        },
        confirmButton = { SheetButton(onClick = confirm, enabled = entry != null, destructive = true) { Text("Excluir") } },
        dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth().testTag("ledger-delete-cancel"), onClick = dismiss) { Text("Cancelar") } },
    )
}
