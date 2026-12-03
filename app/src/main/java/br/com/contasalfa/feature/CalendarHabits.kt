package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
}

internal data class HabitsPeriod(val days: Map<LocalDate, HabitDay>, val total: HabitDay, val streak: Int)

internal fun calendarHabits(
    acquisitions: List<AcquisitionEntry>,
    start: LocalDate,
    endExclusive: LocalDate,
    today: LocalDate,
    smallLimit: Long?,
): HabitsPeriod {
    val eligible = acquisitions.filter {
        !it.reversed && it.date >= start && it.date < endExclusive && it.date <= today
    }.distinctBy { it.id }.filter { smallLimit == null || it.total <= smallLimit }
    val ordered = eligible.groupBy { it.date }.toSortedMap()
    var streak = 0
    var run = 0
    var previous: LocalDate? = null
    ordered.keys.forEach { date ->
        run = if (previous?.plusDays(1) == date) run + 1 else 1
        streak = maxOf(streak, run)
        previous = date
    }
    return HabitsPeriod(ordered.mapValues { HabitDay(it.value) }, HabitDay(eligible), streak)
}

@Composable
internal fun CalendarHabits(
    repository: ShoppingRepository,
    start: LocalDate,
    endExclusive: LocalDate,
    today: LocalDate,
    selected: LocalDate,
    grid: @Composable (Map<LocalDate, Long>, HabitMetric, Boolean) -> Unit,
) {
    val acquisitions by remember(repository) {
        repository.observeAcquisitions().map { records ->
            val decoded = records.mapNotNull(::decodeAcquisition)
            decoded to (records.size - decoded.size)
        }.flowOn(Dispatchers.Default)
    }.collectAsStateWithLifecycle(null)
    var metricName by rememberSaveable { mutableStateOf(HabitMetric.VALUE.name) }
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
    val habits = key(data, start, endExclusive, today, limited, thresholdCents) {
        val result by produceState<HabitsPeriod?>(initialValue = null) {
            if (data != null && (!limited || thresholdCents != null)) {
                value = withContext(Dispatchers.Default) {
                    calendarHabits(data.first, start, endExclusive, today, thresholdCents.takeIf { limited })
                }
            }
        }
        result
    }
    SectionCard {
        Text("Hábitos de consumo", style = MaterialTheme.typography.titleMedium)
        Text("Aquisições registradas em Compras, na data da aquisição.")
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            HabitMetric.entries.take(2).forEach { option ->
                androidx.compose.material3.FilterChip(
                    selected = metric == option, onClick = { metricName = option.name }, label = { Text(option.label) },
                )
            }
        }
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
        if (data == null) Text("Carregando aquisições…")
        if (data != null && data.second > 0) Text("${data.second} registro(s) incompatível(is) com a leitura.")
        if (limited && thresholdCents == null) Text("Informe o valor máximo para calcular a frequência de pequenos gastos.")
        if (habits != null) {
            HabitTotals(habits.total)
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
                if (day.entries.isEmpty()) Text("Nenhuma aquisição registrada neste dia.")
                day.entries.sortedBy { it.title }.forEach { entry ->
                    OverviewLine(entry.title, if (entry.recorded) "" else "Só histórico", formatMoney(entry.total))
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

@Composable
private fun HabitTotals(day: HabitDay) {
    OverviewLine("Total", "", formatMoney(day.total))
    OverviewLine("Aquisições", "", day.count.toString())
    OverviewLine("Média", "", day.average?.let(::formatMoney) ?: "Sem aquisições")
}
