package br.com.contasalfa.ui.rebuild

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.time.YearMonth

private data class ShopItem(val name: String, val collection: String, val store: String, val cents: Long, val state: Int)
private val shopping = listOf(
    ShopItem("Luminária", "Casa nova", "Loja X", 14000, 1), ShopItem("Mesa", "Casa nova", "Loja X", 28000, 1),
    ShopItem("Tapete", "Casa nova", "Loja Z", 0, 1), ShopItem("Impressora 3D", "Tech", "Loja Y", 250000, 0),
    ShopItem("Organizador", "Casa nova", "Loja X", 4500, 0), ShopItem("Suporte", "Tech", "Loja Y", 8900, 2)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun DemoShopping(back: () -> Unit, open: (String) -> Unit) {
    var items by remember { mutableStateOf(shopping) }
    var collections by remember { mutableStateOf(listOf("Casa nova", "Tech", "Viagem")) }
    var collection by remember { mutableIntStateOf(0) }
    var filter by remember { mutableIntStateOf(-1) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var layout by remember { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf("Compras") }
    var sheet by remember { mutableStateOf("") }
    var product by remember { mutableStateOf<ShopItem?>(null) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var freight by remember { mutableStateOf("0") }
    var discount by remember { mutableStateOf("0") }
    var payment by remember { mutableIntStateOf(0) }
    val cart = items.filter { it.state == 1 }
    val cartTotal = cart.sumOf { it.cents }
    val available = samples[1].planned
    val total = cart.filter { it.name in selected }.sumOf { it.cents } + demoCents(freight) - demoCents(discount)
    val goBack: () -> Unit = { if (mode == "Compras") back() else mode = "Compras" }
    androidx.activity.compose.BackHandler(mode != "Compras") { goBack() }
    RebuildScroll {
        RebuildTitle(mode, goBack) { if (mode == "Compras") TextButton(onClick = { sheet = "Novo produto" }) { Text("+") } }
        when (mode) {
            "Compras" -> {
                Plate(Color(0xFF242638)) {
                    Text("Seu carrinho", style = MaterialTheme.typography.titleMedium, color = Ink)
                    Text(money(cartTotal), style = MaterialTheme.typography.headlineMedium, color = Ink)
                    Text("${cart.size} produtos", color = Muted)
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Night).padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Column(Modifier.weight(1f)) { Text("Disponível agora", color = Muted); Text(money(available), color = Ink) }
                            Column(Modifier.weight(1f)) { Text("Após a compra", color = Muted); Text(money(available - cartTotal), color = Ink) }
                        }
                        Segments(listOf(cartTotal, (available - cartTotal).coerceAtLeast(0)), listOf(Income, Accent))
                        Text(if (cartTotal <= available) "Cabe no orçamento" else "Acima do orçamento", color = if (cartTotal <= available) Income else Expense)
                    }
                    Button(onClick = { selected = cart.filter { it.cents > 0 }.map { it.name }.toSet(); mode = "Revisar carrinho" },
                        enabled = cart.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Revisar carrinho") }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf("Todos") + collections).forEachIndexed { index, label ->
                        Column(Modifier.width(104.dp).clip(RoundedCornerShape(14.dp))
                            .background(if (collection == index) Accent.copy(alpha = .23f) else MaterialTheme.colorScheme.surfaceContainer)
                            .clickable { collection = index }.padding(11.dp)) {
                            Text(label); Text("${items.count { index == 0 || it.collection == label }} itens", color = Muted)
                        }
                    }
                }
                Row {
                    TextButton({ mode = "Coleções" }) { Text("Gerenciar") }
                    TextButton({ searching = !searching; if (!searching) query = "" }) { Text("Buscar") }
                    TextButton({ sheet = "Filtros" }) { Text("Filtros") }
                    TextButton({ layout = !layout }) { Text(if (layout) "Lista" else "Grade") }
                }
                if (searching) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Buscar produto") })
                val list = items.filter { (collection == 0 || it.collection == collections.getOrNull(collection - 1)) &&
                    (filter == -1 || it.state == filter) && it.name.contains(query, ignoreCase = true) }
                if (list.isEmpty()) Text("Nenhum produto neste recorte.")
                listOf(1, 0, 2).forEach { state ->
                    val rows = list.filter { it.state == state }
                    if (rows.isNotEmpty()) {
                        Text("${listOf("Na lista", "No carrinho", "Comprados")[state]} · ${rows.size}", style = MaterialTheme.typography.titleMedium)
                        rows.chunked(if (layout) 2 else 1).forEach { batch ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                batch.forEach { item -> Box(Modifier.weight(1f).clickable { product = item; mode = "Detalhes" }) {
                                    Plate {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Box(Modifier.size(33.dp).clip(RoundedCornerShape(10.dp)).background(Input),
                                                contentAlignment = Alignment.Center) { Text("▣", color = Accent) }
                                            Text(item.name, style = MaterialTheme.typography.titleSmall)
                                        }
                                        Text("${item.collection} · ${item.store}", color = Muted, style = MaterialTheme.typography.labelMedium)
                                        Text(if (item.cents == 0L) "Sem preço" else money(item.cents))
                                    }
                                } }
                                if (layout && batch.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                RouteRow("Histórico de aquisições") { mode = "Histórico de aquisições" }
            }
            "Coleções" -> {
                Text("${collections.size} coleções")
                collections.forEach { value -> Plate { RouteRow(value, "${items.count { it.collection == value }} itens") {
                    collection = collections.indexOf(value) + 1; mode = "Compras"
                } } }
                Button({ sheet = "Nova coleção" }) { Text("Nova coleção") }
            }
            "Detalhes" -> product?.let { item ->
                Plate {
                    Text(item.name, style = MaterialTheme.typography.headlineSmall)
                    Text("${item.collection} · ${item.store}", color = Muted)
                    Text(if (item.cents == 0L) "Sem preço" else money(item.cents), style = MaterialTheme.typography.headlineMedium)
                    if (item.state == 0) Button(onClick = {
                        val updated = item.copy(state = 1)
                        items = items.map { if (it == item) updated else it }; product = updated
                    }) { Text("Adicionar ao carrinho") }
                }
                if (item.name == "Impressora 3D") Plate { Text("Seu objetivo"); Meter(.3f, Accent)
                    LineItem("Guardado", money(75000)); LineItem("Faltam", money(175000)); RouteRow("Guardar para esta compra") { open("Metas") } }
                Plate { Text("Quando dá para comprar?"); LineItem("Disponível agora", money(available))
                    LineItem("Necessário", money(item.cents)); RouteRow("Simular compra completa") { open("Simulador") } }
                RouteRow("Editar produto") { sheet = "Editar produto" }
                RouteRow("Marcar comprado") { selected = setOf(item.name); mode = "Confirmar compra" }
            }
            "Revisar carrinho" -> {
                Plate { Text("Sua próxima compra"); Text(money(total.coerceAtLeast(0)), style = MaterialTheme.typography.headlineMedium)
                    Text("${selected.size} de ${cart.size} selecionados", color = Muted) }
                Plate {
                    Text("Produtos")
                    cart.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(item.name in selected, enabled = item.cents > 0,
                                onCheckedChange = { selected = if (it) selected + item.name else selected - item.name })
                            Text(item.name, Modifier.weight(1f)); Text(if (item.cents == 0L) "Sem preço" else money(item.cents))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(freight, { freight = it }, Modifier.weight(1f), label = { Text("Frete") })
                    OutlinedTextField(discount, { discount = it }, Modifier.weight(1f), label = { Text("Desconto") })
                }
                RebuildPills(listOf("À vista", "Parcelado"), payment) { payment = it }
                Button(onClick = { mode = "Confirmar compra" }, enabled = selected.isNotEmpty() && total >= 0,
                    modifier = Modifier.fillMaxWidth()) { Text("Continuar") }
            }
            "Confirmar compra" -> {
                Plate { Text("Conferir aquisição"); Text("${selected.size} produtos");
                    LineItem("Pagamento", if (payment == 0) "À vista" else "Parcelado") }
                Button(onClick = {
                    items = items.map { if (it.name in selected) it.copy(state = 2) else it }
                    selected = emptySet(); mode = "Histórico de aquisições"
                }, modifier = Modifier.fillMaxWidth()) { Text("Confirmar compra demonstrativa") }
                TextButton(onClick = { mode = "Compras" }) { Text("Cancelar") }
            }
            else -> {
                val acquired = items.filter { it.state == 2 }
                Plate { LineItem("Dezembro 2026", money(acquired.sumOf { it.cents }))
                    acquired.forEach { item -> RouteRow(item.name, money(item.cents)) { product = item; mode = "Detalhes" } } }
            }
        }
    }
    if (sheet.isNotEmpty()) {
        var name by remember(sheet) { mutableStateOf(if (sheet == "Editar produto") product?.name.orEmpty() else "") }
        var price by remember(sheet) { mutableStateOf(if (sheet == "Editar produto") product?.cents?.let(::formatDemoInput).orEmpty() else "") }
        var pick by remember(sheet) { mutableIntStateOf(0) }
        ModalBottomSheet(onDismissRequest = { sheet = "" }) {
            Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(sheet, style = MaterialTheme.typography.titleLarge)
                if (sheet == "Filtros") {
                    RebuildPills(listOf("Todos", "Na lista", "No carrinho", "Comprado"), filter + 1) { filter = it - 1 }
                    Button(onClick = { sheet = "" }) { Text("Aplicar") }
                } else {
                    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nome") })
                    if (sheet != "Nova coleção") {
                        OutlinedTextField(price, { price = it }, Modifier.fillMaxWidth(), label = { Text("Preço") }, prefix = { Text("R$ ") })
                        RebuildPills(collections, pick) { pick = it }
                    }
                    Button(onClick = {
                        if (sheet == "Nova coleção") collections = (collections + name.trim()).distinct()
                        else {
                            val previous = product
                            val next = ShopItem(name.trim(), collections[pick], previous?.store ?: "Sem loja", demoCents(price), previous?.state ?: 0)
                            if (sheet == "Editar produto") { items = items.map { if (it == previous) next else it }; product = next }
                            else items = items + next.copy(state = 0)
                        }
                        sheet = ""
                    }, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Salvar") }
                }
            }
        }
    }
}
internal fun demoCents(raw: String): Long = raw.trim().replace(',', '.').toBigDecimalOrNull()?.let {
    runCatching { it.movePointRight(2).longValueExact() }.getOrNull()
}?.coerceIn(0, 100_000_000) ?: 0L
internal fun formatDemoInput(cents: Long): String = java.math.BigDecimal.valueOf(cents, 2).toPlainString().replace('.', ',')

private data class Recurrence(val label: String, val cents: Long, val due: Int, val paid: Boolean = false,
    val income: Boolean = false, val subscription: Boolean = false)
private val recurring = listOf(Recurrence("Aluguel", 80000, 5), Recurrence("Luz", 12000, 2),
    Recurrence("Internet", 7000, 8), Recurrence("Condomínio", 50000, 1, true),
    Recurrence("Água", 15000, 3, true), Recurrence("Salário", 100000, 5, income = true))
private val subscriptions = listOf(Recurrence("Streaming", 5500, 13, subscription = true),
    Recurrence("Música", 3500, 17, subscription = true), Recurrence("Nuvem", 5000, 23, subscription = true))

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun DemoRecurring(subscription: Boolean, back: () -> Unit, open: (String) -> Unit) {
    var list by remember { mutableStateOf(if (subscription) subscriptions else recurring) }
    var group by remember { mutableIntStateOf(0) }
    var state by remember { mutableIntStateOf(0) }
    var annual by remember { mutableIntStateOf(0) }
    var month by remember { mutableStateOf(YearMonth.of(2026, 12)) }
    var expanded by remember { mutableStateOf("") }
    var history by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Recurrence?>(null) }
    val paid = list.filter { !it.income && it.paid }.sumOf { it.cents }
    val due = list.filter { !it.income && !it.paid }.sumOf { it.cents }
    val goBack: () -> Unit = { if (history) history = false else back() }
    androidx.activity.compose.BackHandler(history) { history = false }
    RebuildScroll {
        RebuildTitle(if (history) "Histórico" else if (subscription) "Assinaturas" else "Fixos e recorrências", goBack) {
            TextButton(onClick = { selected = null; sheet = "Nova recorrência" }) { Text("+") }
        }
        if (!subscription) MonthLabel(month) { month = month.plusMonths(it) }
        if (history) Plate { Text("Total realizado", style = MaterialTheme.typography.titleMedium)
            Text(money(paid), style = MaterialTheme.typography.headlineMedium)
            list.filter { it.paid }.forEach { LineItem(it.label, money(it.cents)) } }
        else {
            Plate {
                if (subscription) RebuildPills(listOf("Mensal", "Anual"), annual) { annual = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (subscription) "Custo equivalente" else "Total comprometido", Modifier.weight(1f))
                    TextButton(onClick = { history = true }) { Text("Histórico ›") }
                }
                Text(money((paid + due) * if (annual == 1) 12 else 1), style = MaterialTheme.typography.headlineMedium)
                if (!subscription) {
                    Meter(if (paid + due > 0) paid.toFloat() / (paid + due) else 0f, Income)
                    LineItem("Pago", money(paid), Income); LineItem("Em aberto", money(due), Warning)
                    Text("${list.count { !it.income && it.paid }} de ${list.count { !it.income }} contas pagas", color = Muted)
                } else LineItem("Próxima cobrança", list.minByOrNull { it.due }?.label ?: "—")
            }
            if (!subscription) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).clickable { group = 2 }) { Plate { Text("Receitas recorrentes"); Text(money(list.filter { it.income }.sumOf { it.cents }), color = Income) } }
                    Box(Modifier.weight(1f).clickable { open("Limites") }) { Plate { Text("Limites do mês"); Text("Por categoria", color = Muted) } }
                }
                Plate { RouteRow("Assinaturas", "3 ativas") { open("Assinaturas") } }
                RebuildPills(listOf("Todos", "Despesas", "Receitas"), group) { group = it }
            }
            RebuildPills(if (group == 2) listOf("A receber", "Todas", "Recebidas") else listOf("Em aberto", "Todas", "Pagas"), state) { state = it }
            val filtered = list.filter { (group == 0 || it.income == (group == 2)) && (state == 1 || it.paid == (state == 2)) }
            if (filtered.isEmpty()) Text("Nenhuma recorrência neste recorte.")
            filtered.forEach { value -> Plate {
                RouteRow(value.label, money(value.cents)) { expanded = if (expanded == value.label) "" else value.label }
                Text("Dia ${value.due.toString().padStart(2, '0')} · " +
                    if (value.paid) (if (value.income) "Recebido" else "Pago") else if (value.due < 4) "Atrasado" else "Próximo",
                    color = if (value.paid) Income else if (value.due < 4) Expense else Warning)
                if (expanded == value.label) Row {
                    TextButton(onClick = { selected = value; sheet = "Editar recorrência" }) { Text("Gerenciar") }
                    TextButton(onClick = { selected = value; sheet = if (value.paid) "Desfazer pagamento" else "Registrar pagamento" }) {
                        Text(if (value.paid) "Desfazer" else if (value.income) "Marcar recebido" else "Marcar pago")
                    }
                }
            } }
        }
    }
    if (sheet.isNotEmpty()) {
        val previous = selected
        var name by remember(sheet) { mutableStateOf(previous?.label.orEmpty()) }
        var amount by remember(sheet) { mutableStateOf(previous?.cents?.let(::formatDemoInput).orEmpty()) }
        var day by remember(sheet) { mutableStateOf(previous?.due?.toString() ?: "5") }
        var type by remember(sheet) { mutableIntStateOf(if (previous?.income == true) 1 else 0) }
        ModalBottomSheet(onDismissRequest = { sheet = "" }) {
            Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(sheet, style = MaterialTheme.typography.titleLarge)
                if (sheet.endsWith("recorrência")) {
                    RebuildPills(listOf("Despesa fixa", "Receita fixa"), type) { type = it }
                    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nome") })
                    OutlinedTextField(day, { day = it }, Modifier.fillMaxWidth(), label = { Text("Vencimento") })
                } else if (previous != null) LineItem(previous.label, money(previous.cents))
                OutlinedTextField(amount, { amount = it }, Modifier.fillMaxWidth(), label = { Text("Valor") })
                Button(onClick = {
                    val next = Recurrence(name.trim(), demoCents(amount), day.toIntOrNull()?.coerceIn(1, 31) ?: 5,
                        if (sheet.endsWith("recorrência")) previous?.paid ?: false else previous?.paid != true,
                        type == 1, subscription)
                    list = if (previous == null) list + next else list.map { if (it == previous) next else it }
                    sheet = ""
                }, enabled = name.isNotBlank() && demoCents(amount) > 0, modifier = Modifier.fillMaxWidth()) { Text("Confirmar") }
            }
        }
    }
}
