package br.com.contasalfa.ui.rebuild

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

private data class LimitDemo(val id: Int, val label: String, val limit: Long, val spent: Long, val tint: Color)
private val demoLimits = listOf(
    LimitDemo(1, "Alimentação", 50000, 32000, Accent),
    LimitDemo(2, "Transporte", 20000, 18000, Income),
    LimitDemo(3, "Lazer", 8000, 10000, Warning),
    LimitDemo(4, "Outros", 22000, 500, Expense),
)
private fun proportion(spent: Long, limit: Long) = if (limit > 0) spent.toFloat() / limit else 0f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LimitsComposition(back: () -> Unit) {
    var limits by remember { mutableStateOf(demoLimits) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LimitDemo?>(null) }
    var removing by remember { mutableStateOf<LimitDemo?>(null) }
    var menu by remember { mutableStateOf<Int?>(null) }
    var sorted by remember { mutableStateOf(false) }
    var nextId by remember { mutableIntStateOf(5) }
    val current = limits.firstOrNull { it.id == selected }
    val group = current?.let(::listOf) ?: limits
    val limit = group.sumOf { it.limit }
    val spent = group.sumOf { it.spent }
    val rest = limit - spent
    val tone = if (rest < 0) Expense else current?.tint ?: Accent
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = back) { Text("‹ Voltar") }
            Text("Limites", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { adding = true }) { Text("+ Adicionar") }
        }
        Text("Dezembro 2026", Modifier.align(Alignment.CenterHorizontally),
            style = MaterialTheme.typography.titleMedium)
        val shape = RoundedCornerShape(22.dp)
        Column(Modifier.fillMaxWidth().clip(shape).background(if (current != null || rest < 0) tone.copy(alpha = .13f) else Panel)
            .padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(current?.label ?: "Orçamento de gastos", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Limite definido", color = Muted)
                    Text(money(limit), style = MaterialTheme.typography.headlineMedium)
                    Text("Utilizado · ${money(spent)}", color = Muted)
                    Text(if (rest < 0) "Excedido · ${money(-rest)}" else "Restante · ${money(rest)}", color = tone)
                    if (current != null) {
                        TextButton(onClick = { selected = null }) { Text("Ver geral") }
                        TextButton(onClick = { editing = current }) { Text("Ajustar") }
                    }
                }
                Column(Modifier.width(94.dp).clip(RoundedCornerShape(16.dp)).background(Night)
                    .border(1.dp, Input, RoundedCornerShape(16.dp)).padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(9.dp)).background(Input)) {
                        if (rest > 0) Spacer(Modifier.weight(rest.toFloat()).fillMaxWidth().background(Income))
                        group.filter { it.spent > 0 }.forEach { item ->
                            Box(Modifier.weight(item.spent.toFloat()).fillMaxWidth()
                                .background(if (current != null && rest < 0) Expense else item.tint)
                                .clickable { selected = if (selected == item.id) null else item.id })
                        }
                    }
                    Text(if (limit == 0L) "—" else "${(proportion(spent, limit) * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium)
                }
            }
            if (current == null && limits.isNotEmpty()) {
                HorizontalDivider(color = Input)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    limits.forEach { item ->
                        FilterChip(false, { selected = item.id }, { Text(item.label, color = item.tint) })
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Categorias", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { sorted = !sorted }) { Text(if (sorted) "Ordem original" else "Organizar") }
        }
        if (limits.isEmpty()) Text("Nenhum limite neste mês.")
        (if (sorted) limits.sortedBy { it.label } else limits).chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { item ->
                    val cardShape = RoundedCornerShape(17.dp)
                    Column(Modifier.weight(1f).clip(cardShape)
                        .then(if (selected == item.id) Modifier.border(1.dp, Accent, cardShape) else Modifier)
                        .clickable { selected = if (selected == item.id) null else item.id }) {
                        LimitTile(item) {
                            Box {
                                TextButton(onClick = { menu = item.id }) { Text("⋮") }
                                DropdownMenu(expanded = menu == item.id, onDismissRequest = { menu = null }) {
                                    DropdownMenuItem({ Text("Editar limite") }, { menu = null; editing = item })
                                    DropdownMenuItem({ Text("Remover limite") }, { menu = null; removing = item })
                                }
                            }
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        OutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text("Adicionar limite") }
        Text("Dados demonstrativos", style = MaterialTheme.typography.labelSmall, color = Muted)
    }
    if (editing != null || adding) {
        val existing = editing
        var label by remember(existing) { mutableStateOf(existing?.label.orEmpty()) }
        var amount by remember(existing) { mutableStateOf(existing?.limit?.let { java.math.BigDecimal.valueOf(it, 2).toPlainString() }.orEmpty()) }
        var tint by remember(existing) { mutableStateOf(existing?.tint ?: Accent) }
        val cents = amount.replace(',', '.').toBigDecimalOrNull()?.let { decimal ->
            runCatching { decimal.movePointRight(2).longValueExact() }.getOrNull()
        }?.takeIf { it in 1..999_999_999L }
        val duplicate = limits.any { it.id != existing?.id && it.label.equals(label.trim(), true) }
        ModalBottomSheet(onDismissRequest = { editing = null; adding = false }, containerColor = Panel) {
            Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (existing == null) "Novo limite" else "Editar limite", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(label, { label = it }, Modifier.fillMaxWidth(), label = { Text("Categoria") },
                    singleLine = true, isError = duplicate)
                OutlinedTextField(amount, { amount = it }, Modifier.fillMaxWidth(), label = { Text("Limite mensal") },
                    prefix = { Text("R$ ") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                LimitTile(LimitDemo(existing?.id ?: nextId, label.ifBlank { "Categoria" }, cents ?: 0L, existing?.spent ?: 0L, tint))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(Accent, Income, Expense, Warning).forEachIndexed { index, color ->
                        FilterChip(tint == color, { tint = color }, { Text("Cor ${index + 1}", color = color) })
                    }
                }
                if (duplicate) Text("Essa categoria já possui limite.", color = Expense)
                Button(onClick = {
                    val item = LimitDemo(existing?.id ?: nextId++, label.trim(), checkNotNull(cents), existing?.spent ?: 0, tint)
                    limits = if (existing == null) limits + item else limits.map { if (it.id == item.id) item else it }
                    editing = null
                    adding = false
                }, enabled = label.isNotBlank() && cents != null && !duplicate, modifier = Modifier.fillMaxWidth()) { Text("Salvar limite") }
            }
        }
    }
    removing?.let { item ->
        AlertDialog(onDismissRequest = { removing = null }, title = { Text("Remover limite?") },
            text = { Text(item.label) },
            confirmButton = {
                TextButton(onClick = { limits = limits.filterNot { it.id == item.id }; removing = null }) { Text("Remover") }
            }, dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancelar") } })
    }
}

@Composable
private fun LimitTile(item: LimitDemo, menu: @Composable () -> Unit = {}) {
    val rest = item.limit - item.spent
    val color = if (rest < 0) Expense else item.tint
    val ratio = proportion(item.spent, item.limit)
    Column(Modifier.fillMaxWidth().background(color.copy(alpha = if (rest < 0) .18f else .10f)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            menu()
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator({ ratio.coerceIn(0f, 1f) }, Modifier.fillMaxSize(), color = color, trackColor = Input)
                Text(if (item.limit > 0) "${(ratio * 100).toInt()}%" else "—", style = MaterialTheme.typography.labelSmall)
            }
            Column {
                Text(money(kotlin.math.abs(rest)), color = color, style = MaterialTheme.typography.labelMedium, softWrap = false)
                Text(if (rest < 0) "Excedido" else "Restante", style = MaterialTheme.typography.labelSmall)
            }
        }
        HorizontalDivider(color = Input)
        Text("Limite · ${money(item.limit)}", color = Muted, style = MaterialTheme.typography.labelSmall)
    }
}
