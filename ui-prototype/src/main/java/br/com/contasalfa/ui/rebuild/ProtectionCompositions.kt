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

private data class GoalSample(val name: String, val balance: Long, val target: Long, val glyph: String, val color: Color)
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
    val chosen = selection?.let(goals::get)
    val saved = chosen?.balance ?: goals.sumOf { it.balance }
    val target = chosen?.target ?: goals.sumOf { it.target }
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ProtectionHeader("Metas", back)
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
                Button(onClick = { movement = (selection ?: 0) to true }, Modifier.weight(1f)) { Text("Aportar") }
                OutlinedButton(onClick = { movement = (selection ?: 0) to false }, Modifier.weight(1f)) { Text("Retirar") }
            }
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
                TextButton(onClick = { movement = index to true }) { Text("+ Guardar", color = item.color) }
            }
        }
        Text("Dados demonstrativos", color = Muted, style = MaterialTheme.typography.labelSmall)
    }
    movement?.let { (index, adding) ->
        DemoMovement(goals[index].name, goals[index].balance, adding, { movement = null }) { delta ->
            goals = goals.mapIndexed { i, item -> if (i == index) item.copy(balance = item.balance + delta) else item }
            movement = null
        }
    }
}

@Composable
internal fun ReserveComposition(back: () -> Unit) {
    var balance by remember { mutableLongStateOf(360000L) }
    var moving by remember { mutableStateOf<Boolean?>(null) }
    val target = 720000L
    val cost = 120000L
    val months = (balance / cost).toInt()
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ProtectionHeader("Reserva de emergência", back)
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
                    drawCircle(Night, 6.dp.toPx(), center)
                }
            }
            HorizontalDivider(color = Income.copy(alpha = .25f))
            Text("Autonomia estimada · $months de 6 meses")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(6) { index ->
                    Box(Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(7.dp))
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
        Column(Modifier.fillMaxWidth().clip(rounded).background(Panel).padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Seu custo essencial", style = MaterialTheme.typography.titleMedium)
            Text(money(cost), style = MaterialTheme.typography.headlineSmall)
            Row(Modifier.height(7.dp).clip(RoundedCornerShape(5.dp))) {
                listOf(60000L to Income, 35000L to Accent, 25000L to Warning).forEach { (value, tint) ->
                    Spacer(Modifier.weight(value.toFloat()).fillMaxHeight().background(tint))
                }
            }
            listOf("Moradia" to 60000L, "Alimentação" to 35000L, "Serviços" to 25000L).forEach { (label, amount) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label); Text(money(amount))
                }
            }
        }
        Text("Construindo sua reserva", style = MaterialTheme.typography.titleMedium)
        Text("Restante · ${money((target - balance).coerceAtLeast(0))}", color = Muted)
        Text("Dados demonstrativos", color = Muted, style = MaterialTheme.typography.labelSmall)
    }
    moving?.let { add -> DemoMovement("Reserva de emergência", balance, add, { moving = null }) {
        balance += it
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
