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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.FlowRow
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
internal fun ShoppingScreen(repository: ShoppingRepository, monthlyBalance: Long?) {
    val records by repository.items.collectAsStateWithLifecycle(initialValue = emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var kind by rememberSaveable { mutableStateOf(ListKind.SHOPPING) }
    var filter by rememberSaveable { mutableStateOf<ListStatus?>(null) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(ShoppingSort.RECENT) }
    var editorId by rememberSaveable { mutableStateOf<Long?>(null) }
    var purchaseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var shareUnavailable by remember { mutableStateOf(false) }
    val list = remember(records, kind) { records.filter { it.kind == kind } }
    val categories = remember(list) { list.map { it.category }.filter { it.isNotBlank() }.distinct().sorted() }
    val activeCategory = category?.takeIf { it in categories }
    val visible = remember(list, filter, activeCategory, query, sort) {
        filterShoppingItems(list, filter, activeCategory, query, sort)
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
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = AlfaTokens.ScreenPadding, end = AlfaTokens.ScreenPadding,
            top = AlfaTokens.ScreenPadding, bottom = AlfaTokens.ScreenPadding + LocalBottomBarClearance.current,
        ),
        verticalArrangement = Arrangement.spacedBy(AlfaTokens.Gap),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Compras", Modifier.weight(1f), style = AlfaTokens.Title)
                Button(onClick = { editorId = 0 }, enabled = !busy) { Text("+ Novo item") }
            }
        }
        item {
            AlfaSegments(ListKind.entries.map { it.label }, kind.ordinal) {
                kind = ListKind.entries[it]
                filter = null
                category = null
                query = ""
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
                        putExtra(Intent.EXTRA_TEXT, shoppingShareText(kind, visible))
                    }
                    try {
                        context.startActivity(Intent.createChooser(shareIntent, "Compartilhar lista"))
                    } catch (_: ActivityNotFoundException) {
                        shareUnavailable = true
                    }
                },
            )
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(filter == null, { filter = null }, { Text("Todos") })
                ListStatus.entries.forEach { status ->
                    FilterChip(filter == status, { filter = status }, { Text(status.label) })
                }
            }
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
                else TextButton(onClick = { query = ""; filter = null; category = null }) {
                    Text("Limpar busca e filtros")
                }
            }
        }
        items(visible, key = { it.id }) { entry ->
            ShoppingRow(entry, enabled = !busy, onEdit = { editorId = entry.id }) { status ->
                if (status == ListStatus.BOUGHT && entry.price != null && entry.expenseId == null) {
                    purchaseId = entry.id
                } else {
                    update { repository.status(entry, status, false) }
                }
            }
        }
        if (error != null) item { Text(error.orEmpty(), color = MaterialTheme.colorScheme.error) }
    }

    if (shareUnavailable) AlertDialog(
        onDismissRequest = { shareUnavailable = false },
        title = { Text("Compartilhamento indisponível") },
        text = { Text("O Android não encontrou um aplicativo para receber a lista.") },
        confirmButton = { TextButton(onClick = { shareUnavailable = false }) { Text("Fechar") } },
    )

    val editing = records.firstOrNull { it.id == editorId }
    if (editorId == 0L || editing != null) {
        ModalBottomSheet(onDismissRequest = { if (!busy) editorId = null },
            shape = AlfaTokens.Sheet, containerColor = MaterialTheme.colorScheme.surface,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            ShoppingEditor(editing, kind, busy, error, onSave = { entry ->
                update(onSuccess = { editorId = null }) { repository.save(entry) }
            }, onDelete = editing?.let { entry ->
                { update(onSuccess = { editorId = null }) { repository.delete(entry) } }
            })
        }
    }
    records.firstOrNull { it.id == purchaseId }?.let { entry ->
        AlertDialog(
            onDismissRequest = { if (!busy) purchaseId = null },
            title = { Text("Registrar essa compra?") },
            text = { Text("Ao lançar o gasto, ${formatMoney(entry.price ?: 0)} entra nas saídas de hoje.") },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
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
private fun ShoppingRow(entry: ShoppingItem, enabled: Boolean, onEdit: () -> Unit, onStatus: (ListStatus) -> Unit) {
    var menu by remember { mutableStateOf(false) }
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
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    ListStatus.entries.forEach { value ->
                        DropdownMenuItem(text = { Text(value.label) }, onClick = { menu = false; onStatus(value) })
                    }
                }
            }
            CategoryTag("Prioridade ${entry.priority.label.lowercase()}")
            if (entry.category.isNotBlank()) Box(Modifier.weight(1f)) { CategoryTag(entry.category) }
        }
    }
}

@Composable
private fun ShoppingEditor(item: ShoppingItem?, initialKind: ListKind, busy: Boolean, error: String?,
    onSave: (ShoppingItem) -> Unit, onDelete: (() -> Unit)?) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(item?.name.orEmpty()) }
    var priceText by rememberSaveable { mutableStateOf(item?.price?.let(::moneyInput).orEmpty()) }
    var kind by rememberSaveable { mutableStateOf(item?.kind ?: initialKind) }
    var priority by rememberSaveable { mutableStateOf(item?.priority ?: ListPriority.MEDIUM) }
    var category by rememberSaveable { mutableStateOf(item?.category.orEmpty()) }
    var platform by rememberSaveable { mutableStateOf(item?.platform.orEmpty()) }
    var link by rememberSaveable { mutableStateOf(item?.link.orEmpty()) }
    var notes by rememberSaveable { mutableStateOf(item?.notes.orEmpty()) }
    var details by rememberSaveable { mutableStateOf(item != null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val price = parseMoney(priceText)
    val webLink = link.trim().takeIf { Uri.parse(it).scheme in listOf("http", "https") }
    Column(
        Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = AlfaTokens.ScreenPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(if (item == null) "Novo item" else "Editar item", style = AlfaTokens.Title)
        AlfaSegments(ListKind.entries.map { it.label }, kind.ordinal, !busy) { kind = ListKind.entries[it] }
        AlfaField(name, { name = it }, label = { Text("Nome") }, singleLine = true,
            enabled = !busy, modifier = Modifier.fillMaxWidth())
        AlfaField(priceText, { priceText = it }, label = { Text("Preço em reais · opcional") },
            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
        Text("Prioridade", style = MaterialTheme.typography.labelLarge)
        AlfaSegments(ListPriority.entries.map { it.label }, priority.ordinal, !busy) { priority = ListPriority.entries[it] }
        TextButton(onClick = { details = !details }) { Text(if (details) "Ocultar detalhes" else "Categoria, loja e link") }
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
        Button(onClick = {
            onSave(ShoppingItem(name.trim(), kind, price, category.trim(), priority,
                platform.trim(), link.trim(), notes.trim(), id = item?.id ?: 0L))
        }, enabled = !busy && name.isNotBlank() && (priceText.isBlank() || price != null),
            modifier = Modifier.fillMaxWidth()) { Text("Salvar item") }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (onDelete != null) TextButton(enabled = !busy, onClick = { confirmDelete = true }) { Text("Excluir item") }
    }
    if (confirmDelete && onDelete != null) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Excluir este item da lista?") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Excluir") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
    )
}
