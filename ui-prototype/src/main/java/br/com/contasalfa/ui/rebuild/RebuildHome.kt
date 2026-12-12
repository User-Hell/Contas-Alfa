package br.com.contasalfa.ui.rebuild

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class SampleMonth(val income: Long, val fixed: Long, val daily: Long, val pending: Long, val saved: Long) {
    val real get() = income - fixed - daily
    val planned get() = real - pending
}
internal val samples = listOf(
    SampleMonth(65000, 0, 7900, 14000, 9000),
    SampleMonth(100000, 20000, 15000, 15000, 10000),
    SampleMonth(115000, 33000, 19000, 20000, 13000)
)
internal val presets = listOf("Essencial", "Bento", "Agenda", "Analítico")
internal val homeSections = listOf("Visão do mês", "Resumo Bento", "Agenda do mês", "Cartão e ritmo",
    "Limites do mês", "Próximos vencimentos", "Indicadores", "Agenda compacta", "Últimas movimentações")
internal fun defaultHomeSections(preset: Int): List<String> = when (preset) {
    1 -> listOf("Resumo Bento", "Limites do mês", "Próximos vencimentos")
    2 -> listOf("Agenda do mês", "Indicadores")
    3 -> listOf("Cartão e ritmo", "Limites do mês", "Agenda compacta", "Últimas movimentações")
    else -> listOf("Visão do mês", "Próximos vencimentos", "Limites do mês")
}
internal val paletteDark = listOf(Accent, Color(0xFF5AA9D6), Color(0xFFB18CF0), Income, Color(0xFF8A8F99), Warning)
internal val paletteBackgrounds = listOf(Night, Color(0xFF0A1218), Color(0xFF0F0B16),
    Color(0xFF0A120E), Color(0xFF101113), Color(0xFF130F08))
internal val kyuPortraits = listOf(R.drawable.kyu_normal, R.drawable.kyu_serio, R.drawable.kyu_decepcionado,
    R.drawable.kyu_olhos, R.drawable.kyu_serio)
internal val paletteNames = listOf("Original", "Oceano", "Ametista", "Floresta", "Grafite", "Âmbar")

@Composable internal fun RebuildTitle(title: String, back: () -> Unit, action: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = back) { Text("‹ Voltar") }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        action()
    }
}
@Composable internal fun RebuildScroll(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}
@Composable internal fun Plate(color: Color = MaterialTheme.colorScheme.surfaceContainer, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(color).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}
@Composable internal fun LineItem(label: String, value: String, tone: Color = MaterialTheme.colorScheme.onSurface) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, color = tone, softWrap = false, style = MaterialTheme.typography.bodyMedium)
    }
}
@Composable internal fun RebuildPills(items: List<String>, selected: Int, change: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        items.forEachIndexed { i, label -> FilterChip(selected == i, { change(i) }, { Text(label) }) }
    }
}
@Composable internal fun MonthLabel(month: YearMonth, step: (Long) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { step(-1) }) { Text("‹") }
        Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("pt-BR"))).replaceFirstChar { it.uppercase() })
        TextButton(onClick = { step(1) }) { Text("›") }
    }
}
@Composable internal fun Donut(values: List<Float>, colors: List<Color>, middle: String, modifier: Modifier = Modifier.size(95.dp)) {
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(6.dp)) {
            drawArc(track, -90f, 360f, false, style = Stroke(8.dp.toPx()))
            val sum = values.sum()
            if (sum > 0f) {
                var start = -90f
                values.forEachIndexed { i, v ->
                    val sweep = 360f * v / sum
                    if (sweep > 0) drawArc(colors[i % colors.size], start, sweep, false, style = Stroke(8.dp.toPx()))
                    start += sweep
                }
            }
        }
        Text(middle, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
    }
}
@Composable internal fun Meter(value: Float, tone: Color) {
    LinearProgressIndicator({ value.coerceIn(0f, 1f) }, Modifier.fillMaxWidth(), color = tone)
}
@Composable internal fun Trend(series: List<List<Float>>, colors: List<Color>, stepped: Boolean = false, dashed: Boolean = false) {
    val axis = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val all = series.flatten()
        val min = minOf(0f, all.minOrNull() ?: 0f)
        val max = maxOf(1f, all.maxOrNull() ?: 1f)
        fun y(v: Float) = size.height - (v - min) / (max - min) * (size.height - 8.dp.toPx())
        drawLine(axis, Offset(0f, y(0f)), Offset(size.width, y(0f)))
        series.forEachIndexed { index, values ->
            val color = colors[index % colors.size]
            val step = size.width / (values.size - 1).coerceAtLeast(1)
            values.zipWithNext().forEachIndexed { i, (a, b) ->
                val left = Offset(i * step, y(a))
                val right = Offset((i + 1) * step, y(b))
                val effect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(9f, 7f)) else null
                if (stepped) {
                    drawLine(color, left, Offset(right.x, left.y), 3.dp.toPx(), pathEffect = effect)
                    drawLine(color, Offset(right.x, left.y), right, 3.dp.toPx(), pathEffect = effect)
                } else drawLine(color, left, right, 3.dp.toPx(), pathEffect = effect)
            }
        }
    }
}
@Composable internal fun MonthGrid(month: YearMonth, day: Int, onDay: (Int) -> Unit, heat: Boolean = false) {
    val first = month.atDay(1).dayOfWeek.value % 7
    Row(Modifier.fillMaxWidth()) { "DSTQQSS".forEach { Text(it.toString(), Modifier.weight(1f), textAlign = TextAlign.Center, color = Muted) } }
    List(42) { it - first + 1 }.chunked(7).take((first + month.lengthOfMonth() + 6) / 7).forEach { week ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            week.forEach { date ->
                if (date !in 1..month.lengthOfMonth()) Spacer(Modifier.weight(1f))
                else {
                    val mark = when (date) { 4, 18 -> Income; 5, 12, 27 -> Warning; 8, 17, 22 -> Expense; else -> null }
                    val bg = if (day == date) MaterialTheme.colorScheme.primary else if (heat && mark != null) Accent.copy(alpha = .2f + date % 5 * .12f) else Color.Transparent
                    Column(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(10.dp)).background(bg).clickable { onDay(date) },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text(date.toString(), color = if (day == date) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                        if (!heat && mark != null) Box(Modifier.size(5.dp).clip(CircleShape).background(if (day == date) Night else mark))
                    }
                }
            }
        }
    }
}

@Composable internal fun DemoHome(preset: Int, menu: () -> Unit, theme: () -> Unit, open: (String) -> Unit, phrase: String, sections: List<String>, portrait: Int) {
    var index by remember { mutableIntStateOf(1) }
    var day by remember { mutableIntStateOf(12) }
    var waterfall by remember { mutableIntStateOf(4) }
    val month = YearMonth.of(2026, 12).plusMonths((index - 1).toLong())
    val record = samples.getOrNull(index)
    RebuildScroll {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = menu) { Text("☰", style = MaterialTheme.typography.titleLarge) }
            Box(Modifier.weight(1f)) { MonthLabel(month) { index += it.toInt() } }
            TextButton(onClick = theme) { Text("◐", style = MaterialTheme.typography.titleLarge) }
        }
        if (record == null) {
            Text("Nenhuma movimentação neste mês.")
        } else {
            val scheme = MaterialTheme.colorScheme
            Text(phrase, Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(16.dp))
                .background(scheme.surfaceContainer).padding(horizontal = 15.dp, vertical = 9.dp),
                style = MaterialTheme.typography.bodySmall)
            Box(Modifier.fillMaxWidth().height(213.dp), contentAlignment = Alignment.Center) {
                Image(painterResource(portrait), "Kyu", Modifier.size(166.dp).clip(CircleShape))
                Canvas(Modifier.size(206.dp)) {
                    val stroke = Stroke(8.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(scheme.surfaceContainerHigh, 150f, 240f, false, style = stroke)
                    drawArc(Income, 150f, 240f * (record.real.toFloat() / record.income).coerceIn(0f, 1f), false, style = stroke)
                }
            }
            Text("Saldo real", Modifier.align(Alignment.CenterHorizontally), color = scheme.onSurfaceVariant)
            Text(money(record.real), Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.displaySmall)
            Row(Modifier.fillMaxWidth()) {
                listOf("Receita" to "+", "Gasto" to "−", "Calendário" to "▦", "Limites" to "◔", "Fixos" to "◷")
                    .forEach { (label, glyph) ->
                        Column(Modifier.weight(1f).clickable { open(label) }.heightIn(min = 56.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(scheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                                Text(glyph, color = scheme.primary)
                            }
                            Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                        }
                    }
            }
            Plate {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("O mês em uma conta", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { open("Análises") }) { Text("Análises ›") }
                }
                val stages = listOf(0L to record.income, record.income to record.income - record.fixed,
                    record.income - record.fixed to record.income - record.fixed - record.pending,
                    record.income - record.fixed - record.pending to record.planned, 0L to record.planned)
                val labels = listOf("Entradas", "Fixos", "Aberto", "Dia a dia", "Previsto")
                Row(Modifier.fillMaxWidth()) {
                    stages.forEachIndexed { i, (from, to) ->
                        Column(Modifier.weight(1f).clickable { waterfall = i }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Canvas(Modifier.fillMaxWidth().height(100.dp)) {
                                fun y(v: Long) = size.height * (1 - v.toFloat() / record.income)
                                val barTop = minOf(y(from), y(to))
                                val tone = listOf(Income, Expense, Warning, Expense, Accent)[i]
                                drawRect(tone.copy(alpha = if (waterfall == i) 1f else .64f),
                                    Offset(size.width * .19f, barTop), Size(size.width * .62f, kotlin.math.abs(y(from) - y(to)).coerceAtLeast(2f)))
                                if (i < 4) drawLine(Muted, Offset(size.width * .81f, y(to)), Offset(size.width, y(to)),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f)))
                            }
                            Text(labels[i], style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                LineItem(labels[waterfall], money(stages[waterfall].second - stages[waterfall].first))
                TextButton(onClick = { open("Projeções") }) { Text("Quanto posso gastar?") }
            }
            sections.forEach { section ->
                when (section) {
                    "Agenda do mês" -> Plate {
                        Text(section, style = MaterialTheme.typography.titleMedium)
                        MonthGrid(month, day, { day = it })
                        LineItem("$day dez", if (day == 12) "Fatura Nubank" else "Sem compromissos")
                    }
                    "Indicadores" -> HomeMetrics(record)
                    "Resumo Bento", "Cartão e ritmo" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { Plate {
                            Text("Fatura")
                            if (section == "Cartão e ritmo") Donut(listOf(32f, 68f), listOf(Accent, Input), money(48000))
                            else Text(money(48000), style = MaterialTheme.typography.headlineSmall)
                        } }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Plate { Text("Disponível por dia"); Text(money(record.planned / 12)) }
                            Plate { Text("Fixos"); Meter(.4f, Income); Text("2 de 5 pagos") }
                        }
                    }
                    "Limites do mês" -> Plate {
                        Text(section, style = MaterialTheme.typography.titleMedium)
                        if (preset == 3) {
                            LineItem("Alimentação", "R$ 240 / R$ 300"); Meter(.8f, Accent)
                            LineItem("Transporte", "R$ 135 / R$ 300"); Meter(.45f, Income)
                        } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                            Donut(listOf(8f, 2f), listOf(Accent, Input), "Alimentação")
                            Donut(listOf(45f, 55f), listOf(Income, Input), "Transporte")
                        }
                        RouteRow("Ver limites") { open("Limites") }
                    }
                    "Próximos vencimentos", "Agenda compacta" -> Plate {
                        Text(section, style = MaterialTheme.typography.titleMedium)
                        LineItem("05 dez · Aluguel", "R$ 800"); LineItem("12 dez · Fatura", "R$ 480")
                        RouteRow("Ver calendário") { open("Calendário") }
                    }
                    "Últimas movimentações" -> Plate {
                        Text(section, style = MaterialTheme.typography.titleMedium)
                        LineItem("Mercado", "−R$ 86"); LineItem("Ônibus", "−R$ 12")
                    }
                    else -> Plate {
                        Text(section, style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Donut(listOf(86f, 12f, 200f, 52f), listOf(Accent, Income, Warning, Expense), money(record.fixed + record.daily))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                listOf("Previsto" to record.planned, "Em aberto" to record.pending, "Guardado" to record.saved).forEach { (label, value) ->
                                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(scheme.surfaceContainerHigh).padding(6.dp)) {
                                        LineItem(label, money(value))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable private fun HomeMetrics(record: SampleMonth) {
    listOf(listOf("Cartões" to money(48000), "Limite restante" to money(39500)),
        listOf("Fixos em aberto" to money(record.pending), "Por dia" to money(record.planned / 12))).forEach { entries ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            entries.forEach { (name, value) -> Box(Modifier.weight(1f)) { Plate { Text(name, color = Muted); Text(value) } } }
        }
    }
}
