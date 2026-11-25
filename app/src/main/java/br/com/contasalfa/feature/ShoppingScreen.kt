package br.com.contasalfa.feature

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.app.AlfaTokens
import br.com.contasalfa.app.LocalBottomBarClearance
import br.com.contasalfa.data.*
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.parseMoney
import br.com.contasalfa.finance.ShoppingSort
import br.com.contasalfa.finance.filterShoppingItems
import br.com.contasalfa.finance.shoppingShareText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShoppingScreen(repository: ShoppingRepository, monthlyBalance: Long?,
    projection: br.com.contasalfa.finance.ShoppingProjection? = null, onTools: (() -> Unit)? = null) {
    val records by repository.items.collectAsStateWithLifecycle(initialValue = emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var priorityFilter by rememberSaveable { mutableStateOf<ListPriority?>(null) }
    var filter by rememberSaveable { mutableStateOf<ListStatus?>(null) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(ShoppingSort.RECENT) }
    var editorId by rememberSaveable { mutableStateOf<Long?>(null) }
    var purchaseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var shareUnavailable by remember { mutableStateOf(false) }
    val list = records
    val categories = remember(list) { list.map { it.category }.filter { it.isNotBlank() }.distinct().sorted() }
    val activeCategory = category?.takeIf { it in categories }
    val visible = remember(list, filter, priorityFilter, activeCategory, query, sort) {
        filterShoppingItems(list, filter, activeCategory, query, sort)
            .filter { priorityFilter == null || it.priority == priorityFilter }
    }
    val cart = remember(records) { records.filter { it.status == ListStatus.CART } }
    val total = remember(cart) { cart.sumOf { it.price ?: 0L } }

    fun update(onSuccess: () -> Unit = {}, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                action()
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "Não foi possível atualizar a lista."
            } finally {
                busy = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("shopping-list"),
        contentPadding = PaddingValues(
            start = AlfaTokens.ScreenPadding, end = AlfaTokens.ScreenPadding,
            top = AlfaTokens.ScreenPadding, bottom = AlfaTokens.ScreenPadding + LocalBottomBarClearance.current,
        ),
        verticalArrangement = Arrangement.spacedBy(AlfaTokens.Gap),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                onTools?.let { ToolsButton(it) }
                Text("Listas", Modifier.weight(1f), style = AlfaTokens.Title)
                Button(onClick = { editorId = 0 }, enabled = !busy) { Text("+ Novo item") }
            }
        }
        item {
            FinanceCard {
                SectionHeading("Total no carrinho", Icons.Outlined.ShoppingCart)
                Text(formatMoney(total), style = AlfaTokens.Title)
                monthlyBalance?.let {
                    Text("Se comprar tudo, sobra ${formatMoney(it - total)}",
                        style = MaterialTheme.typography.bodyMedium)
                }
                if (cart.any { it.price == null }) Text("Itens sem preço ficam fora do total.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            val statuses = listOf<ListStatus?>(null) + ListStatus.entries
            AlfaSegments(statuses.map { it?.label ?: "Todos" }, statuses.indexOf(filter)) {
                filter = statuses[it]
            }
            if (list.isNotEmpty()) Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(priorityFilter == null, { priorityFilter = null }, { Text("Toda prioridade") })
                ListPriority.entries.forEach { priority ->
                    FilterChip(priorityFilter == priority,
                        { priorityFilter = priority.takeUnless { it == priorityFilter } }, { Text(priority.label) })
                }
            }
        }
        if (list.isNotEmpty()) item {
            ShoppingListControls(
                query = query,
                onQueryChange = { query = it },
                sort = sort,
                onSortChange = { sort = it },
                visibleCount = visible.size,
                onShare = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shoppingShareText(ListKind.SHOPPING, visible))
                    }
                    try {
                        context.startActivity(Intent.createChooser(shareIntent, "Compartilhar lista"))
                    } catch (_: ActivityNotFoundException) {
                        shareUnavailable = true
                    }
                },
            )
        }
        if (categories.size >= 2) item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { tag ->
                    CategoryTag(tag, tag == activeCategory) { category = if (tag == activeCategory) null else tag }
                }
            }
        }
        if (visible.isEmpty()) item {
            FinanceCard {
                Text(if (list.isEmpty()) "Sua lista está vazia" else "Nenhum item com esses filtros",
                    fontWeight = FontWeight.SemiBold)
                if (list.isEmpty()) Text("Use + Novo item para adicionar o primeiro.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                else TextButton(onClick = { query = ""; filter = null; priorityFilter = null; category = null }) {
                    Text("Limpar busca e filtros")
                }
            }
        }
        items(visible, key = { it.id }) { entry ->
            ShoppingRow(entry, enabled = !busy, projection = projection, onEdit = { editorId = entry.id }) { status ->
                if (status == ListStatus.BOUGHT && entry.price != null && entry.expenseId == null) {
                    purchaseId = entry.id
                } else {
                    update { repository.status(entry, status, false) }
                }
            }
        }
        if (error != null) item { Text(error.orEmpty(), color = MaterialTheme.colorScheme.error) }
    }

    if (shareUnavailable) ArcanumSheet(
        onDismissRequest = { shareUnavailable = false },
        title = { Text("Compartilhamento indisponível") },
        text = { Text("O Android não encontrou um aplicativo para receber a lista.") },
        confirmButton = { SheetButton(onClick = { shareUnavailable = false }) { Text("Fechar") } },
    )

    val editing = records.firstOrNull { it.id == editorId }
    if (editorId == 0L || editing != null) {
        key(editorId) {
            ShoppingEditor(editing, busy, error, onCancel = { if (!busy) editorId = null }, onSave = { entry ->
                update(onSuccess = {
                    editorId = null
                    if (entry.status == ListStatus.BOUGHT && editing?.status != ListStatus.BOUGHT && entry.price != null && entry.expenseId == null) {
                        purchaseId = entry.id
                    }
                }) { repository.save(entry, updateStatus = true) }
            }, onDelete = editing?.let { entry ->
                { update(onSuccess = { editorId = null }) { repository.delete(entry) } }
            })
        }
    }
    records.firstOrNull { it.id == purchaseId }?.let { entry ->
        ArcanumSheet(
            onDismissRequest = { if (!busy) purchaseId = null },
            title = { Text("Registrar essa compra?") },
            text = { Text("Ao lançar o gasto, ${formatMoney(entry.price ?: 0)} entra nas saídas de hoje.") },
            confirmButton = {
                SheetButton(enabled = !busy, onClick = {
                    update({ purchaseId = null }) { repository.status(entry, ListStatus.BOUGHT, true) }
                }) { Text("Lançar gasto") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = {
                    update({ purchaseId = null }) { repository.status(entry, ListStatus.BOUGHT, false) }
                }) { Text("Só marcar") }
            },
        )
    }
}

@Composable
private fun ShoppingListControls(
    query: String,
    onQueryChange: (String) -> Unit,
    sort: ShoppingSort,
    onSortChange: (ShoppingSort) -> Unit,
    visibleCount: Int,
    onShare: () -> Unit,
) {
    var showSort by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Buscar na lista") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            shape = AlfaTokens.Card,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Limpar busca")
                    }
                }
            } else null,
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (visibleCount == 1) "1 item" else "$visibleCount itens",
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box {
                TextButton(onClick = { showSort = true }) {
                    Text(sort.label)
                    Icon(Icons.Default.ArrowDropDown, contentDescription = "Ordenar lista")
                }
                DropdownMenu(expanded = showSort, onDismissRequest = { showSort = false }) {
                    ShoppingSort.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = { onSortChange(option); showSort = false },
                        )
                    }
                }
            }
            IconButton(onClick = onShare, enabled = visibleCount > 0) {
                Icon(Icons.Outlined.Share, contentDescription = "Compartilhar itens exibidos")
            }
        }
    }
}

@Composable
private fun ShoppingRow(entry: ShoppingItem, enabled: Boolean,
    projection: br.com.contasalfa.finance.ShoppingProjection?, onEdit: () -> Unit, onStatus: (ListStatus) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var simulate by rememberSaveable { mutableStateOf(false) }
    val estimate = projection.takeUnless { entry.status == ListStatus.BOUGHT }
    val price = entry.price
    FinanceCard {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onEdit).padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                if (entry.platform.isNotBlank()) Text(entry.platform, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(entry.price?.let(::formatMoney) ?: "Sem preço", style = MaterialTheme.typography.labelLarge)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box {
                FilterChip(entry.status == ListStatus.BOUGHT, { menu = true }, { Text(entry.status.label) },
                    enabled = enabled)
                if (menu) ArcanumSheet(
                    onDismissRequest = { menu = false },
                    title = { Text("Status da compra") },
                    text = {
                        ListStatus.entries.forEach { value ->
                            val selected = value == entry.status
                            Surface(
                                onClick = { menu = false; if (!selected) onStatus(value) },
                                modifier = Modifier.fillMaxWidth(), shape = AlfaTokens.Card,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(value.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                    if (selected) Text("Atual", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    },
                )
            }
            CategoryTag("Prioridade ${entry.priority.label.lowercase()}")
            if (entry.category.isNotBlank()) Box(Modifier.weight(1f)) { CategoryTag(entry.category) }
        }
        if (estimate != null && price != null) {
            androidx.compose.material3.AssistChip(
                onClick = { simulate = true },
                label = { Text(estimate.label(price)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
            TextButton(onClick = { simulate = true }) { Text("E se parcelar?") }
        }
    } 
    if (simulate && estimate != null && price != null) InstallmentProjection(entry.name, price, estimate) { simulate = false }

}

@Composable
private fun ShoppingEditor(item: ShoppingItem?, busy: Boolean, error: String?,
    onCancel: () -> Unit, onSave: (ShoppingItem) -> Unit, onDelete: (() -> Unit)?) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(item?.name.orEmpty()) }
    var priceText by rememberSaveable { mutableStateOf(item?.price?.let(::moneyInput).orEmpty()) }
    var status by rememberSaveable { mutableStateOf(item?.status ?: ListStatus.OPEN) }
    var priority by rememberSaveable { mutableStateOf(item?.priority ?: ListPriority.MEDIUM) }
    var category by rememberSaveable { mutableStateOf(item?.category.orEmpty()) }
    var platform by rememberSaveable { mutableStateOf(item?.platform.orEmpty()) }
    var link by rememberSaveable { mutableStateOf(item?.link.orEmpty()) }
    var notes by rememberSaveable { mutableStateOf(item?.notes.orEmpty()) }
    var details by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val price = parseMoney(priceText)
    val webLink = link.trim().takeIf { Uri.parse(it).scheme in listOf("http", "https") }
    if (confirmDelete && onDelete != null) {
        ArcanumSheet(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Excluir este item da lista?") },
            confirmButton = { SheetButton(onClick = { confirmDelete = false; onDelete() }, destructive = true) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
        return
    }
    ArcanumSheet(
        onDismissRequest = onCancel,
        title = { Text(if (item == null) "Novo item" else "Editar item") },
        text = {
        AlfaField(name, { name = it }, label = { Text("Nome") }, singleLine = true,
            enabled = !busy, modifier = Modifier.fillMaxWidth())
        SheetMoneyField(priceText, { priceText = it }, "Preço · opcional", !busy)
        Text("Prioridade", style = MaterialTheme.typography.labelLarge)
        AlfaSegments(ListPriority.entries.map { it.label }, priority.ordinal, !busy) { priority = ListPriority.entries[it] }
        if (item != null) {
            Text("Status", style = MaterialTheme.typography.labelLarge)
            AlfaSegments(ListStatus.entries.map { it.label }, status.ordinal, !busy) { status = ListStatus.entries[it] }
        }
        TextButton(onClick = { details = !details }) { Text(if (details) "Ocultar detalhes" else "Mais detalhes") }
        if (details) {
            AlfaField(category, { category = it }, label = { Text("Categoria") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            AlfaField(platform, { platform = it }, label = { Text("Loja ou plataforma") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            AlfaField(link, { link = it }, label = { Text("Link da loja") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            if (webLink != null) TextButton(onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webLink))) }
            }) { Text("Abrir link") }
            AlfaField(notes, { notes = it }, label = { Text("Observação") }, modifier = Modifier.fillMaxWidth())
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (onDelete != null) TextButton(enabled = !busy, onClick = { confirmDelete = true }) { Text("Excluir item") }
        },
        confirmButton = {
            SheetButton(onClick = {
                onSave(ShoppingItem(name.trim(), item?.kind ?: ListKind.SHOPPING, price, category.trim(), priority,
                    platform.trim(), link.trim(), notes.trim(), status, item?.expenseId, item?.id ?: 0L))
            }, enabled = !busy && name.isNotBlank() && (priceText.isBlank() || price != null)) { Text("Salvar item") }
        },
        dismissButton = { TextButton(onClick = onCancel, enabled = !busy) { Text("Cancelar") } },
    )
}


@Composable
private fun InstallmentProjection(
    name: String, price: Long, projection: br.com.contasalfa.finance.ShoppingProjection, close: () -> Unit,
) {
    var count by rememberSaveable { mutableStateOf("2") }
    val parcels = count.toIntOrNull()?.takeIf { it in 1..24 }
    ArcanumSheet(onDismissRequest = close, title = { Text("Simular parcelas") }, text = {
        Text(name)
        LeadDaysField(count, { count = it }, "Número de parcelas · 1 a 24")
        if (parcels != null) {
            val results = projection.installments(price, parcels)
            val fits = results.all { it.second >= 0L }
            val amount = price / parcels
            val extra = price % parcels
            Text(if (extra == 0L) "${parcels}x de ${formatMoney(amount)}"
                else "$extra × ${formatMoney(amount + 1)} e ${parcels - extra} × ${formatMoney(amount)}")
            Text(if (fits) "Cabe em todos os meses simulados." else "Há meses em que a parcela passa da sobra.",
                color = if (fits) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
            results.forEach { (month, balance) ->
                OverviewLine(monthLabel(month), "Sobra após a parcela", formatMoney(balance))
            }
        }
    })
}
