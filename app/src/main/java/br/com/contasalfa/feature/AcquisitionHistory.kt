package br.com.contasalfa.feature

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.data.CheckoutRecord
import br.com.contasalfa.data.ShoppingRepository
import br.com.contasalfa.finance.formatMoney
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import org.json.JSONObject
import br.com.contasalfa.data.checkoutAdvanceDiscount
import br.com.contasalfa.data.checkoutCardAdvances
import br.com.contasalfa.data.productEffectiveCosts
import java.time.LocalDate
import java.time.YearMonth

internal data class AcquisitionProductCost(val category: String, val store: String?, val cents: Long)

internal data class AcquisitionEntry(
    val id: String, val date: LocalDate, val title: String, val total: Long,
    val reversed: Boolean, val recorded: Boolean, val details: List<Pair<String, String>>,
    val categoryTotals: Map<String, Long> = emptyMap(),
    val productCosts: List<AcquisitionProductCost> = emptyList(),
    val minuteOfDay: Int? = null,
)

internal fun decodeAcquisition(record: CheckoutRecord): AcquisitionEntry? = runCatching {
    val request = JSONObject(record.request)
    val snapshot = JSONObject(record.snapshot)
    val products = snapshot.getJSONArray("products")
    val names = (0 until products.length()).map { products.getJSONObject(it).getString("name") }
    require(names.isNotEmpty())
    val discount = snapshot.checkoutAdvanceDiscount()
    val hasIds = (0 until products.length()).all { products.getJSONObject(it).has("id") }
    val costs = if (hasIds) record.productEffectiveCosts(includeReversed = true) else emptyMap()
    val lines = if (hasIds) (0 until products.length()).map { index ->
        val product = products.getJSONObject(index)
        AcquisitionProductCost(product.optString("category").trim().ifBlank { "Sem categoria" },
            product.optString("platform").trim().takeIf(String::isNotBlank), costs.getValue(product.getLong("id")))
    } else emptyList()
    val categories = lines.groupingBy { it.category }.fold(0L) { sum, line -> Math.addExact(sum, line.cents) }
    val details = buildList {
        for (i in names.indices) {
            val product = products.getJSONObject(i)
            val amount = if (hasIds) costs.getValue(product.getLong("id"))
                else product.optLong("effectiveCostCents", product.getLong("costCents"))
            add(names[i] to formatMoney(amount))
        }
        add("Frete" to formatMoney(request.getLong("freightCents")))
        add("Desconto" to formatMoney(request.getLong("discountCents")))
        add("À vista" to formatMoney(request.getLong("cashCents")))
        br.com.contasalfa.data.CashMethod.entries.firstOrNull { it.name == request.optString("cashMethod") }
            ?.let { add("Forma de pagamento" to it.label) }
        if (discount > 0) {
            add("Total na confirmação" to formatMoney(snapshot.getLong("totalCents")))
            add("Desconto por antecipação" to formatMoney(discount))
        }
        val cards = snapshot.getJSONArray("cards")
        for (i in 0 until cards.length()) {
            val card = cards.getJSONObject(i)
            val advances = card.checkoutCardAdvances().associateBy { it.index }
            val total = card.getLong("totalCents") - advances.values.sumOf { it.discountCents }
            add("Componente no crédito ${i + 1}" to formatMoney(total))
            val installments = card.getJSONArray("installments")
            for (part in 0 until installments.length()) {
                val row = installments.getJSONObject(part)
                val advance = advances[part + 1]
                val month = advance?.destination?.toString() ?: row.getString("month")
                val cents = row.getLong("cents") - (advance?.discountCents ?: 0L)
                add("Parcela ${part + 1} · $month" to formatMoney(cents))
                if (advance != null) add("Data original da parcela ${part + 1}" to row.getString("month"))
            }
        }
        if (snapshot.has("reversedOn")) add("Estorno" to snapshot.getString("reversedOn"))
    }
    AcquisitionEntry(record.id, LocalDate.parse(request.getString("date")), names.joinToString(", "),
        (snapshot.getLong("totalCents") - discount).also { require(it >= 0) },
        snapshot.has("reversedOn"), request.getBoolean("recordFinances"), details, categories, lines,
        request.optInt("minuteOfDay", -1).takeIf { it in 0..1439 })
}.getOrNull()

private data class HistoryData(val entries: List<AcquisitionEntry>, val incompatible: Int)
private data class HistorySlice(val entries: List<AcquisitionEntry>, val months: List<Pair<YearMonth, Long>>)

@Composable
internal fun AcquisitionHistory(repository: ShoppingRepository, close: () -> Unit) {
    val data by remember(repository) {
        repository.observeAcquisitions().map { records ->
            val decoded = records.mapNotNull(::decodeAcquisition)
            HistoryData(decoded.sortedWith(compareByDescending<AcquisitionEntry> { it.date }.thenBy { it.id }),
                records.size - decoded.size)
        }.flowOn(Dispatchers.Default)
    }.collectAsStateWithLifecycle(null)
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var months by rememberSaveable { mutableIntStateOf(0) }
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    var showMonthlyCosts by rememberSaveable { mutableStateOf(true) }
    val periods = listOf(0, 3, 6, 12)
    val periodLabels = listOf("Tudo", "3 meses", "6 meses", "12 meses")
    val statusLabels = listOf("Todas", "Ativas", "Estornadas", "Só histórico")
    var query by rememberSaveable { mutableStateOf("") }
    val result by produceState<HistorySlice?>(null, data, filter, months, query) {
        value = withContext(Dispatchers.Default) {
            val incoming = data ?: return@withContext null
            val start = br.com.contasalfa.DemoEnvironment.month().minusMonths(months.toLong() - 1)
            val entries = incoming.entries.filter {
                (months == 0 || YearMonth.from(it.date) >= start) &&
                    when (filter) { 1 -> !it.reversed; 2 -> it.reversed; 3 -> !it.recorded; else -> true } &&
                    it.title.contains(query.trim(), ignoreCase = true)
            }
            val series = entries.filterNot { it.reversed }.groupBy { YearMonth.from(it.date) }
                .toSortedMap().entries.takeLastMonths()
            HistorySlice(entries, series)
        }
    }
    BackHandler(onBack = close)
    ReferenceTheme(ReferencePalette.SHOPPING) {
        val inset = br.com.contasalfa.app.AlfaTokens.ScreenPadding
        LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(start = inset, end = inset, bottom = inset),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { ArcanumInternalHeader("Histórico de Compras", close) }
            item {
                val omitted = data?.incompatible ?: 0
                if (omitted > 0) Text("$omitted registro(s) incompatível(is), preservados no backup.")
                val slice = result
                if (slice == null) CircularProgressIndicator()
                else if (slice.entries.isEmpty()) ArcanumEmptyMessage("Nenhuma aquisição neste recorte.", br.com.contasalfa.app.ArcanumLineIcons.Cart)
                else if (slice.months.isNotEmpty()) {
                    val active = slice.entries.filterNot { it.reversed }
                    val total = active.sumOf { it.total }
                    FinanceCard {
                        Text("TOTAL ADQUIRIDO", style = MaterialTheme.typography.labelSmall)
                        Text(formatMoney(total), style = MaterialTheme.typography.headlineMedium)
                        val thisMonth = active.filter { YearMonth.from(it.date) == br.com.contasalfa.DemoEnvironment.month() }.sumOf { it.total }
                        OverviewLine("${active.size} aquisições", "Neste mês", formatMoney(thisMonth))
                    }
                    FinanceCard {
                        var cumulative by rememberSaveable { mutableStateOf(true) }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val ranges = listOf(3, 6, 12, 0)
                            HistoryModes(listOf("3M", "6M", "12M", "Tudo"), ranges.indexOf(months), Modifier.weight(1.15f)) {
                                months = ranges[it]
                            }
                            HistoryModes(listOf("Acumulado", "Mensal"), if (cumulative) 0 else 1, Modifier.weight(1f)) {
                                cumulative = it == 0
                            }
                        }
                        if (showMonthlyCosts) {
                            val amounts = slice.months.map { it.second }
                            val plotted = if (cumulative) amounts.runningFold(0L) { sum, value -> sum + value }.drop(1) else amounts
                            ReferenceBalanceTrace(plotted, "Evolução das aquisições", purchases = true)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                slice.months.forEach { (month, _) ->
                                    Text(month.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.forLanguageTag("pt-BR")).take(3),
                                        style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    FinanceCard {
                        Text("MAIS COMPRADOS", style = MaterialTheme.typography.labelSmall)
                        val categories = active.flatMap { it.categoryTotals.entries }.groupBy { it.key }
                            .mapValues { (_, rows) -> rows.sumOf { it.value } }.toList().sortedByDescending { it.second }
                        categories.forEachIndexed { index, (name, value) ->
                            OverviewLine(name, "", formatMoney(value))
                            LinearProgressIndicator(progress = { value.toFloat() / total.coerceAtLeast(1L) }, modifier = Modifier.fillMaxWidth(),
                                color = if (carbonShopping()) androidx.compose.ui.graphics.Color(
                                    listOf(0xFFA9ABFF, 0xFF86B7FF, 0xFFECAC79, 0xFF5FD3A4)[index % 4]
                                ) else MaterialTheme.colorScheme.primary)
                        }
                        OverviewLine("Ticket médio", "", formatMoney(total / active.size.coerceAtLeast(1)))
                        TextButton(onClick = { showMonthlyCosts = !showMonthlyCosts }) {
                            Text(if (showMonthlyCosts) "Ocultar evolução" else "Ver evolução das aquisições")
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        OutlinedTextField(query, { query = it }, placeholder = { Text("Buscar produto") },
                            singleLine = true, modifier = Modifier.weight(1f))
                        val activeCount = (if (months != 0) 1 else 0) + (if (filter != 0) 1 else 0)
                        OutlinedButton(onClick = { filtersOpen = true },
                            contentPadding = PaddingValues(horizontal = 10.dp)) {
                            Text(if (activeCount == 0) "Filtros" else "Filtros ($activeCount)")
                        }
                    }
                    if (months != 0 || filter != 0) {
                        Text(listOfNotNull(periodLabels[periods.indexOf(months)].takeIf { months != 0 },
                            statusLabels[filter].takeIf { filter != 0 }).joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            result?.entries.orEmpty().groupBy { YearMonth.from(it.date) }.forEach { (month, entries) ->
                item(key = "month-$month") {
                    OverviewLine(monthLabel(month), "", formatMoney(entries.filterNot { it.reversed }.sumOf { it.total }))
                }
                items(entries, key = { it.id }) { entry ->
                    val colors = MaterialTheme.colorScheme
                    val status = if (entry.reversed) "Estornada" else if (entry.recorded) "Registrada nas finanças" else "Somente histórico"
                    val open = expanded == entry.id
                    Surface(color = colors.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                        Column {
                            Surface(onClick = { expanded = entry.id.takeUnless { open } },
                                color = colors.surfaceContainer) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(entry.title, style = MaterialTheme.typography.titleSmall)
                                        val store = entry.productCosts.mapNotNull { it.store }.distinct().singleOrNull()
                                        Text(listOfNotNull(entry.date.format(transactionDateFormat), store, status).joinToString(" · "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (entry.reversed) colors.error else colors.onSurfaceVariant)
                                    }
                                    Text(formatMoney(entry.total), style = MaterialTheme.typography.labelLarge)
                                    Text(if (open) "⌃" else "›", color = colors.onSurfaceVariant)
                                }
                            }
                            if (open) Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                                HorizontalDivider()
                                entry.details.forEach { (label, amount) -> OverviewLine(label, "", amount) }
                            }
                        }
                    }
                }
            }
        }
        if (filtersOpen) {
            var draftMonths by rememberSaveable { mutableIntStateOf(months) }
            var draftStatus by rememberSaveable { mutableIntStateOf(filter) }
            ArcanumSheet(onDismissRequest = { filtersOpen = false }, title = { Text("Filtros de aquisições") },
                text = {
                    Text("Período", style = MaterialTheme.typography.titleSmall)
                    FilterChipRow(periodLabels, setOf(periods.indexOf(draftMonths))) { draftMonths = periods[it] }
                    Text("Situação", style = MaterialTheme.typography.titleSmall)
                    FilterChipRow(statusLabels, setOf(draftStatus)) { draftStatus = it }
                    OutlinedButton(onClick = { draftMonths = 0; draftStatus = 0 }) { Text("Limpar seleção") }
                },
                confirmButton = { SheetButton(onClick = {
                    months = draftMonths
                    filter = draftStatus
                    filtersOpen = false
                }) { Text("Aplicar filtros") } })
        }
    }
}

private fun Set<Map.Entry<YearMonth, List<AcquisitionEntry>>>.takeLastMonths(): List<Pair<YearMonth, Long>> =
    toList().takeLast(12).map { (month, entries) ->
        month to entries.fold(0L) { sum, entry -> sum + entry.total.coerceAtMost(Long.MAX_VALUE - sum) }
    }

@Composable
private fun HistoryModes(labels: List<String>, selected: Int, modifier: Modifier, choose: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = colors.surfaceContainerHigh) {
        Row(Modifier.padding(2.dp)) {
            labels.forEachIndexed { i, label ->
                Surface(onClick = { choose(i) }, modifier = Modifier.weight(label.length.toFloat().coerceAtLeast(3f)),
                    color = if (selected == i) colors.primary else colors.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.small) {
                    Box(Modifier.heightIn(min = 30.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
