package br.com.contasalfa.ui.rebuild

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.YearMonth

private val categories = listOf("Alimentação", "Transporte", "Lazer", "Outros")
private val categoryColors = listOf(Accent, Income, Expense, Warning)
private val spending = listOf(14000L, 9000L, 10000L, 2000L)
private val monthsPt = listOf("Jan", "Fev", "Mar", "Abr", "Mai", "Jun", "Jul", "Ago", "Set", "Out", "Nov", "Dez")

@Composable internal fun Segments(values: List<Long>, colors: List<Color>) {
    Row(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(8.dp)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        values.forEachIndexed { i, n -> if (n > 0) Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(colors[i % colors.size])) }
    }
}
@Composable private fun Columns(values: List<Long>, labels: List<String>, selected: Int, onSelect: (Int) -> Unit,
    colors: List<Color> = listOf(Income)) {
    val upper = (values.maxOrNull() ?: 1).coerceAtLeast(1)
    val lower = (values.minOrNull() ?: 0).coerceAtMost(0)
    Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        values.forEachIndexed { i, amount ->
            Column(Modifier.weight(1f).fillMaxHeight().clickable { onSelect(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.fillMaxWidth().weight(1f)) {
                    fun y(n: Long) = size.height * (upper - n) / (upper - lower)
                    val axis = y(0)
                    drawLine(Muted.copy(alpha = .5f), Offset(0f, axis), Offset(size.width, axis))
                    val barY = y(amount)
                    val tone = if (amount < 0) Expense else colors[i % colors.size]
                    drawRoundRect(tone.copy(alpha = if (selected == i) 1f else .50f), Offset(size.width * .14f, minOf(axis, barY)),
                        Size(size.width * .72f, kotlin.math.abs(axis - barY).coerceAtLeast(1f)),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
                }
                Text(labels[i], maxLines = 1, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable internal fun DemoCalendar(back: () -> Unit, open: (String) -> Unit) {
    var month by remember { mutableStateOf(YearMonth.of(2026, 12)) }
    var day by remember { mutableIntStateOf(12) }
    var mode by remember { mutableIntStateOf(0) }
    var heat by remember { mutableIntStateOf(0) }
    var period by remember { mutableIntStateOf(0) }
    val modes = listOf("Agenda", "Fluxo financeiro", "Hábitos de consumo", "Projeções")
    val events = mapOf(4 to ("Salário" to 100000L), 5 to ("Aluguel" to -80000L), 8 to ("Mercado" to -8600L),
        12 to ("Fatura Nubank" to -48000L), 17 to ("Transporte" to -2600L))
    RebuildScroll {
        RebuildTitle("Calendário", back)
        MonthLabel(month) { month = month.plusMonths(it); day = day.coerceAtMost(month.lengthOfMonth()) }
        if (month == YearMonth.of(2026, 12)) {
            when (mode) {
                0 -> Plate { Text("Panorama do mês"); LineItem("Receitas recebidas", "R$ 1.000"); LineItem("Contas em aberto", "R$ 990"); Meter(.4f, Income) }
                1 -> Plate { LineItem("Entradas", "R$ 1.000", Income); LineItem("Saídas", "R$ 350", Expense) }
                2 -> Plate(Color(0xFF232A42)) { Text("Hábitos de consumo", color = Ink); LineItem("Total de compras", "R$ 640", Accent); LineItem("Quantidade", "14", Ink) }
                else -> Plate { Text("Saldo após compromissos conhecidos"); Text(money(136000), style = MaterialTheme.typography.headlineMedium)
                    LineItem("Receitas previstas", "R$ 1.000", Income); LineItem("Obrigações", "R$ 990", Warning)
                    LineItem("Saldo inicial de referência", "R$ 1.350") }
            }
        }
        modes.chunked(2).forEachIndexed { row, labels ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                labels.forEachIndexed { col, name ->
                    val i = row * 2 + col
                    val shape = RoundedCornerShape(13.dp)
                    Box(Modifier.weight(1f).heightIn(min = 43.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .then(if (mode == i) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
                        .clickable { mode = i }.padding(8.dp), contentAlignment = Alignment.Center) {
                        Text(name, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                            color = if (mode == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        if (mode == 2) RebuildPills(listOf("Valor", "Frequência", "Pequenos gastos"), heat) { heat = it }
        Plate {
            MonthGrid(month, day, { day = it }, heat = mode == 2)
            if (mode == 0) Text("● Receita   ● Pendente   ● Gasto   ● Aporte", color = Muted, style = MaterialTheme.typography.labelSmall)
        }
        if (month != YearMonth.of(2026, 12)) Text("Nenhum evento neste mês.")
        else when (mode) {
            0 -> Plate {
                Text("$day dez", style = MaterialTheme.typography.titleMedium)
                events[day]?.let { (title, amount) -> RouteRow(title, money(kotlin.math.abs(amount))) {
                    open(if (day == 12) "Cartões" else if (day == 5) "Fixos" else "Extrato")
                } } ?: Text("Sem compromissos neste dia.", color = Muted)
                RouteRow("Próximos compromissos", "Aluguel · 05 dez") { day = 5 }
            }
            1 -> Plate {
                Trend(listOf(listOf(0f, 1000f, 950f, 700f, 650f)), listOf(Income), stepped = true)
                LineItem("Resultado acumulado", money(65000)); Text("Acumulado não é saldo livre.", color = Muted)
                RouteRow("Abrir Extrato") { open("Extrato") }
            }
            2 -> Plate {
                LineItem("$day dez", if (day == 12) money(if (heat == 2) 2600 else 8600) else "Sem compras")
                if (day == 12) { LineItem("Alimentação", "R$ 60"); LineItem("Transporte", "R$ 26") }
                RouteRow("Explorar hábitos de consumo") { open("Análises") }
            }
            else -> Plate {
                Trend(listOf(listOf(1350f, 2350f, 1550f, 1430f, 1360f)), listOf(Accent), stepped = true, dashed = true)
                Text("Concentração de compromissos")
                RebuildPills(List(5) { "Semana ${it + 1}" }, period) { period = it }
                val obligations = listOf(80000L, 12000L, 7000L, 0, 0)
                LineItem("Vencimentos neste intervalo", money(obligations[period]))
                RouteRow("Abrir datas e compromissos") { open("Fixos") }
            }
        }
    }
}

@Composable internal fun DemoAnalysis(diagnostic: Boolean, back: () -> Unit, open: (String) -> Unit) {
    var page by remember { mutableIntStateOf(if (diagnostic) 3 else 0) }
    var category by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(5) }
    var day by remember { mutableIntStateOf(12) }
    val pages = listOf("Central", "Gastos", "Evolução", "Diagnóstico")
    val months = monthsPt.takeLast(6)
    val series = listOf(58000L, 62000, 55000, 67000, 58000, 65000)
    RebuildScroll {
        RebuildTitle(if (page == 0) "Análises" else listOf("", "Análise de gastos", "Evolução financeira", "Diagnóstico")[page], back)
        RebuildPills(pages, page) { page = it }
        when (page) {
            0 -> {
                Text("Dezembro 2026", Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.titleMedium)
                Plate(Color(0xFF1D302C)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Resultado realizado", color = Income)
                            Text("+${money(65000)}", color = Ink, style = MaterialTheme.typography.headlineMedium)
                        }
                        Donut(listOf(65f, 35f), listOf(Income, Color(0xFF2F4A44)), "65%", Modifier.size(65.dp))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) { Text("Entradas", color = Muted); Text("R$ 1.000", color = Ink) }
                        Column(Modifier.weight(1f)) { Text("Saídas", color = Muted); Text("R$ 350", color = Ink) }
                    }
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Night).padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Destino das receitas", color = Muted)
                        Segments(listOf(350L, 150, 100, 400), listOf(Expense, Warning, Accent, Income))
                        LineItem("Despesas realizadas", "R$ 350", Ink); LineItem("Compromissos em aberto", "R$ 150", Ink)
                        LineItem("Dinheiro reservado", "R$ 100", Ink); LineItem("Saldo livre previsto", "R$ 400", Ink)
                    }
                }
                Text("Seu desempenho", style = MaterialTheme.typography.titleMedium)
                listOf(listOf("Resultado" to "R$ 650", "Despesas" to "R$ 350"), listOf("Receitas" to "R$ 1.000", "Taxa de resultado" to "65%")).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (name, value) -> Box(Modifier.weight(1f)) { Plate { Text(name, color = Muted); Text(value) } } }
                    }
                }
                Plate {
                    Text("Evolução financeira")
                    Columns(series, months, selected, { selected = it })
                    LineItem(months[selected], money(series[selected]))
                }
                Plate { RouteRow("Próximos meses", "Projeções ›") { open("Projeções") }
                    Columns(listOf(65000L, 21000, -8000, 32000), monthsPt.take(4), -1, {}) }
                RouteRow("Simulador") { open("Simulador") }
            }
            1 -> {
                Plate { Text("Despesas realizadas"); Text(money(spending.sum()), style = MaterialTheme.typography.headlineMedium)
                    LineItem("Mês anterior", "R$ 380"); LineItem("Este mês", "R$ 350"); LineItem("Movimentações", "14 · média R$ 25") }
                Plate {
                    Text("Onde você gasta", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Donut(spending.map(Long::toFloat), categoryColors, money(spending[category]))
                        Column(Modifier.weight(1f)) { categories.forEachIndexed { i, name ->
                            RouteRow(name, money(spending[i])) { category = i }
                        } }
                    }
                }
                Plate { Text("Quando você gasta"); MonthGrid(YearMonth.of(2026, 12), day, { day = it }, heat = true)
                    LineItem("$day dez", if (day == 12) "R$ 86 · 2 lançamentos" else "—") }
                Plate {
                    Text("Natureza das despesas")
                    val blocks = listOf("Avulsos" to 50L, "Fixos" to 32L, "Parcelas" to 18L)
                    Row(Modifier.fillMaxWidth().height(76.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        blocks.forEachIndexed { i, (title, value) -> Box(Modifier.weight(value.toFloat()).fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp)).background(categoryColors[i]), contentAlignment = Alignment.Center) {
                            Text("$title\n$value%", color = Night, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
                        } }
                    }
                }
                Plate { Text("O que mudou?"); Columns(listOf(-4000L, 0, 2000, -1000), listOf("Alim.", "Transp.", "Lazer", "Outros"), category, { category = it })
                    LineItem("Nov → Dez", "−R$ 30") }
            }
            2 -> Plate {
                Text("Resultado acumulado"); Text(money(series.sum()), style = MaterialTheme.typography.headlineMedium)
                Trend(listOf(series.map(Long::toFloat), series.map { 100000f }, series.map { 100000f - it }), listOf(Income, Accent, Expense))
                Text("Trajetória financeira"); Columns(series, months, selected, { selected = it })
                LineItem("Resultado em ${months[selected]}", money(series[selected]))
            }
            else -> {
                Plate { Text("O que merece sua atenção", style = MaterialTheme.typography.titleMedium)
                    RouteRow("Lazer acima do limite", "125%") { open("Limites") }
                    RouteRow("Compromisso temporário", "Abril") { open("Projeções") } }
                Plate { Text("Hábitos de consumo")
                    Columns(spending, listOf("Alim.", "Transp.", "Lazer", "Outros"), category, { category = it }, categoryColors)
                    LineItem(categories[category], money(spending[category]))
                    RouteRow("Ver no calendário") { open("Calendário") } }
            }
        }
    }
}

private data class FutureMonth(val income: Long, val fixed: Long, val credit: Long, val everyday: Long, val saving: Long) {
    val used get() = fixed + credit + everyday + saving
    val result get() = income - used
}
private val forecast = List(12) { i ->
    FutureMonth(if (i == 3) 100000 else 130000, 80000,
        if (i < 4) 28000 else if (i < 9) 20000 else 8000, if (i == 3) 0 else 15000, 0)
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun DemoProjection(simulator: Boolean, back: () -> Unit, open: (String) -> Unit) {
    var horizon by remember { mutableIntStateOf(1) }
    var selected by remember { mutableIntStateOf(0) }
    var scenario by remember { mutableIntStateOf(0) }
    var composition by remember { mutableIntStateOf(0) }
    var bucket by remember { mutableIntStateOf(0) }
    var assumption by remember { mutableStateOf(false) }
    var income by remember { mutableStateOf("") }
    var margin by remember { mutableStateOf("100") }
    var hypothesis by remember { mutableStateOf(false) }
    var hypothesisValue by remember { mutableStateOf("1200") }
    var hypothesisType by remember { mutableIntStateOf(0) }
    var accepted by remember { mutableStateOf(listOf(120000L, 30000L)) }
    var enabled by remember { mutableStateOf(setOf(0, 1)) }
    var criterion by remember { mutableIntStateOf(0) }
    var saved by remember { mutableStateOf(false) }
    val count = listOf(3, 6, 12)[horizon]
    val data = forecast.take(count).map { month ->
        val base = if (income.isBlank()) month else month.copy(income = demoCents(income))
        when (scenario) {
            1 -> base.copy(everyday = base.everyday + demoCents(margin))
            2 -> base.copy(everyday = 0, saving = 0)
            else -> base
        }
    }
    val result = data.map { it.result }
    val original = forecast.map { it.result }
    val impact = original.mapIndexed { index, value -> value - accepted.withIndex().filter { it.index in enabled }.sumOf { (i, cents) ->
        if (i == 0 && index < 6) cents / 6 + if (index == 5) cents % 6 else 0L else if (index == i) cents else 0L
    } }
    RebuildScroll {
        RebuildTitle(if (simulator) "Simulador" else "Horizonte financeiro", back) {
            if (!simulator) TextButton(onClick = { assumption = true }) { Text("Premissas") }
        }
        if (simulator) {
            Plate(Color(0xFF242638)) {
                Text("Notebook novo", style = MaterialTheme.typography.titleLarge, color = Ink)
                Text("Cenário em edição", color = Muted)
                LineItem("Original", money(original.sum()), Ink); LineItem("Simulado", money(impact.sum()), Ink)
                LineItem("Impacto em 12 meses", money(impact.sum() - original.sum()), Expense)
                Text("Isolado dos registros reais.", color = Muted)
            }
            Plate {
                RouteRow("Hipóteses", "+ Adicionar") { hypothesis = true }
                accepted.forEachIndexed { i, amount ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (i == 0) "Compra do notebook" else if (i == 1) "Imprevisto" else "Hipótese ${i + 1}")
                            Text(money(amount), color = Muted)
                        }
                        Switch(i in enabled, { enabled = if (it) enabled + i else enabled - i })
                    }
                }
            }
            Plate {
                Text("Impacto financeiro")
                RebuildPills(listOf("Mensal", "Acumulado"), criterion) { criterion = it }
                val lines = listOf(original, impact).map { line ->
                    (if (criterion == 1) line.runningReduce(Long::plus) else line).map(Long::toFloat)
                }
                Trend(lines, listOf(Accent, Expense))
                LineItem("Diferença no horizonte", money(impact.sum() - original.sum()))
            }
            Plate {
                Text("Pressão sobre o orçamento"); LineItem("Meses deficitários", impact.count { it < 0 }.toString())
                Columns(impact.take(6), monthsPt.take(6), selected, { selected = it })
                LineItem("Menor margem", money(impact.min()))
            }
            Button(onClick = { saved = true }, modifier = Modifier.fillMaxWidth()) { Text(if (saved) "Cenário salvo na demonstração" else "Salvar cenário") }
        } else {
            RebuildPills(listOf("3 meses", "6 meses", "12 meses"), horizon) { horizon = it; selected = 0 }
            Text("Jan a ${monthsPt[count - 1]} 2027", color = Muted)
            Plate(Color(0xFF22273A)) {
                Text("Resultado livre projetado acumulado", color = Muted)
                Text(money(result.sum()), style = MaterialTheme.typography.headlineMedium, color = Ink)
                Trend(listOf(result.runningReduce(Long::plus).map(Long::toFloat)), listOf(Accent), dashed = true)
                LineItem("Média mensal", money(result.average().toLong()), Ink)
                LineItem("Meses deficitários", result.count { it < 0 }.toString(), Ink)
                Text("Não é saldo disponível.", color = Muted)
            }
            listOf("Planejado" to "Plano mensal", "Prudente" to "Margem de imprevistos configurável",
                "Somente compromissos" to "Parcial, não é dinheiro livre").forEachIndexed { i, (title, subtitle) ->
                val shape = RoundedCornerShape(15.dp)
                Row(Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
                    .then(if (i == scenario) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
                    .clickable { scenario = i }.padding(11.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box(Modifier.size(33.dp).clip(RoundedCornerShape(9.dp)).background(Input), contentAlignment = Alignment.Center) {
                        Text(listOf("▤", "◇", "◷")[i], color = MaterialTheme.colorScheme.primary)
                    }
                    Column { Text(title, style = MaterialTheme.typography.titleSmall); Text(subtitle, color = Muted, style = MaterialTheme.typography.labelMedium) }
                }
            }
            Plate {
                Text("Trajetória prevista")
                RebuildPills(listOf("Resultado", "Composição"), composition) { composition = it }
                if (composition == 0) Columns(result, monthsPt.take(count), selected, { selected = it })
                else {
                    RebuildPills(monthsPt.take(count), selected) { selected = it }
                    val month = data[selected]
                    SankeyDemo(month)
                    LineItem("Receitas", money(month.income), Income)
                    if (month.result < 0) LineItem("Déficit", money(-month.result), Expense)
                }
                LineItem(monthsPt[selected], money(result[selected]), if (result[selected] < 0) Expense else Income)
            }
            Plate {
                Text("Liberação de compromissos")
                Trend(listOf(data.map { (it.fixed + it.credit).toFloat() }), listOf(Income), stepped = true)
                LineItem("Notebook", "até mar"); Segments(List(count) { 1L }, List(count) { if (it < 3) Accent else Input })
                LineItem("Celular", "até set"); Segments(List(count) { 1L }, List(count) { if (it < 9) Income else Input })
            }
            Plate { Text("Margem para novos gastos"); Columns(result, monthsPt.take(count), selected, { selected = it })
                LineItem("Menor margem", money(result.min())); RouteRow("Simular compromisso") { open("Simulador") } }
            Plate { Text("Economia projetada"); RebuildPills(listOf("Metas", "Reserva"), bucket) { bucket = it }
                val start = if (bucket == 0) 180000L else 360000L
                val deposits = result.map { it.coerceIn(0, 45000L) }
                val path = (listOf(start) + deposits.runningFold(start, Long::plus).drop(1)).map(Long::toFloat)
                Trend(listOf(path), listOf(Income), dashed = true)
                LineItem("Saldo inicial", money(start))
                LineItem("Aportes na margem", money(deposits.sum())) }
            Plate {
                Text("Comprometimento da renda")
                Trend(listOf(data.map { if (it.income > 0) it.used * 100f / it.income else 0f }), listOf(Accent))
                val chosen = data[selected]
                LineItem("Mês", if (chosen.income == 0L) "—" else "${chosen.used * 100 / chosen.income}%")
            }
            Plate { Text("Corredor de cenários"); Trend(listOf(result.map { it + 15000f }, result.map(Long::toFloat),
                result.map { it - 10000f }), listOf(Income, Accent, Warning)); Text("Econômico · Planejado · Prudente") }
        }
    }
    if (assumption || hypothesis) ModalBottomSheet(onDismissRequest = { assumption = false; hypothesis = false }) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (assumption) {
                Text("Premissas da projeção", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(income, { income = it }, Modifier.fillMaxWidth(), label = { Text("Receita mensal · em branco usa o plano") })
                OutlinedTextField(margin, { margin = it }, Modifier.fillMaxWidth(), label = { Text("Margem para imprevistos") })
                Text("Hipóteses válidas só para a projeção.")
                Button(onClick = { assumption = false }) { Text("Aplicar premissas") }
            } else {
                Text("Adicionar hipótese", style = MaterialTheme.typography.titleLarge)
                RebuildPills(listOf("Compra", "Imprevisto", "Despesa"), hypothesisType) { hypothesisType = it }
                OutlinedTextField(hypothesisValue, { hypothesisValue = it }, Modifier.fillMaxWidth(), label = { Text("Valor") })
                Button(onClick = {
                    enabled = enabled + accepted.size
                    accepted = accepted + demoCents(hypothesisValue)
                    hypothesis = false
                }, enabled = demoCents(hypothesisValue) > 0 && accepted.size < 12) { Text("Adicionar ao cenário") }
            }
        }
    }
}

@Composable private fun SankeyDemo(month: FutureMonth) {
    val flows = listOf(month.fixed, month.credit, month.everyday, month.saving, month.result.coerceAtLeast(0))
    val labels = listOf("Fixos", "Cartões", "Cotidiano", "Aportes", "Margem")
    val tones = listOf(Warning, Accent, Expense, Color(0xFFC4A9E8), Income)
    val sum = flows.sum().coerceAtLeast(1)
    Canvas(Modifier.fillMaxWidth().height(115.dp)) {
        var start = 0f
        var right = 0f
        flows.forEachIndexed { index, amount ->
            if (amount > 0) {
                val pathHeight = .78f * size.height * amount / sum
                val x = size.width
                val path = Path().apply {
                    moveTo(0f, start); cubicTo(x * .42f, start, x * .56f, right, x, right)
                    lineTo(x, right + pathHeight)
                    cubicTo(x * .56f, right + pathHeight, x * .42f, start + pathHeight, 0f, start + pathHeight)
                    close()
                }
                drawPath(path, tones[index].copy(alpha = .7f))
                start += pathHeight
                right += pathHeight + 4.dp.toPx()
            }
        }
        if (month.result < 0) {
            val deficitHeight = .78f * size.height * -month.result / sum
            drawRect(Expense, Offset(0f, start - deficitHeight), Size(4.dp.toPx(), deficitHeight))
        }
    }
    flows.forEachIndexed { i, amount -> if (amount != 0L) LineItem(labels[i], money(amount), tones[i]) }
}
