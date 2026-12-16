package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.contasalfa.finance.InsightSpendingDay
import br.com.contasalfa.finance.MonthlyInsights
import br.com.contasalfa.finance.RecordedSpendingComparison
import br.com.contasalfa.finance.SpendingCategoryChange
import br.com.contasalfa.finance.formatMoney
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val spendingLocale = Locale.forLanguageTag("pt-BR")
private val spendingDateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private const val spendingPageSize = 8

@Composable
internal fun InsightSpendingPatterns(
    insights: MonthlyInsights,
    comparison: RecordedSpendingComparison?,
    onOpenSpendingDay: (LocalDate, String) -> Unit,
) {
    if (insights.dailySpending.any { it.count > 0 }) FinanceCard {
        Text("Saídas registradas", style = MaterialTheme.typography.labelMedium)
        Text(formatMoney(insights.dailySpending.sumOf { it.cents }), style = MaterialTheme.typography.headlineMedium)
        Text("${insights.dailySpending.sumOf { it.count }} lançamentos", style = MaterialTheme.typography.bodySmall)
    }
    SpendingHeatmap(insights.dailySpending, onOpenSpendingDay)
    RecordedSpendingChanges(comparison)
}

@Composable
private fun SpendingHeatmap(
    days: List<InsightSpendingDay>,
    onOpenSpendingDay: (LocalDate, String) -> Unit,
) {
    if (days.isEmpty()) return
    val key = days.first().date.toString()
    var mode by rememberSaveable(key) { mutableIntStateOf(0) }
    var selectedDate by rememberSaveable(key) { mutableStateOf<String?>(null) }
    var page by rememberSaveable(key, selectedDate) { mutableIntStateOf(0) }
    val selectedDay = days.firstOrNull { it.date.toString() == selectedDate }
    fun metric(day: InsightSpendingDay): Long = if (mode == 0) day.cents else day.count.toLong()
    val max = days.maxOf(::metric).coerceAtLeast(1L)
    val padding = days.first().date.dayOfWeek.value - 1
    val cells = List<InsightSpendingDay?>(padding) { null } + days

    FinanceCard {
        Text("Quando você gasta", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("Saídas registradas de ${days.first().date.format(spendingDateFormat)} a ${days.last().date.format(spendingDateFormat)}.")
        AlfaSegments(listOf("Por valor", "Por frequência"), mode) { mode = it }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf("S", "T", "Q", "Q", "S", "S", "D").forEach { day ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text(day) }
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(7) { column ->
                    val day = week.getOrNull(column)
                    if (day == null) {
                        Box(Modifier.weight(1f))
                    } else {
                        val active = day == selectedDay
                        val intensity = (metric(day).toDouble() / max).toFloat().coerceIn(0f, 1f)
                        val description = "${day.date.format(spendingDateFormat)}, ${formatMoney(day.cents)}, ${day.count} saídas"
                        val colors = MaterialTheme.colorScheme
                        val tint = when {
                            active -> colors.primaryContainer
                            intensity > 0f -> colors.tertiary.copy(alpha = 0.12f + 0.38f * intensity)
                            else -> colors.surfaceVariant
                        }
                        Surface(
                            modifier = Modifier.weight(1f).aspectRatio(1f)
                                .semantics { selected = active; contentDescription = description }
                                .clickable(role = Role.Button) { selectedDate = day.date.toString() },
                            color = tint,
                            contentColor = if (active) colors.onPrimaryContainer else colors.onSurface,
                            shape = MaterialTheme.shapes.small,
                            border = if (active) androidx.compose.foundation.BorderStroke(1.dp, colors.primary) else null,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(day.date.dayOfMonth.toString(), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
        Text("Sem saídas · intensidade até ${if (mode == 0) formatMoney(days.maxOf { it.cents }) else "${days.maxOf { it.count }} saídas"}",
            style = MaterialTheme.typography.labelSmall)
        if (selectedDay != null) {
            Text(
                "${selectedDay.date.format(spendingDateFormat)} · ${formatMoney(selectedDay.cents)} · ${selectedDay.count} saídas",
                style = MaterialTheme.typography.titleSmall,
            )
            val categories = selectedDay.categories
            val visiblePage = boundedSpendingPage(page, categories.size)
            categories.spendingPage(visiblePage).forEach { category ->
                TextButton(onClick = { onOpenSpendingDay(selectedDay.date, category.category) }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(category.category, style = MaterialTheme.typography.bodyMedium)
                            Text("${category.count} saídas", style = MaterialTheme.typography.labelSmall)
                        }
                        Text(formatMoney(category.cents), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
            SpendingPageControls(visiblePage, categories.size) { page = it }
        }
    }
}

@Composable
private fun RecordedSpendingChanges(comparison: RecordedSpendingComparison?) {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    FinanceCard {
        Text("O que mudou?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (comparison == null) {
            Text("A comparação precisa de duas competências consecutivas encerradas com movimentação registrada.")
            return@FinanceCard
        }
        Text("Saídas registradas · competência anterior e atual")
        Text("${formatMoney(comparison.previousTotal)} → ${formatMoney(comparison.currentTotal)}")
        if (comparison.categories.isEmpty()) {
            Text("As duas competências tiveram receitas registradas e nenhuma saída.")
            return@FinanceCard
        }
        Text("Variação total: ${signedCurrency(comparison.difference)} · ${percentageLabel(comparison.percentage)}")
        AlfaSegments(listOf("Em reais", "Em porcentagem"), mode) { mode = it }

        val changes = comparison.categories
        fun metric(change: SpendingCategoryChange) =
            if (mode == 0) change.difference.toDouble() else change.percentage
        val scale = remember(changes, mode) { changes.maxOf { abs(metric(it) ?: 0.0) }.coerceAtLeast(1.0) }
        val visiblePage = boundedSpendingPage(page, changes.size)
        val selected = changes.firstOrNull { it.category == selectedCategory }
        changes.spendingPage(visiblePage).forEach { change ->
            val active = selected == change
            val value = metric(change)
            val label = if (mode == 0) signedCurrency(change.difference) else percentageLabel(value)
            TextButton(onClick = { selectedCategory = change.category.takeUnless { active } }) {
                Text("${change.category} · $label", modifier = Modifier.semantics { this.selected = active })
            }
            SpendingDivergentBar(value, scale)
        }
        SpendingPageControls(visiblePage, changes.size) { page = it }
        if (selected != null) {
            Text("${selected.category} · ${formatMoney(selected.previous)} → ${formatMoney(selected.current)}")
        }
        Text("Frequência e valor médio", style = MaterialTheme.typography.titleSmall)
        val before = comparison.previous.recordedExpenses
        val after = comparison.current.recordedExpenses
        Text("$before → $after saídas")
        Text("Valor médio: ${averageLabel(comparison.previousAverage)} → ${averageLabel(comparison.currentAverage)}")
    }
}

@Composable
private fun SpendingDivergentBar(value: Double?, maximum: Double) {
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(12.dp).padding(horizontal = 8.dp)) {
        val center = size.width / 2
        drawLine(colors.outline, Offset(center, 0f), Offset(center, size.height), strokeWidth = 1.dp.toPx())
        if (value != null) {
            if (value == 0.0) {
                drawCircle(colors.outline, radius = 2.dp.toPx())
            } else {
                val edge = center + (value / maximum).coerceIn(-1.0, 1.0).toFloat() * center
                drawLine(
                    if (value < 0) colors.tertiary else colors.error,
                    Offset(center, size.height / 2), Offset(edge, size.height / 2), strokeWidth = 5.dp.toPx(),
                )
            }
        }
    }
}

private fun boundedSpendingPage(page: Int, count: Int) =
    page.coerceIn(0, (count - 1).coerceAtLeast(0) / spendingPageSize)

private fun <T> List<T>.spendingPage(page: Int): List<T> {
    val start = page * spendingPageSize
    return subList(start, (start + spendingPageSize).coerceAtMost(size))
}

@Composable
private fun SpendingPageControls(page: Int, count: Int, onChange: (Int) -> Unit) {
    if (count <= spendingPageSize) return
    Row {
        TextButton(onClick = { onChange(page - 1) }, enabled = page > 0) { Text("Categorias anteriores") }
        TextButton(onClick = { onChange(page + 1) }, enabled = (page + 1) * spendingPageSize < count) {
            Text("Mais categorias")
        }
    }
}

private fun signedCurrency(cents: Long): String =
    if (cents > 0L) "+${formatMoney(cents)}" else formatMoney(cents)

private fun percentageLabel(value: Double?): String =
    value?.let { String.format(spendingLocale, "%+.1f%%", it) } ?: "Sem base percentual"

private fun averageLabel(cents: Long?): String = cents?.let { formatMoney(it) } ?: "Indisponível"
