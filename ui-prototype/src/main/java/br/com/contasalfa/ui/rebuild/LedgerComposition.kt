package br.com.contasalfa.ui.rebuild

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val locale = Locale.forLanguageTag("pt-BR")
private val dateFormat = DateTimeFormatter.ofPattern("dd MMM", locale)
private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
private val exampleMonth = YearMonth.of(2026, 12)

private enum class Kind(val label: String, val glyph: String) {
    Everyday("Avulso", "A"), Income("Receita", "+"), Fixed("Fixo", "F"),
    Card("Cartão", "C"), Installment("Parcela", "P"), Shopping("Compra", "L")
}
private data class Entry(val id: Int, val name: String, val category: String,
    val day: LocalDate, val cents: Long, val kind: Kind, val note: String = "")
private fun fixtures() = listOf(
    Entry(1, "Mercado", "Alimentação", exampleMonth.atDay(4), -8600, Kind.Everyday),
    Entry(2, "Ônibus", "Transporte", exampleMonth.atDay(4), -1200, Kind.Everyday),
    Entry(3, "Salário", "Recebido", exampleMonth.atDay(3), 100000, Kind.Income),
    Entry(4, "Internet", "Pago", exampleMonth.atDay(3), -30000, Kind.Fixed),
    Entry(5, "Livraria", "Educação", exampleMonth.atDay(2), -3500, Kind.Card),
    Entry(6, "Fone", "Eletrônicos", exampleMonth.atDay(2), -7500, Kind.Installment),
    Entry(7, "Caderno", "Papelaria", exampleMonth.atDay(1), -2400, Kind.Shopping),
    Entry(8, "Freelance", "Recebido", exampleMonth.minusMonths(1).atDay(18), 65000, Kind.Income),
    Entry(9, "Farmácia", "Saúde", exampleMonth.minusMonths(1).atDay(14), -7900, Kind.Everyday),
)

internal fun money(cents: Long): String =
    NumberFormat.getCurrencyInstance(locale).format(BigDecimal.valueOf(cents, 2)).replace(' ', '\u00a0')
private fun signed(cents: Long) =
    (if (cents < 0) "−" else if (cents > 0) "+" else "") + money(kotlin.math.abs(cents))
private fun positiveCents(raw: String): Long? =
    raw.trim().replace(',', '.').toBigDecimalOrNull()?.let {
        runCatching { it.movePointRight(2).longValueExact() }.getOrNull()
    }?.takeIf { it in 1..999_999_999 }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LedgerComposition(openWallet: () -> Unit, openPlan: () -> Unit) {
    var rows by remember { mutableStateOf(fixtures()) }
    var nextId by remember { mutableIntStateOf(10) }
    var month by remember { mutableStateOf(exampleMonth) }
    var searchOpen by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var types by remember { mutableStateOf(emptySet<Kind>()) }
    var range by remember { mutableStateOf(1..31) }
    var filters by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var creating by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<Entry?>(null) }
    val shown = rows.filter {
        YearMonth.from(it.day) == month && it.day.dayOfMonth in range &&
            (types.isEmpty() || it.kind in types) &&
            (it.name.contains(search, true) || it.category.contains(search, true))
    }
    Scaffold(containerColor = Night, floatingActionButton = {
        SmallFloatingActionButton(onClick = { creating = true }, containerColor = Accent, contentColor = Night) {
            Icon(Icons.Default.Add, "Novo lançamento")
        }
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Extrato", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = openWallet) { Text("Cartões") }
                TextButton(onClick = openPlan) { Text("Planejar") }
                IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) search = "" }) {
                    Icon(if (searchOpen) Icons.Default.Close else Icons.Default.Search, if (searchOpen) "Fechar busca" else "Pesquisar")
                }
            }
            if (searchOpen) OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(),
                label = { Text("Pesquisar por nome ou categoria") }, singleLine = true)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { month = month.minusMonths(1) }) { Icon(Icons.Default.KeyboardArrowLeft, "Mês anterior") }
                Text(month.format(monthFormat).replaceFirstChar { it.titlecase(locale) },
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { month = month.plusMonths(1) }) { Icon(Icons.Default.KeyboardArrowRight, "Próximo mês") }
            }
            MovementResult(shown, search.isNotBlank() || types.isNotEmpty() || range != 1..31)
            OutlinedButton(onClick = { filters = true }) { Text("Filtros") }
            if (shown.isEmpty()) {
                Text("Nenhum lançamento neste recorte", style = MaterialTheme.typography.titleMedium)
                Text("Altere o mês, os filtros ou a pesquisa.", color = Muted)
            }
            shown.sortedByDescending { it.day }.groupBy { it.day }.forEach { (day, entries) ->
                Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(when (day) {
                        exampleMonth.atDay(4) -> "Hoje · " + day.format(dateFormat)
                        exampleMonth.atDay(3) -> "Ontem · " + day.format(dateFormat)
                        else -> day.format(dateFormat)
                    }, color = Muted, style = MaterialTheme.typography.bodyMedium)
                    Text(signed(entries.sumOf { it.cents }), color = Muted, style = MaterialTheme.typography.bodyMedium)
                }
                entries.forEach { entry ->
                    HorizontalDivider(color = Input)
                    Row(Modifier.fillMaxWidth().clickable { editing = entry }.padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(39.dp).clip(RoundedCornerShape(13.dp)).background(Input),
                            contentAlignment = Alignment.Center) {
                            Text(entry.kind.glyph, color = if (entry.cents > 0) Income else Accent)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(entry.name, style = MaterialTheme.typography.bodyLarge)
                            Text("${entry.category} · ${entry.kind.label}", color = Muted,
                                style = MaterialTheme.typography.bodySmall)
                        }
                        Text(signed(entry.cents), color = if (entry.cents > 0) Income else Ink,
                            maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
                    }
                }
            }
            Text("Dados demonstrativos", color = Muted, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(68.dp))
        }
    }
    if (filters) FilterSheet(types, range, { filters = false }) { selection, days ->
        types = selection
        range = days
        filters = false
    }
    if (creating || editing != null) EditSheet(editing, month, {
        creating = false
        editing = null
    }, { removing = it; editing = null }) { name, category, day, cents, kind, note ->
        val entry = Entry(editing?.id ?: nextId++, name, category, month.atDay(day), cents, kind, note)
        rows = if (editing == null) rows + entry else rows.map { if (it.id == entry.id) entry else it }
        creating = false
        editing = null
    }
    removing?.let { entry ->
        AlertDialog(onDismissRequest = { removing = null },
            icon = { Icon(Icons.Default.Delete, null, tint = Expense) },
            title = { Text("Excluir lançamento?") },
            text = { Text("${entry.name} · ${money(kotlin.math.abs(entry.cents))}\nEste lançamento será removido da demonstração.") },
            confirmButton = {
                Button(onClick = { rows = rows.filterNot { it.id == entry.id }; removing = null },
                    colors = ButtonDefaults.buttonColors(containerColor = Expense, contentColor = Night)) { Text("Excluir") }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancelar") } })
    }
}

@Composable
private fun MovementResult(entries: List<Entry>, filtered: Boolean) {
    val received = entries.filter { it.cents > 0 }.sumOf { it.cents }
    val spent = -entries.filter { it.cents < 0 }.sumOf { it.cents }
    val balance = received - spent
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Panel).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Column {
            Text(if (filtered) "Resultado do recorte" else "Resultado das movimentações", color = Muted)
            Text(money(balance), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        }
        Row(Modifier.fillMaxWidth().height(17.dp).clip(RoundedCornerShape(9.dp)).background(Input)) {
            if (balance > 0) Box(Modifier.weight(balance.toFloat()).fillMaxHeight().background(Income))
            if (spent > 0) Box(Modifier.weight(spent.toFloat()).fillMaxHeight().background(Expense))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Entradas ${money(received)}", Modifier.weight(1f), color = Income, style = MaterialTheme.typography.bodySmall)
            Text("Saídas ${money(spent)}", color = Expense, style = MaterialTheme.typography.bodySmall)
        }
        if (balance < 0) Text(if (received == 0L) "Sem entradas no recorte" else "Saídas acima das entradas",
            color = Expense, style = MaterialTheme.typography.labelSmall)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(initial: Set<Kind>, initialRange: IntRange, close: () -> Unit,
    apply: (Set<Kind>, IntRange) -> Unit) {
    var selected by remember { mutableStateOf(initial) }
    var from by remember { mutableStateOf(initialRange.first.toString()) }
    var to by remember { mutableStateOf(initialRange.last.toString()) }
    val start = from.toIntOrNull()
    val end = to.toIntOrNull()
    val valid = start != null && end != null && start in 1..31 && end in start..31
    ModalBottomSheet(onDismissRequest = close, containerColor = Panel) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SheetTitle("Filtros do extrato", close)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(from, { from = it }, Modifier.weight(1f), label = { Text("Dia inicial") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = !valid)
                OutlinedTextField(to, { to = it }, Modifier.weight(1f), label = { Text("Dia final") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = !valid)
            }
            Kind.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { kind ->
                        FilterChip(kind in selected, { selected = if (kind in selected) selected - kind else selected + kind },
                            { Text(kind.label) })
                    }
                }
            }
            Button(onClick = { if (start != null && end != null) apply(selected, start..end) },
                enabled = valid, modifier = Modifier.fillMaxWidth()) { Text("Aplicar filtros") }
            TextButton(onClick = { selected = emptySet(); from = "1"; to = "31" },
                modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Limpar filtros") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditSheet(entry: Entry?, month: YearMonth, close: () -> Unit, remove: (Entry) -> Unit,
    save: (String, String, Int, Long, Kind, String) -> Unit) {
    var value by remember { mutableStateOf(entry?.let { BigDecimal.valueOf(kotlin.math.abs(it.cents), 2).toPlainString().replace('.', ',') }.orEmpty()) }
    var name by remember { mutableStateOf(entry?.name.orEmpty()) }
    var category by remember { mutableStateOf(entry?.category.orEmpty()) }
    var day by remember { mutableStateOf((entry?.day?.dayOfMonth ?: 4).toString()) }
    var kind by remember { mutableStateOf(entry?.kind ?: Kind.Everyday) }
    var note by remember { mutableStateOf(entry?.note.orEmpty()) }
    var menu by remember { mutableStateOf(false) }
    var attempted by remember { mutableStateOf(false) }
    val cents = positiveCents(value)
    val dayNumber = day.toIntOrNull()?.takeIf { it in 1..month.lengthOfMonth() }
    ModalBottomSheet(onDismissRequest = close, containerColor = Panel) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetTitle(if (entry == null) "Novo lançamento" else "Editar lançamento", close)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(kind != Kind.Income, { if (kind == Kind.Income) kind = Kind.Everyday }, { Text("Gasto") })
                FilterChip(kind == Kind.Income, { kind = Kind.Income }, { Text("Receita") })
            }
            OutlinedTextField(value, { value = it }, Modifier.fillMaxWidth(), prefix = { Text("R$ ") },
                textStyle = MaterialTheme.typography.headlineMedium.copy(color = if (kind == Kind.Income) Income else Expense),
                placeholder = { Text("0,00") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = attempted && cents == null)
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Descrição") },
                singleLine = true, isError = attempted && name.isBlank())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(category, { category = it }, Modifier.weight(2f), label = { Text("Categoria") }, singleLine = true)
                OutlinedTextField(day, { day = it }, Modifier.weight(1f), label = { Text("Dia") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = attempted && dayNumber == null)
            }
            if (kind != Kind.Income) Box {
                OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) { Text("Tipo · ${kind.label}") }
                DropdownMenu(menu, { menu = false }) {
                    Kind.entries.filter { it != Kind.Income }.forEach { option ->
                        DropdownMenuItem({ Text(option.label) }, { kind = option; menu = false })
                    }
                }
            }
            OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Observação opcional") })
            if (attempted && (name.isBlank() || cents == null || dayNumber == null)) {
                Text("Confira a descrição, o valor e o dia do mês.", color = Expense)
            }
            Button(onClick = {
                attempted = true
                if (name.isNotBlank() && cents != null && dayNumber != null)
                    save(name.trim(), category.trim().ifBlank { "Sem categoria" }, dayNumber,
                        if (kind == Kind.Income) cents else -cents, kind, note.trim())
            }, modifier = Modifier.fillMaxWidth()) { Text("Salvar") }
            if (entry != null) TextButton(onClick = { remove(entry) }) { Text("Excluir lançamento", color = Expense) }
        }
    }
}

@Composable
private fun SheetTitle(title: String, close: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(48.dp))
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        IconButton(onClick = close) { Icon(Icons.Default.Close, "Fechar") }
    }
}
