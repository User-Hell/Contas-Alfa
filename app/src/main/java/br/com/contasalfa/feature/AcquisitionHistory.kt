package br.com.contasalfa.feature

import androidx.activity.compose.BackHandler
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.testTag
import br.com.contasalfa.app.ArcanumLineIcons
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import kotlin.math.roundToInt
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

internal data class AcquisitionProductCost(val category: String, val store: String?, val cents: Long, val productId: Long? = null, val name: String? = null)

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
            product.optString("platform").trim().takeIf(String::isNotBlank), costs.getValue(product.getLong("id")), product.getLong("id"), names[index])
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
    val collections by repository.collections.collectAsStateWithLifecycle(emptyList())
    val links by repository.collectionProducts.collectAsStateWithLifecycle(emptyList())
    val members = remember(links) { links.groupBy({ it.collectionId }, { it.productId }).mapValues { it.value.toSet() } }
    var selectedCollection by rememberSaveable { mutableStateOf<String?>(null) }
    val collection = collections.firstOrNull { it.id == selectedCollection }
    val selectedIds = collection?.let { members[it.id].orEmpty() }
    val result by produceState<HistorySlice?>(null, data, filter, months, query, selectedIds) {
        value = withContext(Dispatchers.Default) {
            val incoming = data ?: return@withContext null
            val start = br.com.contasalfa.DemoEnvironment.month().minusMonths(months.toLong() - 1)
            val entries = incoming.entries.filter {
                (months == 0 || YearMonth.from(it.date) >= start) &&
                    when (filter) { 1 -> !it.reversed; 2 -> it.reversed; 3 -> !it.recorded; else -> true } &&
                    it.title.contains(query.trim(), ignoreCase = true)
            }
            val scoped = if (selectedIds == null) entries else entries.mapNotNull { entry ->
                val lines = entry.productCosts.filter { line -> line.productId?.let { it in selectedIds } == true }
                if (lines.isEmpty()) null else entry.copy(
                    title = lines.mapNotNull { it.name }.joinToString(" · ").ifBlank { entry.title },
                    total = lines.sumOf { it.cents }, productCosts = lines,
                    categoryTotals = lines.groupBy { it.category }.mapValues { (_, items) -> items.sumOf { it.cents } },
                    details = listOf("Total da compra original" to formatMoney(entry.total)) + entry.details)
            }
            val current = br.com.contasalfa.DemoEnvironment.month()
            val grouped = scoped.filterNot { it.reversed }.groupBy { YearMonth.from(it.date) }
            val span = if (months == 0) {
                val first = grouped.keys.minOrNull() ?: current
                (java.time.temporal.ChronoUnit.MONTHS.between(first, current) + 1).coerceIn(6, 12).toInt()
            } else months
            val series = if (grouped.isEmpty()) emptyList() else (span - 1 downTo 0).map { offset ->
                val key = current.minusMonths(offset.toLong())
                key to grouped[key].orEmpty().fold(0L) { sum, entry -> sum + entry.total.coerceAtMost(Long.MAX_VALUE - sum) }
            }
            HistorySlice(scoped, series)
        }
    }
    BackHandler(onBack = close)
    ReferenceTheme(ReferencePalette.SHOPPING) {
        val inset = br.com.contasalfa.app.AlfaTokens.ScreenPadding
        LazyColumn(Modifier.testTag("purchase-history").fillMaxSize().background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(start = inset, end = inset, bottom = inset),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { ArcanumInternalHeader("Histórico de Compras", close) }
            item(key = "acquisition-search") {
                val activeCount = (if (months != 0) 1 else 0) + (if (filter != 0) 1 else 0)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(query, { query = it }, placeholder = { Text("Buscar produto") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                        trailingIcon = if (query.isBlank()) null else {
                            { IconButton(onClick = { query = "" }) { Icon(ArcanumLineIcons.Close, "Limpar busca") } }
                        })
                    Surface(onClick = { filtersOpen = true }, modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large) {
                        Row(Modifier.padding(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(ArcanumLineIcons.Sliders, null)
                            Column(Modifier.weight(1f)) {
                                Text(if (activeCount == 0) "Filtros" else "Filtros ($activeCount)", style = MaterialTheme.typography.titleSmall)
                                Text("${periodLabels[periods.indexOf(months)]} · ${statusLabels[filter]}",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(ArcanumLineIcons.ChevronRight, null)
                        }
                    }
                }
            }
            collection?.let { selected ->
                item { ArcanumActionRow("Limpar seleção · " + selected.name) { selectedCollection = null } }
            }
            item {
                val omitted = data?.incompatible ?: 0
                if (omitted > 0) ReadingNote("$omitted registro(s) incompatível(is), preservados no backup.", warning = true)
                val slice = result
                if (slice == null) CircularProgressIndicator()
                else if (slice.entries.isEmpty()) {
                    ArcanumEmptyMessage("Nenhuma aquisição neste recorte.", ArcanumLineIcons.Cart)
                    if (query.isNotEmpty() || months != 0 || filter != 0 || collection != null) {
                        ArcanumActionRow("Mostrar todo o histórico") {
                            query = ""
                            months = 0
                            filter = 0
                            selectedCollection = null
                        }
                    }
                }
                else if (slice.months.isNotEmpty()) {
                    val active = slice.entries.filterNot { it.reversed }
                    val total = active.sumOf { it.total }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel("Comprados",active.size)
                    FinanceCard {
                        AmountLine(collection?.name ?: "Total adquirido", formatMoney(total),
                            "Sem estornos · " + periodLabels[periods.indexOf(months)], strong = true)
                        HorizontalDivider()
                        val thisMonth = active.filter { YearMonth.from(it.date) == br.com.contasalfa.DemoEnvironment.month() }.sumOf { it.total }
                        AmountLine("Neste mês",formatMoney(thisMonth),detail="${active.sumOf { it.productCosts.size.coerceAtLeast(1) }} produtos no recorte")
                    }
                    FinanceCard {
                        var cumulative by rememberSaveable { mutableStateOf(true) }
                        DetailSwitch(showMonthlyCosts, true, "Ver evolução das aquisições", opened = "Ocultar evolução") { showMonthlyCosts = !showMonthlyCosts }
                        if (showMonthlyCosts) {
                            FormLabel("Evolução das aquisições", ArcanumLineIcons.Chart)
                            val ranges = listOf(3, 6, 12, 0)
                            HistoryModes(ranges.map { if (it == 0) "Tudo" else "${it}M" }, ranges.indexOf(months), Modifier.fillMaxWidth()) {
                                months = ranges[it]
                            }
                            HistoryModes(listOf("Acumulado", "Mensal"), if (cumulative) 0 else 1, Modifier.fillMaxWidth()) {
                                cumulative = it == 0
                            }
                            PurchaseSeries(slice.months, cumulative)
                        }
                    }
                    if (collections.isNotEmpty()) {
                        val (base, spent) = remember(data) {
                            val all = data?.entries.orEmpty().filterNot { it.reversed }
                            all.sumOf { it.total }.coerceAtLeast(1L) to
                                all.flatMap { it.productCosts }.groupBy { it.productId }
                                    .mapValues { (_, lines) -> lines.sumOf { it.cents } }
                        }
                        FinanceCard {
                            FormLabel("Suas coleções", ArcanumLineIcons.Cart)
                            Text("Participação no histórico completo, sem estornos", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (members.values.flatten().groupingBy { it }.eachCount().any { it.value > 1 }) {
                                Text("Um produto pode aparecer em mais de uma coleção.",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            collections.forEach { group ->
                                val cents = members[group.id].orEmpty().sumOf { spent[it] ?: 0L }
                                val fraction = (cents.toDouble() / base).coerceIn(0.0, 1.0).toFloat()
                                val ink = if (carbonShopping()) group.tint?.let { androidx.compose.ui.graphics.Color(it) }
                                    ?: MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary
                                Surface(onClick = { selectedCollection = group.id.takeUnless { it == collection?.id } },
                                    color = if (collection?.id == group.id) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { selected = collection?.id == group.id }) {
                                    Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row {
                                            Text(group.name, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                            Text("${formatMoney(cents)} · ${(fraction * 100).roundToInt()}%",
                                                style = MaterialTheme.typography.labelMedium)
                                        }
                                        Box(Modifier.fillMaxWidth().height(10.dp).background(MaterialTheme.colorScheme.surfaceVariant,
                                            androidx.compose.foundation.shape.CircleShape)) {
                                            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(
                                                ink.copy(alpha = if (collection == null || collection.id == group.id) 1f else .4f),
                                                androidx.compose.foundation.shape.CircleShape))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    FinanceCard {
                        FormLabel("Valor por categoria", ArcanumLineIcons.Cart)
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
                    }
                    }
                }
            }
            result?.entries.orEmpty().groupBy { YearMonth.from(it.date) }.forEach { (month, entries) ->
                item(key = "month-$month") {
                    val valid = entries.filterNot { it.reversed }
                    AmountLine(monthLabel(month), formatMoney(valid.sumOf { it.total }),
                        if (valid.size == entries.size) "" else "Estornos fora do total", strong = true)
                }
                items(entries, key = { it.id }) { entry ->
                    val colors = MaterialTheme.colorScheme
                    val status = if (entry.reversed) "Estornada" else if (entry.recorded) "Registrada nas finanças" else "Somente histórico"
                    val open = expanded == entry.id
                    Surface(color = colors.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                        Column {
                            Surface(onClick = { expanded = entry.id.takeUnless { open } },
                                modifier = Modifier.fillMaxWidth().semantics {
                                    stateDescription = if (open) "Detalhes abertos" else "Detalhes fechados"
                                }, color = colors.surfaceContainer) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val store = entry.productCosts.mapNotNull { it.store }.distinct().singleOrNull()
                                        Text(listOfNotNull(entry.date.format(transactionDateFormat), store).joinToString(" · "),
                                            Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                                        Icon(if (open) ArcanumLineIcons.Minus else ArcanumLineIcons.Plus,
                                            if (open) "Recolher compra" else "Detalhar compra", Modifier.size(18.dp), tint = colors.primary)
                                    }
                                    AmountLine(entry.title, formatMoney(entry.total), strong = true)
                                    StatusMark(status, if (entry.reversed) colors.error else if (entry.recorded) colors.primary else colors.onSurfaceVariant)
                                }
                            }
                            if (open) Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                HorizontalDivider()
                                FormLabel("Composição da compra", ArcanumLineIcons.Cart)
                                val sameProduct = entry.details.firstOrNull() == (entry.title to formatMoney(entry.total)) &&
                                    entry.productCosts.size == 1
                                entry.details.drop(if (sameProduct) 1 else 0).forEach { (label, amount) ->
                                    OverviewLine(label, "", amount)
                                }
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
                    val start = br.com.contasalfa.DemoEnvironment.month().minusMonths((draftMonths - 1).coerceAtLeast(0).toLong())
                    AmountLine("Prévia do recorte", statusLabels[draftStatus],
                        if (draftMonths == 0) "Todo o histórico" else "Desde ${monthLabel(start)}")
                    if (collection != null || query.isNotBlank()) ReadingNote("A busca e a coleção continuam valendo ao aplicar.")
                    FormLabel("Período", ArcanumLineIcons.Calendar)
                    AcquisitionOptions(periodLabels, periods.indexOf(draftMonths)) { draftMonths = periods[it] }
                    FormLabel("Situação", ArcanumLineIcons.Sliders)
                    AcquisitionOptions(statusLabels, draftStatus) { draftStatus = it }
                    OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { draftMonths = 0; draftStatus = 0 }) { Text("Limpar seleção") }
                },
                confirmButton = { SheetButton(onClick = {
                    months = draftMonths
                    filter = draftStatus
                    filtersOpen = false
                }) { Text("Aplicar filtros") } })
        }
    }
}

@Composable
private fun PurchaseSeries(periods: List<Pair<YearMonth, Long>>, cumulative: Boolean) {
    if (periods.isEmpty()) return
    var focus by rememberSaveable(periods.first().first.toString(), periods.size) { mutableIntStateOf(periods.lastIndex) }
    val index = focus.coerceIn(periods.indices)
    var sum = 0L
    val amounts = periods.map { (_, amount) ->
        sum += amount.coerceAtMost(Long.MAX_VALUE - sum)
        if (cumulative) sum else amount
    }
    val tint = shoppingColor(0xFF5FD3A4, MaterialTheme.colorScheme.primary)
    val guide = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(monthLabel(periods[index].first), style = MaterialTheme.typography.labelMedium)
        Text(formatMoney(amounts[index]), color = tint, style = MaterialTheme.typography.labelLarge)
    }
    Canvas(Modifier.fillMaxWidth().height(104.dp).pointerInput(periods.size) {
        detectTapGestures { tap ->
            focus = ((tap.x / size.width * periods.size) - .5f).roundToInt().coerceIn(periods.indices)
        }
    }) {
        val step = size.width / periods.size
        val maximum = maxOf(10000L, amounts.max())
        val points = amounts.mapIndexed { i, value ->
            Offset((i + .5f) * step, size.height - (size.height - 14.dp.toPx()) * (value.toFloat() / maximum))
        }
        if (cumulative) {
            val curve = Path().apply {
                points.forEachIndexed { i, pt -> if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y) }
            }
            val area = Path().apply {
                addPath(curve)
                lineTo(points.last().x, size.height)
                lineTo(points.first().x, size.height)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(tint.copy(alpha = .28f), tint.copy(alpha = .01f))))
            drawPath(curve, tint, style = Stroke(2.2.dp.toPx()))
            val x = points[index].x
            drawLine(guide, Offset(x, 0f), Offset(x, size.height), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())))
            points.forEachIndexed { i, pt -> drawCircle(tint, (if (i == index) 5 else 3).dp.toPx(), pt) }
        } else {
            val width = minOf(step * .58f, 26.dp.toPx())
            points.forEachIndexed { i, pt ->
                val h = maxOf(4.dp.toPx(), size.height - pt.y)
                drawRoundRect(tint.copy(alpha = if (i == index) 1f else .36f),
                    Offset(pt.x - width / 2, size.height - h), Size(width, h), CornerRadius(6.dp.toPx()))
            }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        periods.forEachIndexed { i, (month, _) ->
            Surface(onClick = { focus = i }, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.surface) {
                Box(Modifier.heightIn(min = 26.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    Text(monthLabel(month).take(3), color = if (index == i) MaterialTheme.colorScheme.onSurface else guide,
                        style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun HistoryModes(labels: List<String>, selected: Int, modifier: Modifier, choose: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = colors.surfaceContainerHigh) {
        Row(Modifier.padding(2.dp)) {
            labels.forEachIndexed { i, label ->
                Surface(onClick = { choose(i) }, modifier = Modifier.weight(label.length.toFloat().coerceAtLeast(3f)).semantics { this.selected = selected == i },
                    color = if (selected == i) colors.surface else colors.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.small) {
                    Box(Modifier.heightIn(min = 48.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun AcquisitionOptions(labels: List<String>, index: Int, select: (Int) -> Unit) {
    labels.indices.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { i ->
                val active = index == i
                val colors = MaterialTheme.colorScheme
                Surface(onClick = { select(i) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    .semantics { selected = active }, shape = MaterialTheme.shapes.medium,
                    color = if (active) colors.primaryContainer else colors.surfaceContainerHigh) {
                    Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(labels[i], Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                        if (active) Icon(ArcanumLineIcons.Check, null, Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
