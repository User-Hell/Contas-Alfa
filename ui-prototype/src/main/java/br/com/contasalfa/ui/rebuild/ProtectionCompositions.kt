package br.com.contasalfa.ui.rebuild

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

private data class GoalSample(val name: String, val balance: Long, val target: Long, val glyph: String, val color: Color,
    val monthly: String = "", val date: String = "", val priority: Int = 1)
private val goalsFixture = listOf(
    GoalSample("Impressora 3D", 75000, 250000, "▣", Accent),
    GoalSample("Computador", 45000, 320000, "▰", Expense),
    GoalSample("Viagem", 60000, 150000, "✦", Warning),
)
private val rounded = RoundedCornerShape(22.dp)

@Composable
private fun ProtectionHeader(title: String, back: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = back) { Text("‹ Voltar") }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
internal fun GoalsComposition(back: () -> Unit) {
    var goals by remember { mutableStateOf(goalsFixture) }
    var selection by remember { mutableStateOf<Int?>(null) }
    var filter by remember { mutableIntStateOf(0) }
    var movement by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }
    var detail by remember { mutableStateOf<Int?>(null) }
    var editor by remember { mutableStateOf<Int?>(null) }
    var choosing by remember { mutableStateOf<Boolean?>(null) }
    var distribution by remember { mutableStateOf(false) }
    var activity by remember { mutableStateOf(false) }
    var transactions by remember { mutableStateOf(listOf("Impressora 3D · 03 dez" to 12000L, "Viagem · 01 dez" to 6000L)) }
    androidx.activity.compose.BackHandler(detail != null || activity) { detail = null; activity = false }
    val chosen = selection?.let(goals::get)
    val saved = chosen?.balance ?: goals.sumOf { it.balance }
    val target = chosen?.target ?: goals.sumOf { it.target }
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ProtectionHeader(if (activity) "Movimentações" else if (detail != null) "Detalhes da meta" else "Metas",
            { if (detail != null || activity) { detail = null; activity = false } else back() })
        if (activity) {
            Plate { transactions.forEach { (title, value) -> LineItem(title, money(value), if (value >= 0) Income else Expense) } }
        } else if (detail != null) {
            val index = checkNotNull(detail)
            val item = goals[index]
            Plate(item.color.copy(alpha = .16f)) {
                Text(item.name, style = MaterialTheme.typography.headlineSmall)
                Text(money(item.balance), style = MaterialTheme.typography.headlineMedium)
                Text("de ${money(item.target)}")
                Meter(item.balance.toFloat() / item.target, item.color)
                LineItem("Restante", money((item.target - item.balance).coerceAtLeast(0)))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { movement = index to true }, modifier = Modifier.weight(1f)) { Text("Guardar") }
                    OutlinedButton(onClick = { movement = index to false }, modifier = Modifier.weight(1f)) { Text("Retirar") }
                }
            }
            Plate { Text("Evolução da meta")
                Trend(listOf(listOf(item.balance * .28f, item.balance * .49f, item.balance * .73f, item.balance.toFloat())), listOf(item.color)) }
            Plate { Text("Planejamento"); LineItem("Prazo desejado", item.date.ifBlank { "Sem prazo definido" }); LineItem("Aporte mensal", item.monthly.ifBlank { "—" })
                RouteRow("Editar meta") { editor = index } }
            Plate { Text("Movimentações"); transactions.filter { it.first.startsWith(item.name) }.forEach { (title, value) -> LineItem(title, money(value)) } }
        } else {
        TextButton(onClick = { editor = -1 }, modifier = Modifier.align(Alignment.End)) { Text("+ Nova meta") }
        Column(Modifier.fillMaxWidth().clip(rounded).background(Panel).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(chosen?.name ?: "Total reservado para metas", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Guardado", color = Muted)
                    Text(money(saved), style = MaterialTheme.typography.headlineMedium)
                    Text("de ${money(target)}", color = Muted)
                }
                Text("${saved * 100 / target}%", color = Income, style = MaterialTheme.typography.titleLarge)
            }
            Text("Restante · ${money((target - saved).coerceAtLeast(0))}", color = Muted)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                goals.forEachIndexed { index, item ->
                    val ratio = (item.balance.toFloat() / item.target).coerceIn(0f, 1f)
                    Column(Modifier.width(94.dp).clickable { selection = if (selection == index) null else index },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.fillMaxWidth().height(128.dp).clip(RoundedCornerShape(19.dp))
                            .background(item.color.copy(alpha = if (selection == index) .30f else .13f)),
                            contentAlignment = Alignment.Center) {
                            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(ratio)
                                .background(Brush.verticalGradient(listOf(item.color, item.color.copy(alpha = .43f)))))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(item.glyph, style = MaterialTheme.typography.titleLarge)
                                Text("${(ratio * 100).toInt()}%")
                            }
                        }
                        Text(item.name, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (selection != null) TextButton(onClick = { selection = null }) { Text("Ver geral") }
            HorizontalDivider(color = Input)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { selection?.let { movement = it to true } ?: run { choosing = true } }, Modifier.weight(1f)) { Text("Aportar") }
                OutlinedButton(onClick = { selection?.let { movement = it to false } ?: run { choosing = false } }, Modifier.weight(1f)) { Text("Retirar") }
            }
            RouteRow("Distribuir dinheiro") { distribution = true }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Ativas", "Todas", "Concluídas").forEachIndexed { index, title ->
                FilterChip(filter == index, { filter = index }, { Text(title) })
            }
        }
        Text("Seus objetivos", style = MaterialTheme.typography.titleMedium)
        val visible = goals.withIndex().filter { filter == 1 || (it.value.balance >= it.value.target) == (filter == 2) }
        if (visible.isEmpty()) Text("Nenhuma meta nesse filtro.", color = Muted)
        visible.forEach { (index, item) ->
            Column(Modifier.fillMaxWidth().clip(rounded).background(item.color.copy(alpha = .14f)).padding(15.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                        Text(money(item.balance), style = MaterialTheme.typography.headlineSmall)
                        Text("de ${money(item.target)}", color = Muted)
                    }
                    Text(item.glyph, color = item.color, style = MaterialTheme.typography.displaySmall)
                }
                LinearProgressIndicator({ (item.balance.toFloat() / item.target).coerceIn(0f, 1f) },
                    Modifier.fillMaxWidth(), color = item.color, trackColor = Input)
                Text("0%          25%          50%          75%         100%", color = Muted,
                    style = MaterialTheme.typography.labelSmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { detail = index }) { Text("Ver detalhes") }
                    TextButton(onClick = { movement = index to true }) { Text("+ Guardar", color = item.color) }
                }
            }
        }
        Plate {
            RouteRow("Atividade recente", "Ver tudo ›") { activity = true }
            transactions.take(2).forEach { (title, value) -> LineItem(title, money(value), if (value >= 0) Income else Expense) }
        }
        }
        Text("Dados demonstrativos", color = Muted, style = MaterialTheme.typography.labelSmall)
    }
    choosing?.let { add -> AlertDialog(onDismissRequest = { choosing = null },
        title = { Text("Escolher meta") },
        text = { Column { goals.forEachIndexed { index, item -> RouteRow(item.name) { choosing = null; movement = index to add } } } },
        confirmButton = { TextButton(onClick = { choosing = null }) { Text("Cancelar") } }) }
    if (distribution) {
        DemoMovement("Distribuir igualmente entre as metas", 0L, true, { distribution = false }) { total ->
            goals = goals.mapIndexed { i, item ->
                val delta = total / goals.size + if (i < total % goals.size) 1 else 0
                transactions = listOf("${item.name} · Distribuição" to delta) + transactions
                item.copy(balance = item.balance + delta)
            }
            distribution = false
        }
    }
    editor?.let { index ->
        DemoGoalEditor(goals.getOrNull(index), { editor = null }) { value ->
            goals = if (index < 0) goals + value else goals.mapIndexed { i, item -> if (i == index) value else item }
            editor = null
        }
    }
    movement?.let { (index, adding) ->
        DemoMovement(goals[index].name, goals[index].balance, adding, { movement = null }) { delta ->
            transactions = listOf("${goals[index].name} · Hoje" to delta) + transactions
            goals = goals.mapIndexed { i, item -> if (i == index) item.copy(balance = item.balance + delta) else item }
            movement = null
        }
    }
}

@Composable
internal fun ReserveComposition(back: () -> Unit) {
    var balance by remember { mutableLongStateOf(360000L) }
    var moving by remember { mutableStateOf<Boolean?>(null) }
    var target by remember { mutableLongStateOf(720000L) }
    var monthly by remember { mutableLongStateOf(60000L) }
    var plan by remember { mutableStateOf(false) }
    var essentials by remember { mutableStateOf(false) }
    var amounts by remember { mutableStateOf(listOf(60000L, 35000L, 25000L)) }
    var events by remember { mutableStateOf(listOf(240000L, 255000L, 305000L, 360000L)) }
    val cost = amounts.sum()
    var reviewCost by remember { mutableStateOf(true) }
    val previousShield = 480000L
    val gap = (previousShield - balance).coerceAtLeast(0L)
    val months = if (cost > 0) (balance / cost).toInt() else 0
    val coverage = if (cost > 0) ((target + cost - 1) / cost).toInt().coerceIn(1, 24) else 6
    androidx.activity.compose.BackHandler(plan || essentials) { plan = false; essentials = false }
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ProtectionHeader(if (essentials) "Despesas essenciais" else if (plan) "Objetivo de proteção" else "Reserva de emergência",
            { if (plan || essentials) { plan = false; essentials = false } else back() })
        if (plan) {
            var targetInput by remember { mutableStateOf(formatDemoInput(target)) }
            var monthlyInput by remember { mutableStateOf(formatDemoInput(monthly)) }
            var mode by remember { mutableIntStateOf(0) }
            Plate(Color(0xFF1D302C)) {
                Text("Objetivo de proteção", color = Ink)
                Text(money(demoCents(targetInput)), style = MaterialTheme.typography.headlineMedium, color = Ink)
                LineItem("Saldo já reservado", money(balance), Income)
                RebuildPills(listOf("Por meses", "Valor próprio"), mode) { mode = it }
                if (mode == 0) RebuildPills(listOf("3 meses", "6 meses", "9 meses", "12 meses"),
                    listOf(3L, 6L, 9L, 12L).indexOf(if (cost == 0L) 0L else demoCents(targetInput) / cost)) {
                    targetInput = formatDemoInput(cost * listOf(3, 6, 9, 12)[it])
                } else OutlinedTextField(targetInput, { targetInput = it }, label = { Text("Valor-alvo") })
            }
            Plate {
                Text("Planejamento dos aportes")
                OutlinedTextField(monthlyInput, { monthlyInput = it }, label = { Text("Valor por mês") })
                RebuildPills(listOf("R$ 300", "R$ 600", "R$ 900"), -1) { monthlyInput = listOf("300", "600", "900")[it] }
                LineItem("Custo essencial", money(cost))
            }
            Button(onClick = { target = demoCents(targetInput); monthly = demoCents(monthlyInput); plan = false },
                enabled = demoCents(targetInput) > 0, modifier = Modifier.fillMaxWidth()) { Text("Salvar planejamento") }
        } else if (essentials) {
            var inputs by remember { mutableStateOf(amounts.map(::formatDemoInput)) }
            val values = inputs.map(::demoCents)
            Plate { Text("Custo mensal"); Text(money(values.sum()), style = MaterialTheme.typography.headlineMedium)
                Segments(values, listOf(Income, Accent, Warning)) }
            listOf("Moradia", "Alimentação", "Serviços").forEachIndexed { i, name ->
                OutlinedTextField(inputs[i], { value -> inputs = inputs.mapIndexed { j, x -> if (i == j) value else x } },
                    Modifier.fillMaxWidth(), label = { Text(name) })
            }
            Button(onClick = { amounts = values; essentials = false }, enabled = values.sum() > 0L,
                modifier = Modifier.fillMaxWidth()) { Text("Salvar despesas essenciais") }
        } else {
        if (reviewCost) Plate {
            Text("Seu custo de vida mudou", style = MaterialTheme.typography.titleMedium)
            Text("Custo mensal de ${money(cost)} para ${money(cost + 20000)}", color = Muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) { Text("Anterior", color = Muted); Text(money(target)) }
                Column(Modifier.weight(1f)) { Text("Sugerido", color = Muted); Text(money((cost + 20000) * coverage)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { reviewCost = false }, modifier = Modifier.weight(1f)) { Text("Agora não") }
                Button(onClick = { reviewCost = false; essentials = true }, modifier = Modifier.weight(1f)) { Text("Revisar objetivo") }
            }
        }
        Column(Modifier.fillMaxWidth().clip(rounded).background(Color(0xFF1D302C)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Sua segurança financeira", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(money(balance), style = MaterialTheme.typography.headlineMedium)
                    Text("de ${money(target)}", color = Muted)
                    Text("${balance * 100 / target}% do objetivo", color = Income)
                }
                Canvas(Modifier.size(92.dp, 110.dp)) {
                    val outline = Path().apply {
                        moveTo(size.width * .5f, 3f)
                        lineTo(size.width - 3f, size.height * .17f)
                        quadraticTo(size.width - 3f, size.height * .75f, size.width * .5f, size.height - 3f)
                        quadraticTo(3f, size.height * .75f, 3f, size.height * .17f)
                        close()
                    }
                    val level = size.height * (1f - (balance.toFloat() / target).coerceIn(0f, 1f))
                    clipPath(outline) {
                        drawRect(Brush.verticalGradient(listOf(Income, Income.copy(alpha = .32f)), level, size.height),
                            topLeft = Offset(0f, level), size = androidx.compose.ui.geometry.Size(size.width, size.height - level))
                        drawLine(Ink.copy(alpha = .65f), Offset(0f, level), Offset(size.width, level), 2.dp.toPx())
                    }
                    drawPath(outline, Income, style = Stroke(2.dp.toPx()))
                    drawRoundRect(Night, Offset(center.x - 7.dp.toPx(), center.y - 2.dp.toPx()),
                        androidx.compose.ui.geometry.Size(14.dp.toPx(), 11.dp.toPx()),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
                    drawArc(Night, 180f, 180f, false, Offset(center.x - 5.dp.toPx(), center.y - 8.dp.toPx()),
                        androidx.compose.ui.geometry.Size(10.dp.toPx(), 11.dp.toPx()), style = Stroke(2.dp.toPx()))
                }
            }
            HorizontalDivider(color = Income.copy(alpha = .25f))
            Text("Autonomia estimada · $months de $coverage meses")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(coverage) { index ->
                    Box(Modifier.width(32.dp).height(26.dp).clip(RoundedCornerShape(7.dp))
                        .background(if (index < months) Income else Input), contentAlignment = Alignment.Center) {
                        Text("${index + 1}", color = if (index < months) Night else Muted)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { moving = true }, Modifier.weight(1f)) { Text("Aportar") }
                OutlinedButton(onClick = { moving = false }, Modifier.weight(1f)) { Text("Retirar") }
            }
        }
        if (gap > 0L && cost > 0L) Plate(Color(0xFF302B20)) {
            LineItem("Recompor proteção", money(gap), Warning)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) { Text("Anterior", color = Muted); Text("${previousShield / cost} meses", color = Ink) }
                Column(Modifier.weight(1f)) { Text("Atual", color = Muted); Text("$months meses", color = Ink) }
            }
            Segments(listOf(balance, gap), listOf(Income, Warning.copy(alpha = .36f)))
            LineItem("Valor necessário", money(gap), Ink)
            LineItem("Aporte mensal", money(monthly), Ink)
            LineItem("Tempo de recuperação", if (monthly > 0) "${(gap + monthly - 1) / monthly} meses" else "Sem prazo", Ink)
            RouteRow("Ajustar plano de recomposição") { plan = true }
        }
        Column(Modifier.fillMaxWidth().clip(rounded).background(Panel).padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RouteRow("Seu custo essencial", "Ajustar") { essentials = true }
            Text(money(cost), style = MaterialTheme.typography.headlineSmall)
            Row(Modifier.height(7.dp).clip(RoundedCornerShape(5.dp))) {
                amounts.zip(listOf(Income, Accent, Warning)).filter { it.first > 0 }.forEach { (value, tint) ->
                    Spacer(Modifier.weight(value.toFloat()).fillMaxHeight().background(tint))
                }
            }
            listOf("Moradia", "Alimentação", "Serviços").zip(amounts).forEach { (label, amount) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label); Text(money(amount))
                }
            }
        }
        Plate {
            RouteRow("Construindo sua reserva", "Ajustar") { plan = true }
            LineItem("Restante", money((target - balance).coerceAtLeast(0)))
            LineItem("Aporte mensal", money(monthly))
        }
        Plate { Text("Evolução da proteção"); Trend(listOf(events.map(Long::toFloat)), listOf(Income))
            LineItem("Saldo atual", money(balance)) }
        }
        Text("Dados demonstrativos", color = Muted, style = MaterialTheme.typography.labelSmall)
    }
    moving?.let { add -> DemoMovement("Reserva de emergência", balance, add, { moving = null }) {
        balance += it
        events = events + balance
        moving = null
    } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DemoMovement(title: String, balance: Long, adding: Boolean, dismiss: () -> Unit, save: (Long) -> Unit) {
    var amount by remember { mutableStateOf("") }
    val cents = amount.replace(',', '.').toBigDecimalOrNull()?.let {
        runCatching { it.movePointRight(2).longValueExact() }.getOrNull()
    }?.takeIf { it in 1..999_999_999L }
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = Panel) {
        Column(Modifier.fillMaxWidth().imePadding().padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (adding) "Aportar" else "Retirar", style = MaterialTheme.typography.titleLarge)
            Text(title, color = Muted)
            OutlinedTextField(amount, { amount = it }, Modifier.fillMaxWidth(), prefix = { Text("R$ ") },
                singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
            if (!adding && cents != null && cents > balance) Text("Valor acima do saldo reservado.", color = Expense)
            Button(onClick = { save(checkNotNull(cents) * if (adding) 1 else -1) },
                enabled = cents != null && (adding || cents <= balance), modifier = Modifier.fillMaxWidth()) {
                Text("Confirmar")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun DemoGoalEditor(existing: GoalSample?, dismiss: () -> Unit, save: (GoalSample) -> Unit) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var target by remember { mutableStateOf(existing?.target?.let(::formatDemoInput).orEmpty()) }
    var palette by remember { mutableIntStateOf((existing?.color?.let(paletteDark::indexOf) ?: 0).coerceAtLeast(0)) }
    var monthly by remember { mutableStateOf(existing?.monthly.orEmpty()) }
    var date by remember { mutableStateOf(existing?.date.orEmpty()) }
    var priority by remember { mutableIntStateOf(existing?.priority ?: 1) }
    ModalBottomSheet(onDismissRequest = dismiss) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (existing == null) "Nova meta" else "Editar meta", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nome") })
            OutlinedTextField(target, { target = it }, Modifier.fillMaxWidth(), label = { Text("Valor-alvo") })
            Plate(paletteDark[palette].copy(alpha = .15f)) {
                Text(name.ifBlank { "Prévia da meta" })
                val value = demoCents(target)
                Meter(if (value > 0) (existing?.balance ?: 0).toFloat() / value else 0f, paletteDark[palette])
                Text(money(value))
            }
            RebuildPills(paletteNames, palette) { palette = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(monthly, { monthly = it }, Modifier.weight(1f), label = { Text("Aporte mensal") })
                OutlinedTextField(date, { date = it }, Modifier.weight(1f), label = { Text("Prazo") })
            }
            RebuildPills(listOf("Baixa", "Média", "Alta"), priority) { priority = it }
            Button(onClick = {
                save(GoalSample(name.trim(), existing?.balance ?: 0, demoCents(target), existing?.glyph ?: "✦", paletteDark[palette], monthly, date, priority))
            }, enabled = name.isNotBlank() && demoCents(target) > 0, modifier = Modifier.fillMaxWidth()) { Text("Salvar meta") }
        }
    }
}
