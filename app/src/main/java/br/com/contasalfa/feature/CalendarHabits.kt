package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.data.ShoppingRepository
import br.com.contasalfa.finance.formatMoney
import java.math.RoundingMode
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal enum class HabitMetric(val label: String) {
    VALUE("Valor"), FREQUENCY("Frequência"), SMALL("Pequenos gastos"),
}

internal data class HabitDay(val entries: List<AcquisitionEntry>) {
    val total: Long get() = entries.sumOf { it.total }
    val count: Int get() = entries.size
    val average: Long? get() = total.takeIf { count > 0 }?.div(count)
    fun intensity(metric: HabitMetric): Long = if (metric == HabitMetric.VALUE) total else count.toLong()
    val categories: Map<String, Long> get() = entries.flatMap { it.habitCategories().entries }
        .groupingBy { it.key }.fold(0L) { total, entry -> Math.addExact(total, entry.value) }
}

private fun AcquisitionEntry.habitCategories(): Map<String, Long> =
    categoryTotals.ifEmpty { mapOf("Sem categoria" to total) }

internal data class HabitsPeriod(val days: Map<LocalDate, HabitDay>, val total: HabitDay, val streak: Int)

internal fun calendarHabits(
    acquisitions: List<AcquisitionEntry>,
    start: LocalDate,
    endExclusive: LocalDate,
    today: LocalDate,
    smallLimit: Long?,
    category: String? = null,
    store: String? = null,
): HabitsPeriod {
    val eligible = acquisitions.filter {
        !it.reversed && it.date >= start && it.date < endExclusive && it.date <= today
    }.distinctBy { it.id }.filter { smallLimit == null || it.total <= smallLimit }
    val selected = if (category == null && store == null) eligible else eligible.mapNotNull { entry ->
        val categories = if (store == null) entry.habitCategories() else entry.productCosts
            .filter { it.store.equals(store, ignoreCase = true) }
            .groupingBy { it.category }.fold(0L) { sum, product -> Math.addExact(sum, product.cents) }
        val costs = if (category == null) categories else categories.filterKeys { it.equals(category, ignoreCase = true) }
        if (costs.isEmpty()) null else entry.copy(total = costs.values.sum(), categoryTotals = costs)
    }
    val ordered = selected.groupBy { it.date }.toSortedMap()
    var streak = 0
    var run = 0
    var previous: LocalDate? = null
    ordered.keys.forEach { date ->
        run = if (previous?.plusDays(1) == date) run + 1 else 1
        streak = maxOf(streak, run)
        previous = date
    }
    return HabitsPeriod(ordered.mapValues { HabitDay(it.value) }, HabitDay(selected), streak)
}

@Composable
internal fun CalendarHabits(
    repository: ShoppingRepository,
    start: LocalDate,
    endExclusive: LocalDate,
    today: LocalDate,
    selected: LocalDate,
    category: String?,
    onCategory: (String?) -> Unit,
    onOpenDiagnostics: (() -> Unit)?,
    store: String? = null,
    onStore: (String?) -> Unit = {},
    grid: @Composable (Map<LocalDate, Long>, HabitMetric, Boolean) -> Unit,
) {
    val acquisitions by remember(repository) {
        repository.observeAcquisitions().map { records ->
            val decoded = records.mapNotNull(::decodeAcquisition)
            decoded to (records.size - decoded.size)
        }.flowOn(Dispatchers.Default)
    }.collectAsStateWithLifecycle(null)
    var metricName by rememberSaveable { mutableStateOf(HabitMetric.FREQUENCY.name) }
    val metric = HabitMetric.valueOf(metricName)
    var threshold by rememberSaveable { mutableStateOf("") }
    var expanded by rememberSaveable(selected.toString()) { mutableStateOf<String?>(null) }
    val thresholdCents = remember(threshold) {
        if (!Regex("""[0-9]{1,12}([,.][0-9]{1,2})?""").matches(threshold.trim())) null
        else threshold.trim().replace(',', '.').toBigDecimal().movePointRight(2)
            .setScale(0, RoundingMode.UNNECESSARY).longValueExact()
    }
    val limited = metric == HabitMetric.SMALL
    val data = acquisitions
    var categoriesExpanded by rememberSaveable { mutableStateOf(false) }
    val categories = remember(data, start, endExclusive, today) {
        data?.first.orEmpty().asSequence().filter { !it.reversed && it.date >= start && it.date < endExclusive && it.date <= today }
            .flatMap { it.habitCategories().keys.asSequence() }.distinctBy { it.lowercase() }.sorted().toList()
    }
    val stores = remember(data, start, endExclusive, today) {
        data?.first.orEmpty().asSequence().filter { !it.reversed && it.date >= start && it.date < endExclusive && it.date <= today }
            .flatMap { it.productCosts.asSequence() }.mapNotNull { it.store }.distinctBy { it.lowercase() }.sorted().toList()
    }
    var weekday by rememberSaveable { mutableStateOf(-1) }
    var slot by rememberSaveable { mutableStateOf(-1) }
    val habits = key(data, start, endExclusive, today, limited, thresholdCents, category, store, weekday, slot) {
        val result by produceState<HabitsPeriod?>(initialValue = null) {
            if (data != null && (!limited || thresholdCents != null)) {
                value = withContext(Dispatchers.Default) {
                    calendarHabits(data.first.filter { entry ->
                        (weekday < 0 || entry.date.dayOfWeek.value == weekday + 1) &&
                            (slot < 0 || (entry.minuteOfDay?.div(360) ?: 4) == slot)
                    }, start, endExclusive, today, thresholdCents.takeIf { limited }, category, store)
                }
            }
        }
        result
    }
    SectionCard {
        Text("Hábitos de consumo", style = MaterialTheme.typography.titleMedium)
        if (habits != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Dias com compras", style = MaterialTheme.typography.labelSmall)
                    Text(habits.days.size.toString(), style = MaterialTheme.typography.titleMedium)
                }
                Column(Modifier.weight(1f)) {
                    Text("Total em compras", style = MaterialTheme.typography.labelSmall)
                    Text(formatMoney(habits.total.total), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        AlfaSegments(listOf("Compras", "Valor"), if (metric == HabitMetric.VALUE) 1 else 0) {
            metricName = if (it == 0) HabitMetric.FREQUENCY.name else HabitMetric.VALUE.name
        }
        if (habits != null && habits.total.entries.isNotEmpty()) HabitFlow(habits, metric)
        CalendarFilterPicker("Dia da semana", weekday, listOf(-1 to "Todos") + weekNames.mapIndexed { i, label -> i to label }) { weekday = it }
        CalendarFilterPicker("Faixa de horário", slot, listOf(-1 to "Todas") + slotNames.mapIndexed { i, label -> i to label }) { slot = it }
        Text("Aquisições registradas em Compras, na data da aquisição.", style = MaterialTheme.typography.bodySmall)
        onOpenDiagnostics?.let { androidx.compose.material3.FilledTonalButton(onClick = it) { Text("Explorar diagnósticos desta competência") } }
        androidx.compose.material3.FilterChip(
            selected = limited, onClick = { metricName = HabitMetric.SMALL.name },
            label = { Text(HabitMetric.SMALL.label) },
        )
        if (limited) OutlinedTextField(
            threshold, { threshold = it }, label = { Text("Valor máximo por aquisição (R$)") },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = threshold.isNotBlank() && thresholdCents == null,
        )
        Box {
            TextButton(onClick = { categoriesExpanded = true }) { Text(category ?: "Todas as categorias") }
            androidx.compose.material3.DropdownMenu(categoriesExpanded, { categoriesExpanded = false },
                Modifier.heightIn(max = 320.dp)) {
                androidx.compose.material3.DropdownMenuItem(text = { Text("Todas as categorias") }, onClick = {
                    onCategory(null)
                    categoriesExpanded = false
                })
                categories.forEach { label ->
                    androidx.compose.material3.DropdownMenuItem(text = { Text(label) }, onClick = {
                        onCategory(label)
                        categoriesExpanded = false
                    })
                }
            }
        }
        if (stores.isNotEmpty() || store != null) {
            CalendarFilterPicker("Loja", store, listOf<Pair<String?, String>>(null to "Todas as lojas") +
                stores.map { it to it }, onStore)
        }
        if (data == null) Text("Carregando aquisições…")
        if (data != null && data.second > 0) Text("${data.second} registro(s) incompatível(is) com a leitura.")
        if (limited && thresholdCents == null) Text("Informe o valor máximo para calcular a frequência de pequenos gastos.")
        if (habits != null) {
            HabitTotals(habits.total)
            if (habits.days.isNotEmpty()) HabitWeekdayProfile(habits, metric)
            OverviewLine("Maior sequência no período", "", "${habits.streak} dia(s)")
        }
    }
    grid(habits?.days?.mapValues { it.value.intensity(metric) }.orEmpty(), metric, habits != null)
    SectionCard {
        Text("Dia ${selected.format(transactionDateFormat)}", style = MaterialTheme.typography.titleMedium)
        when {
            selected > today -> Text("Dia futuro sem observação.")
            habits == null -> Text("Métricas indisponíveis para este recorte.")
            else -> {
                val day = habits.days[selected] ?: HabitDay(emptyList())
                HabitTotals(day)
                day.categories.toList().sortedByDescending { it.second }.forEach { (name, cents) ->
                    OverviewLine(name, "", formatMoney(cents))
                }
                if (day.entries.isEmpty()) Text("Nenhuma aquisição registrada neste dia.")
                day.entries.sortedBy { it.title }.forEach { entry ->
                    val detail = if (category != null || store != null) "Custo dos produtos no recorte"
                        else if (entry.recorded) "" else "Só histórico"
                    OverviewLine(entry.title, detail, formatMoney(entry.total))
                    TextButton(onClick = { expanded = entry.id.takeUnless { it == expanded } }) {
                        Text(if (expanded == entry.id) "Ocultar detalhes" else "Detalhes da aquisição")
                    }
                    if (expanded == entry.id) Column {
                        entry.details.forEach { (label, value) -> OverviewLine(label, "", value) }
                    }
                }
            }
        }
    }
}

private val weekNames = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
private val slotNames = listOf("00–05h", "06–11h", "12–17h", "18–23h", "Sem hora")

@Composable
private fun HabitFlow(period: HabitsPeriod, metric: HabitMetric) {
    val matrix = Array(7) { LongArray(5) }
    for (entry in period.total.entries) {
        matrix[entry.date.dayOfWeek.value - 1][entry.minuteOfDay?.div(360) ?: 4] +=
            if (metric == HabitMetric.VALUE) entry.total else 1L
    }
    val days = matrix.map { it.sum() }
    val slots = slotNames.indices.map { slot -> matrix.sumOf { it[slot] } }
    val sum = days.sum().toFloat()
    if (sum <= 0f) return
    val colors = listOf(0xFF377A68, 0xFFD4AB53, 0xFF6AB4A6, 0xFF9781CC, 0xFFD6748E, 0xFF6998CE, 0xFF926F60)
    val description = weekNames.indices.flatMap { day -> slotNames.indices.mapNotNull { slot ->
        matrix[day][slot].takeIf { it > 0L }?.let {
            "${weekNames[day]} · ${slotNames[slot]} · ${if (metric == HabitMetric.VALUE) formatMoney(it) else it.toString()}"
        }
    } }.joinToString("; ")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.height(182.dp), verticalArrangement = Arrangement.SpaceAround) {
            weekNames.forEach { Text(it, style = MaterialTheme.typography.labelSmall) }
        }
        Canvas(Modifier.weight(1f).height(182.dp).semantics { contentDescription = description }) {
            val maxBand = minOf(size.height / 7f / days.max().coerceAtLeast(1), size.height / 5f / slots.max().coerceAtLeast(1)) * .8f
            val left = days.mapIndexed { i, v -> size.height * (i + .5f) / 7 - v * maxBand / 2 }.toMutableList()
            val right = slots.mapIndexed { i, v -> size.height * (i + .5f) / 5 - v * maxBand / 2 }.toMutableList()
            val w = size.width
            matrix.forEachIndexed { day, flows ->
                flows.forEachIndexed { slot, weight ->
                    if (weight > 0L) {
                        val a = left[day]
                        val b = right[slot]
                        val h = weight * maxBand
                        val band = androidx.compose.ui.graphics.Path().apply {
                            moveTo(0f, a)
                            cubicTo(w * .48f, a, w * .52f, b, w, b)
                            lineTo(w, b + h)
                            cubicTo(w * .52f, b + h, w * .48f, a + h, 0f, a + h)
                            close()
                        }
                        drawPath(band, androidx.compose.ui.graphics.Color(colors[day]).copy(alpha = .8f))
                        left[day] = a + h
                        right[slot] = b + h
                    }
                }
            }
        }
        Column(Modifier.height(182.dp), verticalArrangement = Arrangement.SpaceAround) {
            slotNames.forEach { Text(it, style = MaterialTheme.typography.labelSmall) }
        }
    }
    fun peak(values: List<Long>, labels: List<String>): String =
        if (values.max() == 0L) "—" else labels.filterIndexed { i, _ -> values[i] == values.max() }.joinToString(" / ")
    OverviewLine("Dia de maior concentração", "", peak(days, weekNames))
    OverviewLine("Horário de maior concentração", "", peak(slots.take(4), slotNames.take(4)))
}

@Composable
private fun HabitTotals(day: HabitDay) {
    OverviewLine("Total", "", formatMoney(day.total))
    OverviewLine("Aquisições", "", day.count.toString())
    OverviewLine("Média", "", day.average?.let(::formatMoney) ?: "Sem aquisições")
}

@Composable
private fun HabitWeekdayProfile(period: HabitsPeriod, metric: HabitMetric) {
    val labels = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
    val values = LongArray(labels.size)
    period.days.forEach { (date, day) -> values[date.dayOfWeek.value - 1] += day.intensity(metric) }
    val peak = values.maxOrNull()?.coerceAtLeast(1) ?: 1L
    val accent = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outlineVariant
    Text(if (metric == HabitMetric.VALUE) "Valor por dia da semana" else "Compras por dia da semana",
        style = MaterialTheme.typography.titleSmall)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        labels.forEachIndexed { index, day ->
            val value = values[index]
            val measured = if (metric == HabitMetric.VALUE) formatMoney(value) else "$value compra(s)"
            Column(
                Modifier.weight(1f).semantics { contentDescription = "$day, $measured" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.fillMaxWidth().height(74.dp)) {
                    val x = size.width / 2
                    val inset = 5.dp.toPx()
                    val base = size.height - inset
                    drawLine(track, Offset(x, inset), Offset(x, base), strokeWidth = 1.dp.toPx())
                    if (value > 0L) {
                        val y = base - (value.toDouble() / peak).toFloat() * (base - inset)
                        drawLine(accent, Offset(x, base), Offset(x, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                        drawCircle(accent, radius = 4.dp.toPx(), center = Offset(x, y))
                    }
                }
                Text(day, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    val leaders = labels.filterIndexed { index, _ -> values[index] == peak }
    if (leaders.isNotEmpty()) {
        val highest = if (metric == HabitMetric.VALUE) formatMoney(peak) else "$peak compra(s)"
        Text("${leaders.joinToString(" / ")} · $highest", style = MaterialTheme.typography.labelMedium)
    }
}
