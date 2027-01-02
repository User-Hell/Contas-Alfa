package br.com.contasalfa.feature

import androidx.compose.ui.graphics.lerp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.app.AlfaTokens
import br.com.contasalfa.app.LocalBottomBarClearance
import br.com.contasalfa.data.*
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.parseMoney
import br.com.contasalfa.finance.ShoppingSort
import br.com.contasalfa.finance.filterShoppingItems
import br.com.contasalfa.finance.shoppingShareText
import br.com.contasalfa.finance.shoppingStoreKey
import br.com.contasalfa.finance.shoppingStoreLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShoppingScreen(repository: ShoppingRepository, monthlyBalance: Long?,
    projection: br.com.contasalfa.finance.ShoppingProjection? = null, onTools: (() -> Unit)? = null,
    detailId: Long?, onBackToHome: (() -> Unit)? = null,
    onCheckoutVisibility: (Boolean) -> Unit = {}, onProductDetailChanged: (Long?) -> Unit) = ReferenceTheme(ReferencePalette.SHOPPING) {
    var reversalProductId by rememberSaveable { mutableStateOf<Long?>(null) }
    val loadedRecords by repository.items.collectAsStateWithLifecycle(initialValue = null)
    val records = loadedRecords.orEmpty()
    val checkoutCosts by remember(repository) { repository.observeCheckoutCosts() }.collectAsStateWithLifecycle(emptyMap())
    val checkoutProducts by remember(repository) { repository.checkoutProductIds() }.collectAsStateWithLifecycle(emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var priorityFilter by rememberSaveable { mutableStateOf<ListPriority?>(null) }
    var activeOnly by rememberSaveable { mutableStateOf(true) }
    var filter by rememberSaveable { mutableStateOf<ListStatus?>(null) }
    var collapsedStages by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var grid by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf(ShoppingSort.DEFAULT) }
    var editorId by rememberSaveable { mutableStateOf<Long?>(null) }
    var simulationItemId by rememberSaveable { mutableStateOf<Long?>(null) }
    var acquisitionHistory by rememberSaveable { mutableStateOf(false) }
    var showSummary by rememberSaveable { mutableStateOf(false) }
    var showingFilters by rememberSaveable { mutableStateOf(false) }
    var purchaseId by rememberSaveable { mutableStateOf<Long?>(null) }
    val checkoutShown = purchaseId != null
    androidx.compose.runtime.DisposableEffect(checkoutShown) {
        onCheckoutVisibility(checkoutShown)
        onDispose { onCheckoutVisibility(false) }
    }
    var scopedCartIds by rememberSaveable { mutableStateOf(longArrayOf()) }
    var platform by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var failedShare by remember { mutableStateOf<String?>(null) }
    val collections by repository.collections.collectAsStateWithLifecycle(emptyList())
    val memberships by repository.collectionProducts.collectAsStateWithLifecycle(emptyList())
    val membersByCollection = remember(memberships) { memberships.groupBy { it.collectionId } }
    var collectionId by rememberSaveable { mutableStateOf<String?>(null) }
    var managingCollections by rememberSaveable { mutableStateOf(false) }
    val collection = collections.firstOrNull { it.id == collectionId }
    val scopedIds = collection?.let { item -> membersByCollection[item.id].orEmpty().mapTo(hashSetOf()) { it.productId } }
    val list = remember(records, scopedIds) { if (scopedIds == null) records else records.filter { it.id in scopedIds } }
    val categories = remember(list) { list.map { it.category }.filter { it.isNotBlank() }.distinct().sorted() }
    val activeCategory = category?.takeIf { it in categories }
    val platforms = remember(list) {
        list.map { shoppingStoreLabel(it.platform) }.filter { it.isNotBlank() }
            .distinctBy(::shoppingStoreKey).sortedBy(::shoppingStoreKey)
    }
    val activePlatform = platform?.let(::shoppingStoreKey)
        ?.takeIf { key -> platforms.any { shoppingStoreKey(it) == key } }
    val visible = remember(list, activeOnly, filter, priorityFilter, activeCategory, activePlatform, query, sort) {
        filterShoppingItems(list, filter, activeCategory, query, sort)
            .filter { (!activeOnly || it.status != ListStatus.BOUGHT) && (priorityFilter == null || it.priority == priorityFilter) &&
                (activePlatform == null || shoppingStoreKey(it.platform) == activePlatform) }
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

    fun changeStatus(entry: ShoppingItem, status: ListStatus) {
        when {
            status == ListStatus.BOUGHT && entry.price != null && entry.expenseId == null -> purchaseId = entry.id
            entry.status == ListStatus.BOUGHT && status == ListStatus.CART && entry.id in checkoutProducts -> reversalProductId = entry.id
            else -> update { repository.status(entry, status, false) }
        }
    }

    val shoppingModules = rememberScreenModules("Carrinho", "Coleções", "Busca e filtros")
    val detail = records.firstOrNull { it.id == detailId }
    br.com.contasalfa.app.HideTabsOnDetail(detail != null || checkoutShown || acquisitionHistory)
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    if (managingCollections) {
        CollectionManager(collections, memberships, busy, error, { managingCollections = false },
            { item -> update { repository.deleteCollection(item) } },
            create = { item, complete -> update(complete) { repository.saveCollection(item.id, item.name, item.icon, item.tint) } },
            undoCreate = { item, complete -> update(complete) { repository.deleteCollection(item) } })
    }
    if (showingFilters) {
        ShoppingSelectionSheet(activeOnly, filter, priorityFilter, categories, activeCategory, platforms, activePlatform,
            source = list, query = query, resetSearch = { query = "" }, initialSort = sort, onSort = { sort = it }, onClose = { showingFilters = false }) { onlyActive, status, priority, selectedCategory, selectedPlatform ->
            activeOnly = onlyActive
            filter = status
            priorityFilter = priority
            category = selectedCategory
            platform = selectedPlatform
            showingFilters = false
        }
    }
    if (acquisitionHistory) {
        AcquisitionHistory(repository) { acquisitionHistory = false }
        return@ReferenceTheme
    }
    purchaseId?.let { id ->
        val selected = when (id) {
            -1L -> cart
            SCOPED_CART_DRAFT_ID -> cart.filter { it.id in scopedCartIds }
            else -> records.filter { it.id == id }
        }
        if (selected.isEmpty()) FinanceScreen(title = "Revisar compra") {
            ArcanumBackButton(onClick = { purchaseId = null })
            if (loadedRecords == null) ReferenceLoading() else Text("Nenhum produto disponível para revisar.")
        } else key(id) {
            CheckoutReview(repository, id.toString(), selected, busy, error,
                close = { if (!busy) purchaseId = null },
                scopeLabel = if (id == SCOPED_CART_DRAFT_ID) "Itens do recorte selecionado" else null,
            ) { command ->
                update({ purchaseId = null }) { repository.confirmCheckout(command) }
            }
        }
        return@ReferenceTheme
    }
    androidx.activity.compose.BackHandler(enabled = detailId != null) { onProductDetailChanged(null) }
    if (detailId != null && detail == null) {
        FinanceScreen(title = null, referencePalette = ReferencePalette.SHOPPING) {
            ArcanumInternalHeader("Detalhes do produto", { onProductDetailChanged(null) })
            if (loadedRecords == null) ReferenceLoading() else Text("Produto indisponível.")
        }
    } else if (detail != null) {
        val photo by remember(repository, detail.id) { repository.observeProductPhoto(detail.id) }
            .collectAsStateWithLifecycle(null)
        val bitmap = rememberProductBitmap(photo?.jpeg)
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) update {
                repository.setProductPhoto(detail.id, encodeProductPhoto(context.contentResolver, uri))
            }
        }
        var removePhoto by rememberSaveable(detail.id) { mutableStateOf(false) }
        if (removePhoto) ArcanumSheet(onDismissRequest = { removePhoto = false },
            title = { Text("Remover foto do produto?") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShoppingThumbnail(bitmap, detail.name, 64.dp)
                    Text(detail.name, style = MaterialTheme.typography.titleSmall)
                }
                ReadingNote("Só a imagem será removida. O item continua na lista.")
            },
            confirmButton = { SheetButton(destructive = true, enabled = !busy, onClick = {
                removePhoto = false
                update { repository.setProductPhoto(detail.id, null) }
            }) { Text("Confirmar remoção") } },
            dismissButton = { ContextAction(onClick = { removePhoto = false }) { Text("Cancelar") } })
        FinanceScreen(title = null, referencePalette = ReferencePalette.SHOPPING) {
            val product = rememberScreenModules("Foto", "Produto", "Simulação", "Classificação e vínculos")
            product.Header("Detalhes do Produto", section = "Compras") {
                ReferenceHeader({ onProductDetailChanged(null) }, onTools) {
                    Text("Detalhes do Produto", style = MaterialTheme.typography.titleMedium)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(detail.name,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.onSurface)
                androidx.compose.material3.FilledTonalButton(enabled = !busy, onClick = { editorId = detail.id }) { Text("Editar") }
            }
            product.visible.forEach { index ->
                androidx.compose.runtime.key(index) {
                    product.Block(index) {
                        when (index) {
                            0 -> {
                                Box(Modifier.fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(20.dp))
                                    .background(shoppingColor(0xFF302D40, MaterialTheme.colorScheme.primaryContainer)), contentAlignment = Alignment.Center) {
                                    if (bitmap != null) Image(bitmap, "Foto de ${detail.name}", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    else ReferenceItemGlyph(detail.name, Modifier.size(58.dp), shoppingColor(0xFFAA94FF, MaterialTheme.colorScheme.primary))
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    FilledTonalButton(modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        enabled = !busy, onClick = { picker.launch("image/*") },
                                        shape = RoundedCornerShape(14.dp)) {
                                        Text(if (photo == null) "Adicionar foto" else "Alterar foto",
                                            style = MaterialTheme.typography.labelLarge)
                                    }
                                    if (photo != null) {
                                        FilledTonalIconButton(modifier = Modifier.size(48.dp), enabled = !busy,
                                            shape = RoundedCornerShape(14.dp), onClick = { removePhoto = true }) {
                                            Icon(br.com.contasalfa.app.ArcanumLineIcons.Trash, "Remover foto",
                                                Modifier.size(20.dp), tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                            1 -> {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    AmountLine("Preço do produto", detail.price?.let(::formatMoney) ?: "Preço desconhecido",
                                        listOf(detail.category, detail.platform).filter(String::isNotBlank).joinToString(" · "), strong = true)
                                    ShoppingPriority(detail.priority, !busy) { priority ->
                                        update { repository.save(detail.copy(priority = priority)) }
                                    }
                                    if (detail.id in checkoutProducts) {
                                        FormLabel("Compra confirmada", br.com.contasalfa.app.ArcanumLineIcons.Check)
                                        checkoutCosts[detail.id]?.let { paid ->
                                            AmountLine("Custo na aquisição", formatMoney(paid))
                                        }
                                    } else ShoppingStatusSegments(detail.status, !busy) { changeStatus(detail, it) }
                                    val uri = remember(detail.link) { Uri.parse(detail.link).takeIf { it.scheme in listOf("http", "https") } }
                                    if (uri != null) androidx.compose.material3.FilledTonalButton(onClick = {
                                        try { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                        catch (_: ActivityNotFoundException) { error = "Nenhum aplicativo disponível para abrir o link." }
                                    }) { Text("Ver link") }
                                }
                            }
                            2 -> {
                                if (detail.status != ListStatus.BOUGHT) FinanceCard {
                                    PanelTitle("Quando dá para comprar?",br.com.contasalfa.app.ArcanumLineIcons.Calendar)
                                    OverviewLine("Preço estimado", "", detail.price?.let(::formatMoney) ?: "Não informado")
                                    monthlyBalance?.let { OverviewLine("Disponível agora", "", formatMoney(it)) }
                                    detail.price?.let { price ->
                                        val available = monthlyBalance
                                        if (price > 0L && available != null) {
                                            androidx.compose.material3.LinearProgressIndicator(
                                                progress = { (available.toDouble() / price).coerceIn(0.0, 1.0).toFloat() },
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                        projection?.let { Text(it.label(price), style = MaterialTheme.typography.labelMedium) }
                                    }
                                    OutlinedButton(onClick = { simulationItemId = detail.id }, enabled = !busy && detail.price != null,
                                        modifier = Modifier.fillMaxWidth()) {
                                        Text("Simular compra completa")
                                    }
                                }
                            }
                            3 -> {
                                FinanceCard {
                                    PanelTitle("Classificação e vínculos",br.com.contasalfa.app.ArcanumLineIcons.Target)
                                    val linkedGoal by remember(repository, detail.id) { repository.observeProductGoal(detail.id) }
                                        .collectAsStateWithLifecycle(null)
                                    val goals by remember(repository) { repository.checkoutGoals() }.collectAsStateWithLifecycle(emptyList())
                                    OverviewLine("Loja", "", detail.platform.ifBlank { "Sem loja" })
                                    HorizontalDivider()
                                    OverviewLine("Categoria", "", detail.category.ifBlank { "Sem categoria" })
                                    HorizontalDivider()
                                    Text("Meta vinculada", style = MaterialTheme.typography.labelLarge)
                                    if (goals.isEmpty() && linkedGoal == null) {
                                        ArcanumEmptyMessage("Crie uma meta para vincular este item.", br.com.contasalfa.app.ArcanumLineIcons.Target)
                                    }
                                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        goals.forEach { goal ->
                                            val id = goal.account.id
                                            val selected = linkedGoal?.goalId == id
                                            ProductLink(goal.account.name, selected, !busy, single = true) {
                                                update { repository.setProductGoal(detail.id, id.takeUnless { selected }) }
                                            }
                                        }
                                    }
                                    goals.firstOrNull { it.account.id == linkedGoal?.goalId }?.let {
                                        OverviewLine("Guardado na meta", "", formatMoney(it.savedCents))
                                    }
                                    if (linkedGoal != null) OutlinedButton(enabled = !busy, onClick = {
                                        update { repository.setProductGoal(detail.id, null) }
                                    }) { Text("Remover vínculo com meta") }
                                    if (collections.isNotEmpty()) {
                                        HorizontalDivider()
                                        Text("Coleções", style = MaterialTheme.typography.labelLarge)
                                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            collections.forEach { group ->
                                                val included = membersByCollection[group.id].orEmpty().any { it.productId == detail.id }
                                                ProductLink(group.name, included, !busy, single = false) {
                                                    update { repository.setCollectionProduct(group.id, detail.id, !included) }
                                                }
                                            }
                                        }
                                    }
                                    if (detail.notes.isNotBlank()) ReadingNote(detail.notes)
                                    if (detail.expenseId != null) FormLabel("Despesa vinculada", br.com.contasalfa.app.ArcanumLineIcons.Check)
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
            if (detail.status == ListStatus.BOUGHT && detail.id in checkoutProducts) {
                ArcanumActionRow("Estornar aquisição", { error = null; reversalProductId = detail.id }, enabled = !busy)
            } else if (detail.status != ListStatus.BOUGHT && 1 !in product.visible) {
                SheetButton(enabled = !busy, onClick = { changeStatus(detail, ListStatus.BOUGHT) }) {
                    Text("Marcar comprado")
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    } else LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("shopping-list"),
        contentPadding = PaddingValues(
            start = AlfaTokens.ScreenPadding, end = AlfaTokens.ScreenPadding,
            top = if (onTools == null) 12.dp else 0.dp, bottom = AlfaTokens.ScreenPadding + LocalBottomBarClearance.current,
        ),
        verticalArrangement = Arrangement.spacedBy(AlfaTokens.Gap),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val titleModifier=if(loadedRecords!=null) Modifier.testTag("shopping-loaded") else Modifier
                if (onTools != null) ReferenceHeader(onBackToHome,onTools) {
                    Text("Compras",titleModifier,style=MaterialTheme.typography.titleMedium)
                } else Text("Compras",titleModifier,style=MaterialTheme.typography.titleMedium)
                shoppingModules.Header("Compras e Coleções",inline=true) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    val rail=RoundedCornerShape(14.dp)
                    FilledTonalIconButton(onClick=LocalOrganize.current,shape=rail,modifier=Modifier.size(48.dp)) {
                        Icon(br.com.contasalfa.app.ArcanumLineIcons.Sliders,"Organizar esta tela",Modifier.size(20.dp))
                    }
                    if (records.isNotEmpty()) {
                        FilledTonalIconButton(shape=rail,modifier=Modifier.size(48.dp), enabled = visible.isNotEmpty(), onClick = {
                        val snapshot = shoppingShareText(ListKind.SHOPPING, visible)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, snapshot)
                        }
                        try {
                            context.startActivity(Intent.createChooser(shareIntent, "Compartilhar lista"))
                        } catch (_: ActivityNotFoundException) {
                            failedShare = snapshot
                        }
                    }) {
                            Icon(Icons.Outlined.Share, contentDescription = "Compartilhar itens exibidos")
                        }
                        Button(onClick = { editorId = 0 }, modifier=Modifier.weight(1f).heightIn(min=48.dp),enabled = !busy,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = rail) { Text("+ Novo") }
                    }
                    }
                }
            }
        }
        if (loadedRecords == null) {
            item { ReferenceLoading() }
            return@LazyColumn
        }
        if (records.isEmpty()) {
            item {
                ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Cart, "Sua lista está vazia",
                    "Anote o que quer comprar e veja se cabe no orçamento.", Modifier.fillMaxWidth(),
                    primaryLabel = "Novo item", onPrimary = { editorId = 0 })
            }
            return@LazyColumn
        }
        shoppingModules.visible.forEach { index ->
            item(key = "shop-module-$index") {
                shoppingModules.Block(index) {
                    when (index) {
                        0 -> {

                            if (cart.isNotEmpty()) ShoppingCartOverview(cart.size, total, cart.count { it.price == null }, monthlyBalance, busy) { purchaseId = -1L }
                            val scopedCart = visible.filter { it.status == ListStatus.CART }
                            if (scopedCart.isNotEmpty() && scopedCart.size < cart.size) {
                                OutlinedButton(enabled = !busy, onClick = {
                                    scopedCartIds = scopedCart.map { it.id }.toLongArray()
                                    purchaseId = SCOPED_CART_DRAFT_ID
                                }) { Text("Revisar itens do recorte") }
                                Text(
                                    "Total no recorte: ${formatMoney(scopedCart.sumOf { it.price ?: 0L })}",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                        1 -> {

                            CollectionGallery(collections, membersByCollection.mapValues { it.value.size }, records.size, collection?.id,
                                { collectionId = it }, { managingCollections = true })
                            if (collection != null) Text("Filtrando: ${collection.name}")
                        }
                        2 -> {

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ShoppingListControls(
                                    query = query,
                                    onQueryChange = { query = it },
                                    onFilters = { showingFilters = true },
                                    activeFilters = listOfNotNull(priorityFilter, activeCategory, activePlatform).size + (if (activeOnly) 0 else 1) + if (sort == ShoppingSort.DEFAULT) 0 else 1,
                                    grid = grid, onGrid = { grid = it },
                                )
                            }
                        }
                    }
                }
            }
        }
        if (showSummary || !activeOnly || activePlatform != null || collection != null || query.isNotBlank() || priorityFilter != null || activeCategory != null) item(key = "shopping-stages") {
            val total = visible.sumOf { item ->
                if (item.status == ListStatus.BOUGHT) checkoutCosts[item.id] ?: item.price ?: 0L else item.price ?: 0L
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Total do recorte", style = MaterialTheme.typography.labelSmall)
                    Text(formatMoney(total), style = MaterialTheme.typography.titleSmall)
                }
                OutlinedButton(onClick = { showSummary = !showSummary }, shape = AlfaTokens.Card) {
                    Text(if (showSummary) "Ocultar resumo" else "Resumo do recorte")
                }
            }
        }

        if (showSummary) item(key = "shopping-summary") {
            Column(Modifier.padding(bottom = 12.dp)) {
                val costs = visible.associate { item ->
                    item.id to (if (item.status == ListStatus.BOUGHT) checkoutCosts[item.id] ?: item.price else item.price)
                }
                val sections = ListStatus.entries.map { status ->
                    status to visible.filter { it.status == status }.sumOf { costs[it.id] ?: 0L }
                }
                val known = sections.sumOf { it.second }
                val colors = MaterialTheme.colorScheme
                FinanceCard {
                    SectionHeading("Resumo de compras", Icons.Outlined.ShoppingCart)
                    Text(formatMoney(known), style = AlfaTokens.Title)
                    Text("Total conhecido no recorte", style = MaterialTheme.typography.labelMedium)
                    if (known > 0) Row(Modifier.fillMaxWidth().height(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        sections.forEach { (status, amount) ->
                            if (amount > 0) Box(Modifier.weight(amount.toFloat()).fillMaxHeight()
                                .background(when (status) {
                                    ListStatus.BOUGHT -> colors.tertiary
                                    ListStatus.CART -> colors.primary
                                    else -> colors.secondary
                                }))
                        }
                    }
                    sections.forEach { (status, amount) -> OverviewLine(status.label, "", formatMoney(amount)) }
                    if (costs.values.any { it == null }) Text("Itens sem preço ficam fora do total.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (visible.isEmpty()) item {
            ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Cart, "Nenhum item com esses filtros",
                "Amplie a busca para ver mais itens da lista.", secondaryLabel = "Limpar busca e filtros",
                onSecondary = { query = ""; activeOnly = true; filter = null; priorityFilter = null; category = null; platform = null; collectionId = null; sort = ShoppingSort.DEFAULT })
        }
        val byStage = visible.groupBy { it.status }
        listOf(ListStatus.CART, ListStatus.OPEN, ListStatus.BOUGHT).forEach { stage ->
            val stageItems = byStage[stage].orEmpty()
            if (stageItems.isNotEmpty()) {
                val collapsed = stage.name in collapsedStages
                item(key = "shopping-stage-${stage.name}") {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                    Surface(onClick = {
                        collapsedStages = ArrayList(if (collapsed) collapsedStages - stage.name else collapsedStages + stage.name)
                    }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (stage == ListStatus.OPEN) "Na lista" else stage.label, Modifier.weight(1f),
                                style = MaterialTheme.typography.labelLarge)
                            Text("· ${stageItems.size}", style = MaterialTheme.typography.labelMedium)
                            Icon(if (!collapsed) Icons.Default.ArrowDropDown else br.com.contasalfa.app.ArcanumLineIcons.ChevronRight,
                                if (collapsed) "Expandir" else "Recolher", Modifier.size(18.dp))
                        }
                    }
                    if (stage == ListStatus.OPEN) {
                        var showSort by remember { mutableStateOf(false) }
            Box(Modifier.weight(.82f)) {
                androidx.compose.material3.FilledTonalButton(onClick = { showSort = true },shape=RoundedCornerShape(12.dp),contentPadding=PaddingValues(horizontal=8.dp), modifier = Modifier.fillMaxWidth().heightIn(min=48.dp).semantics { contentDescription = "Ordenar lista" }) {
                        Text(if (sort == ShoppingSort.DEFAULT) "Padrão ↕" else sort.label, style = MaterialTheme.typography.labelMedium)
                    }
                DropdownMenu(expanded = showSort, onDismissRequest = { showSort = false }) {
                    ShoppingSort.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = { sort = option; showSort = false },
                        )
                    }
                }
            }
                    }
                    }
                }
                if (!collapsed && grid) {
                    items(stageItems.chunked(2), key = { "pair-${it.first().id}" }) { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { entry ->
                                key(entry.id) {
                                    val photo by remember(repository, entry.id) {
                                        repository.observeProductPhoto(entry.id)
                                    }.collectAsStateWithLifecycle(null)
                                    Surface(onClick = { onProductDetailChanged(entry.id) }, enabled = !busy,
                                        modifier = Modifier.weight(1f), shape = AlfaTokens.Card,
                                        color = MaterialTheme.colorScheme.surface) {
                                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            ShoppingThumbnail(rememberProductBitmap(photo?.jpeg), entry.name, 56.dp)
                                            Text(entry.name, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.titleSmall)
                                            Text(entry.price?.let(::formatMoney) ?: "Sem preço",
                                                style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else if (!collapsed) {
                items(stageItems, key = { it.id }) { entry ->
            ShoppingRow(repository, entry, enabled = !busy, projection = projection, onOpen = { onProductDetailChanged(entry.id) },
                onSimulate = { simulationItemId = entry.id },
                onPriority = { priority -> update { repository.save(entry.copy(priority = priority)) } }) { status -> changeStatus(entry, status) }
        }
                }
            }
        }
        if (!showSummary && activeOnly && activePlatform == null && collection == null &&
            query.isBlank() && priorityFilter == null && activeCategory == null) item(key = "shopping-stages") {
            androidx.compose.material3.FilledTonalButton(onClick = { showSummary = true }) { Text("Resumo do recorte") }
        }
        item(key = "shopping-stores") {
                if (platforms.size >= 2) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(activePlatform == null, { platform = null }, { Text("Todas as lojas") })
                        platforms.forEach { store ->
                            val key = shoppingStoreKey(store)
                            FilterChip(activePlatform == key, { platform = key.takeUnless { it == activePlatform } },
                                { Text(store) }, modifier = Modifier.testTag("shopping-store-$store"))
                        }
                    }
                }
        }
        item {
            ShoppingShortcut("Histórico de aquisições", br.com.contasalfa.app.ArcanumLineIcons.List) {
                acquisitionHistory = true
            }
        }
        if (error != null) item { Text(error.orEmpty(), color = MaterialTheme.colorScheme.error) }
    }

    failedShare?.let { snapshot -> ShareRecovery(snapshot) { failedShare = null } }

    records.firstOrNull { it.id == simulationItemId }?.let { entry ->
        PurchaseSimulatorSheet(repository, entry, projection) { simulationItemId = null }
    }

    var createdProductId by rememberSaveable { mutableStateOf<Long?>(null) }
    if (editorId == 0L) {
        val itemTint = shoppingColor(0xFFE9D5FF, MaterialTheme.colorScheme.primary)
        var photoLoading by remember { mutableStateOf(false) }
        var creating by rememberSaveable { mutableStateOf(false) }
        var collectionName by rememberSaveable { mutableStateOf("") }
        RegistrationWizard(
            title = "Novo item da lista",
            tint = { itemTint },
            choiceDelayMillis = 1_200L,
            steps = listOf(
                RegistrationStep("Nome", "O que você quer comprar?", placeholder = "Ex.: luminária de mesa"),
                RegistrationStep("Valor", "Quanto custa?", RegistrationInput.Money, optional = true,
                    hint = "Ainda sem preço? Pule e informe o valor quando souber."),
                RegistrationStep("Coleção", if (creating) "Nova coleção" else "Em qual coleção fica?", RegistrationInput.Choice,
                    hint = if (creating) null else "Escolha uma coleção existente ou crie uma aqui.",
                    optional = true, autoAdvance = false, editingChoice = creating,
                    cancelChoice = { collectionName = ""; creating = false },
                    options = collections.map { group ->
                        val count = membersByCollection[group.id].orEmpty().size
                        RegistrationChoice(group.id, group.name, br.com.contasalfa.app.ArcanumLineIcons.Cart,
                            tint = group.tint?.let { androidx.compose.ui.graphics.Color(it) }, symbol = group.icon?.takeIf { it.isNotBlank() },
                            detail = when (count) {
                                0 -> "Coleção vazia"
                                1 -> "1 item"
                                else -> "$count itens"
                            })
                    },
                    choiceAction = { select ->
                        if (creating) {
                            OutlinedTextField(collectionName, { collectionName = it.take(80) },
                                Modifier.fillMaxWidth().padding(top = 12.dp), shape = RoundedCornerShape(14.dp),
                                label = { Text("Nome da coleção") }, singleLine = true, enabled = !busy)
                            Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    val id = java.util.UUID.randomUUID().toString()
                                    val submitted = collectionName.trim()
                                    update({
                                        select(id)
                                        creating = false
                                        collectionName = ""
                                    }) { repository.saveCollection(id, submitted) }
                                }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    enabled = !busy && collectionName.isNotBlank(), shape = RoundedCornerShape(14.dp)) {
                                    Text("Criar e selecionar")
                                }
                                ContextAction({ collectionName = ""; creating = false }, Modifier.fillMaxWidth(),
                                    enabled = !busy) { Text("Cancelar") }
                            }
                        } else RegistrationAction("Nova coleção", Modifier.fillMaxWidth(), !busy) { creating = true }
                    }),
                RegistrationStep("Prioridade", "Qual é a prioridade?", RegistrationInput.Choice,
                    options = ListPriority.entries.map { RegistrationChoice(it.name, it.label, level = it.ordinal + 1) }),
                RegistrationStep("Tipo", "Em qual lista fica?", RegistrationInput.Choice,
                    options = ListKind.entries.map { RegistrationChoice(it.name, it.label,
                        if (it == ListKind.SHOPPING) br.com.contasalfa.app.ArcanumLineIcons.Cart
                        else br.com.contasalfa.app.ArcanumLineIcons.Target) }),
                RegistrationStep("Status", "Em que etapa está?", RegistrationInput.Choice,
                    hint = null,
                    options = ListStatus.entries.map { RegistrationChoice(it.name, it.label, when (it) {
                        ListStatus.OPEN -> br.com.contasalfa.app.ArcanumLineIcons.List
                        ListStatus.CART -> br.com.contasalfa.app.ArcanumLineIcons.Cart
                        ListStatus.BOUGHT -> br.com.contasalfa.app.ArcanumLineIcons.Check
                    }, detail = when (it) {
                        ListStatus.OPEN -> "Manter na lista"
                        ListStatus.CART -> "Incluir no carrinho"
                        ListStatus.BOUGHT -> "Com preço, abre a revisão da compra"
                    }) }),
                RegistrationStep("Categoria", "Qual é a categoria?", placeholder = "Ex.: iluminação", optional = true),
                RegistrationStep("Loja", "Em qual loja ou plataforma?", placeholder = "Nome da loja ou do site", optional = true),
                RegistrationStep("Link", "Qual é o link do produto?", placeholder = "https://",
                    keyboard = androidx.compose.ui.text.input.KeyboardType.Uri, optional = true, length = 2048),
                RegistrationStep("Notas", "Quer acrescentar alguma nota?", textLines = 5,
                    placeholder = "Medidas, modelo ou detalhes para lembrar", optional = true, length = 500),
                RegistrationStep("Foto", "Quer adicionar uma foto?", optional = true, canAdvance = !photoLoading,
                    displayValue = { if (it.isBlank()) "" else "Foto selecionada" },
                    customContent = { selected, set ->
                        val pickerScope = rememberCoroutineScope()
                        var failed by remember { mutableStateOf(false) }
                        val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                            if (uri != null) {
                                photoLoading = true
                                failed = false
                                pickerScope.launch {
                                    try {
                                        // Keep exactly the bounded JPEG shown in the preview, never a temporary grant.
                                        set(encodeProductPhoto(context.contentResolver, uri))
                                    } catch (cancel: CancellationException) {
                                        throw cancel
                                    } catch (_: Exception) {
                                        failed = true
                                    } finally {
                                        photoLoading = false
                                    }
                                }
                            }
                        }
                        val colors = MaterialTheme.colorScheme
                        val bitmap = key(selected) { rememberProductBitmap(selected.ifBlank { null }) }
                        Surface(Modifier.fillMaxWidth().padding(top = 14.dp), color = colors.surface,
                            shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (photoLoading) {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                } else if (bitmap != null) {
                                    Image(bitmap, "Prévia da foto", Modifier.fillMaxWidth().height(144.dp),
                                        contentScale = ContentScale.Fit)
                                } else if (selected.isBlank() && !failed) {
                                    Text("A foto aparecerá na lista e na ficha do produto.",
                                        color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                }
                                if (failed) {
                                    ReadingNote(if (selected.isEmpty()) "Imagem inválida. Escolha outra ou pule esta etapa."
                                        else "Imagem inválida. A foto anterior foi mantida.", warning = true)
                                }
                                RegistrationAction(if (selected.isBlank()) "Escolher foto" else "Trocar foto",
                                    Modifier.fillMaxWidth(), !busy && !photoLoading) { picker.launch("image/*") }
                                if (selected.isNotBlank()) {
                                    ContextAction({ failed = false; set("") }, Modifier.fillMaxWidth(),
                                        enabled = !busy && !photoLoading) { Text("Remover foto") }
                                }
                            }
                        }
                }),
            ),
            close = { editorId = null; createdProductId = null },
            reviewPanel = { values ->
                val price = values[1].toLongOrNull()
                MovementPanel(values[0].trim(), br.com.contasalfa.app.ArcanumLineIcons.Cart,
                    listOf("Destino" to ListKind.valueOf(values[4]).label, "Etapa" to ListStatus.valueOf(values[5]).label),
                    "Preço" to (price?.let(::formatMoney) ?: "Sem preço"))
                if (price == null) ReadingNote("O item fica fora do total até receber um preço.")
                else if (values[5] == ListStatus.BOUGHT.name) ReadingNote("A seguir, revise a compra antes de confirmar.")
            },
            receiptPanel = { values ->
                MovementPanel(values[0].trim(), br.com.contasalfa.app.ArcanumLineIcons.Check,
                    listOf("Lista" to ListKind.valueOf(values[4]).label, "Etapa" to ListStatus.valueOf(values[5]).label),
                    "Preço" to (values[1].toLongOrNull()?.let(::formatMoney) ?: "Sem preço"))
            },
            save = { values, complete ->
                val reviewPurchase = values[5] == ListStatus.BOUGHT.name && values[1].toLongOrNull() != null
                update({
                    if (reviewPurchase) {
                        purchaseId = createdProductId
                        createdProductId = null
                        editorId = null
                    } else complete()
                }) {
                    val item = ShoppingItem(values[0].trim(), ListKind.valueOf(values[4]), values[1].toLongOrNull(),
                        values[6].trim(), ListPriority.valueOf(values[3]), values[7].trim(),
                        values[8].trim(), values[9].trim(), status = if (reviewPurchase) ListStatus.CART else ListStatus.valueOf(values[5]))
                    val photo = values[10].takeIf { it.isNotBlank() }
                    createdProductId = repository.createProduct(item, values[2].ifBlank { null }, photo)
                }
            },
            undo = { complete ->
                createdProductId?.let { id ->
                    update({ createdProductId = null; complete() }) { repository.undoCreateProduct(id) }
                }
            },
            impact = { values ->
                val cents = values[1].toLongOrNull()
                if (cents == null || monthlyBalance == null) null
                else if (cents <= monthlyBalance) "Cabe no orçamento"
                else "Passa ${formatMoney(cents - monthlyBalance)} do disponível"
            },
            busy = busy,
            error = error,
        )
    }
    val editing = records.firstOrNull { it.id == editorId }
    if (editing != null) {
        key(editorId) {
            ShoppingEditor(editing, busy, error, editing.id in checkoutProducts, onCancel = { if (!busy) editorId = null }, onSave = { entry ->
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
    reversalProductId?.let { id ->
        var loaded by remember(id) { mutableStateOf(false) }
        var changed by remember(id) { mutableStateOf(false) }
        val record by produceState<br.com.contasalfa.data.CheckoutRecord?>(null, id) {
            try {
                value = repository.activeCheckout(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "Não foi possível consultar a aquisição."
            } finally {
                loaded = true
            }
        }
        val acquisition = remember(record) { record?.let(::decodeAcquisition) }
        fun closeReview() {
            if (!busy) {
                error = null
                reversalProductId = null
            }
        }
        ArcanumSheet(
            onDismissRequest = ::closeReview,
            title = { Text("Estornar aquisição?") },
            text = {
                when {
                    !loaded -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    changed || record == null -> ReadingNote("A aquisição mudou. Feche e confira a ficha novamente.", warning = true)
                    acquisition != null -> {
                        MovementPanel(acquisition.date.format(transactionDateFormat), br.com.contasalfa.app.ArcanumLineIcons.Cart,
                            acquisition.productCosts.map { (category, _, cents, _, name) ->
                                (name ?: category) to formatMoney(cents)
                            }.ifEmpty { listOf("Produtos" to acquisition.title) },
                            "Total da aquisição" to formatMoney(acquisition.total))
                        ReadingNote("Todos os produtos da aquisição voltam ao carrinho.", warning = true)
                        ReadingNote(if (acquisition.recorded)
                            "O estorno desfaz os lançamentos vinculados à compra, inclusive parcelas e retiradas de metas."
                            else "Compra apenas marcada. Não há lançamento financeiro a desfazer.")
                    }
                    else -> {
                        FormLabel(records.firstOrNull { it.id == id }?.name ?: "Aquisição", br.com.contasalfa.app.ArcanumLineIcons.Cart)
                        ReadingNote("Todos os produtos da aquisição voltam ao carrinho. Lançamentos vinculados serão revertidos.", warning = true)
                    }
                }
                error?.let { ReadingNote(it, warning = true) }
            },
            confirmButton = {
                Box(Modifier.fillMaxWidth().testTag("reversal-footer")) {
                    SheetButton(enabled = !busy && record != null && !changed, destructive = true, onClick = {
                        val reviewed = record ?: return@SheetButton
                        update({
                            if (!changed) reversalProductId = null
                        }) { changed = !repository.reverseCheckoutForProduct(id, reviewed) }
                    }) { Text("Estornar aquisição") }
                }
            },
            dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = ::closeReview) { Text("Cancelar") } },
        )
    }

}

@Composable
private fun ShoppingListControls(
    query: String,
    onQueryChange: (String) -> Unit,
    onFilters: () -> Unit,
    activeFilters: Int,
    grid: Boolean, onGrid: (Boolean) -> Unit,
) {
    val focus = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val search: @Composable (Modifier) -> Unit = { width ->
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = width,
                placeholder = { Text("Buscar", maxLines = 1, style=MaterialTheme.typography.bodyMedium) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                shape = RoundedCornerShape(14.dp),
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Limpar busca")
                        }
                    }
                } else null,
            )
        }
        val narrow = compactTextSpace()
        if (narrow) search(Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!narrow) search(Modifier.weight(1f))
            val button = Modifier.size(52.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(14.dp))
            if (narrow) {
                FilledTonalButton(onClick = onFilters, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
                    val label = if (activeFilters == 0) "Filtros" else "Filtros ($activeFilters)"
                    Text(label, Modifier.semantics { contentDescription = label }, style = MaterialTheme.typography.labelLarge)
                }
                FilledTonalButton(onClick = { onGrid(!grid) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    .testTag("shopping-view").semantics {
                        toggleableState = androidx.compose.ui.state.ToggleableState(grid)
                    }, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
                    val label = if (grid) "Exibir lista" else "Exibir grade"
                    Text(label, Modifier.semantics { contentDescription = label }, style = MaterialTheme.typography.labelLarge)
                }
            } else {
                IconButton(onClick = onFilters, modifier = button) {
                    val tint = if (activeFilters > 0) shoppingColor(0xFF78B7FF, MaterialTheme.colorScheme.primary)
                        else shoppingColor(0xFFECEEF2, MaterialTheme.colorScheme.onSurface)
                    androidx.compose.foundation.Canvas(Modifier.size(21.dp).semantics {
                        contentDescription = if (activeFilters == 0) "Filtros" else "Filtros ($activeFilters)"
                    }) {
                        repeat(3) { i ->
                            val y = size.height * (.2f + .3f * i)
                            drawLine(tint, androidx.compose.ui.geometry.Offset(0f, y),
                                androidx.compose.ui.geometry.Offset(size.width, y), 1.5.dp.toPx())
                            drawCircle(tint, 2.5.dp.toPx(), androidx.compose.ui.geometry.Offset(
                                size.width * (if (i == 1) .3f else .7f), y))
                        }
                    }
                }
                val tintGrid=MaterialTheme.colorScheme.onSurfaceVariant
                IconToggleButton(checked = grid, onCheckedChange = onGrid, modifier = button.testTag("shopping-view")) {
                    Row(Modifier.semantics {
                        contentDescription = if (grid) "Exibir lista" else "Exibir grade"
                    }, verticalAlignment = Alignment.CenterVertically) {
                        if(grid) Icon(br.com.contasalfa.app.ArcanumLineIcons.List,null,Modifier.size(21.dp))
                        else androidx.compose.foundation.Canvas(Modifier.size(19.dp)) {
                            val w=size.width*.42f
                            repeat(4){i->drawRoundRect(tintGrid,Offset((i%2)*(size.width-w),(i/2)*(size.width-w)),
                                androidx.compose.ui.geometry.Size(w,w),androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))}
                        }
                    }
                }

            }
        }
    }
}

@Composable
private fun ShoppingRow(repository: ShoppingRepository, entry: ShoppingItem, enabled: Boolean,
    projection: br.com.contasalfa.finance.ShoppingProjection?, onOpen: () -> Unit, onSimulate: () -> Unit,
    onPriority: (ListPriority) -> Unit, onStatus: (ListStatus) -> Unit) {
    val photo by remember(repository, entry.id) { repository.observeProductPhoto(entry.id) }.collectAsStateWithLifecycle(null)
    val bitmap = rememberProductBitmap(photo?.jpeg)
    val linkedGoal by remember(repository, entry.id) { repository.observeProductGoal(entry.id) }.collectAsStateWithLifecycle(null)
    val goals by remember(repository) { repository.checkoutGoals() }.collectAsStateWithLifecycle(emptyList())
    val goal = goals.firstOrNull { it.account.id == linkedGoal?.goalId }
    val colors = MaterialTheme.colorScheme
    var showActions by rememberSaveable(entry.id) { mutableStateOf(false) }
    val compact = entry.status == ListStatus.CART
    val label = when (entry.status) {
        ListStatus.OPEN -> "Adicionar ao carrinho"
        ListStatus.CART -> "Confirmar compra"
        ListStatus.BOUGHT -> "Desmarcar compra"
    }
    FinanceCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clickable(enabled = enabled, onClick = onOpen),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                ShoppingThumbnail(bitmap, entry.name, 46.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(entry.name, color=colors.onSurface,maxLines = if(compactTextSpace()) 3 else 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                    listOf(entry.platform, entry.category).filter(String::isNotBlank).joinToString(" · ").takeIf(String::isNotBlank)
                        ?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
                    Text(entry.price?.let(::formatMoney) ?: "Sem preço",color=colors.primary,style=MaterialTheme.typography.titleSmall)
                    goal?.let {
                        if (it.account.targetCents > 0) LinearProgressIndicator(progress = {
                            (it.savedCents.toFloat() / it.account.targetCents.toFloat()).coerceIn(0f, 1f)
                        }, modifier = Modifier.fillMaxWidth().height(3.dp), color = shoppingColor(0xFFAA94FF, MaterialTheme.colorScheme.primary))
                        Text("Meta: ${formatMoney(it.savedCents)} / ${formatMoney(it.account.targetCents)}", Modifier.semantics { contentDescription = "Meta: ${it.account.name}" },
                            maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(if (compact) shoppingColor(0xFF78B7FF, MaterialTheme.colorScheme.primary) else colors.primary)
                        .combinedClickable(enabled = enabled, onClickLabel = label,
                            onClick = { onStatus(if (entry.status == ListStatus.CART) ListStatus.BOUGHT else ListStatus.CART) },
                            onDoubleClick = when (entry.status) {
                                ListStatus.OPEN -> ({ onStatus(ListStatus.BOUGHT) })
                                ListStatus.CART -> ({ onStatus(ListStatus.OPEN) })
                                ListStatus.BOUGHT -> null
                            })
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (entry.status == ListStatus.OPEN) br.com.contasalfa.app.ArcanumLineIcons.Cart
                        else if (entry.status == ListStatus.CART) androidx.compose.material.icons.Icons.Default.Check
                        else br.com.contasalfa.app.ArcanumLineIcons.Back, null,
                        tint = colors.onPrimary, modifier = Modifier.size(20.dp))
                }
            if (compact) IconButton(onClick = { showActions = !showActions }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.ArrowDropDown,
                    if (showActions) "Recolher opções de ${entry.name}" else "Opções de ${entry.name}")
            }
            }
        }
        if (!compact || showActions) {
            val simulate: @Composable (Modifier) -> Unit = { modifier ->
                OutlinedButton(onClick = onSimulate, modifier = modifier.heightIn(min = 48.dp),
                    enabled = enabled && entry.price != null, shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("Simular compra", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (compactTextSpace() || entry.status == ListStatus.BOUGHT) {
                ShoppingPriority(entry.priority, enabled, onChange = onPriority)
                if (entry.status != ListStatus.BOUGHT) simulate(Modifier.fillMaxWidth())
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { ShoppingPriority(entry.priority, enabled, onChange = onPriority) }
                    simulate(Modifier.weight(1f))
                }
            }
        }
        if (entry.status != ListStatus.BOUGHT && entry.price != null && projection != null) {
            Text(projection.label(entry.price), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun ShoppingEditor(item: ShoppingItem?, busy: Boolean, error: String?, linked: Boolean,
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
    val dirty = item != null && (name.trim() != item.name || price != item.price || status != item.status ||
        priority != item.priority || category.trim() != item.category || platform.trim() != item.platform ||
        notes.trim() != item.notes || link.trim() != item.link || (priceText.isNotBlank() && price == null))
    if (confirmDelete && onDelete != null && !linked) {
        ArcanumSheet(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Excluir este item da lista?") },
            text = {
                item?.let { saved ->
                    Column(Modifier.testTag("saved-item-removal")) {
                        AmountLine(saved.name, saved.price?.let(::formatMoney) ?: "Sem preço", saved.status.label)
                    }
                    if (dirty)
                        ReadingNote("A exclusão usa o item salvo. Cancele para voltar à edição.", warning = true)
                }
            },
            confirmButton = { SheetButton(onClick = { confirmDelete = false; onDelete() }, destructive = true) { Text("Excluir") } },
            dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth(), onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
        return
    }
    ArcanumSheet(
        onDismissRequest = onCancel,
        title = { Text(if (item == null) "Novo item" else "Editar item") },
        text = {
        AlfaField(name, { name = it }, label = { Text("Nome") }, singleLine = true,
            enabled = !busy, modifier = Modifier.fillMaxWidth())
        if (name.isBlank()) ReadingNote("Informe um nome para salvar o item.", warning = true)
        SheetMoneyField(priceText, { priceText = it }, "Preço · opcional", !busy)
        if (priceText.isNotBlank() && price == null) ReadingNote("Informe um preço válido ou deixe o campo vazio.", warning = true)
        if (dirty && item != null) {
            ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = {
                name = item.name
                priceText = item.price?.let(::moneyInput).orEmpty()
                status = item.status
                priority = item.priority
                category = item.category
                platform = item.platform
                link = item.link
                notes = item.notes
            }) { Text("Restaurar dados salvos") }
        }
        FormLabel("Prioridade", br.com.contasalfa.app.ArcanumLineIcons.Target)
        ProductChoices(ListPriority.entries.map { it.label }, priority.ordinal, !busy, false) { priority = ListPriority.entries[it] }
        if (item != null) {
            FormLabel("Status", br.com.contasalfa.app.ArcanumLineIcons.Check)
            if (linked) ReadingNote("Compra confirmada. Para mudar o status ou excluir o item, estorne a aquisição na ficha.")
            else ProductChoices(ListStatus.entries.map { it.label }, status.ordinal, !busy, true) { status = ListStatus.entries[it] }
        }
        DetailSwitch(details, !busy) { details = !details }
        if (details) {
            FormLabel("Classificação e origem", br.com.contasalfa.app.ArcanumLineIcons.Cart)
            AlfaField(category, { category = it }, label = { Text("Categoria") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            AlfaField(platform, { platform = it }, label = { Text("Loja ou plataforma") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            AlfaField(link, { link = it }, label = { Text("Link da loja") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            if (link.isNotBlank() && webLink == null) ReadingNote("Use um endereço com http:// ou https:// para abrir a loja.", warning = true)
            if (webLink != null) androidx.compose.material3.FilledTonalButton(onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webLink))) }
            }) { Text("Abrir link") }
            AlfaField(notes, { notes = it }, label = { Text("Observação") }, modifier = Modifier.fillMaxWidth())
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (onDelete != null && !linked) OutlinedButton(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            enabled = !busy, onClick = { confirmDelete = true }) {
            Icon(br.com.contasalfa.app.ArcanumLineIcons.Trash, null, Modifier.size(18.dp))
            Text("Excluir item", Modifier.padding(start = 8.dp))
        }
        },
        confirmButton = {
            SheetButton(onClick = {
                onSave(ShoppingItem(name.trim(), item?.kind ?: ListKind.SHOPPING, price, category.trim(), priority,
                    platform.trim(), link.trim(), notes.trim(), status, item?.expenseId, item?.id ?: 0L))
            }, enabled = !busy && name.isNotBlank() && (priceText.isBlank() || price != null)) { Text("Salvar item") }
        },
        dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth(), onClick = onCancel, enabled = !busy) { Text("Cancelar") } },
    )
}

@Composable
internal fun rememberProductBitmap(jpeg: String?): androidx.compose.ui.graphics.ImageBitmap? {
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, jpeg) {
        value = null
        value = withContext(Dispatchers.Default) {
            jpeg?.let {
                val bytes = android.util.Base64.decode(it, android.util.Base64.NO_WRAP)
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }
        }
    }
    return bitmap
}

@Composable
private fun ShoppingCartOverview(count: Int, total: Long, unpriced: Int, available: Long?, busy: Boolean, review: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val remaining = if (unpriced == 0) available?.minus(total) else null
    FinanceCard(compact = true) {
        FormLabel("CARRINHO · $count ${if (count == 1) "ITEM" else "ITENS"}", br.com.contasalfa.app.ArcanumLineIcons.Cart)
        AmountLine(if (unpriced > 0) "Subtotal conhecido" else "Total dos itens", formatMoney(total), strong = true)
        if (unpriced > 0) ReadingNote(if (unpriced == 1) "Falta um preço. Complete na revisão."
            else "Faltam $unpriced preços. Complete na revisão.", warning = true)
        if (available != null && remaining != null) {
            AmountLine("Disponível", formatMoney(available))
            AmountLine("Após compra", formatMoney(remaining), ink = if (remaining < 0) colors.error else colors.primary)
            if (available > 0) LinearProgressIndicator(
                progress = { (total.toDouble() / available).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = if (remaining < 0) colors.error else shoppingColor(0xFF78B7FF, MaterialTheme.colorScheme.primary),
                trackColor = colors.surfaceContainerHigh,
            )
        }
        SheetButton(enabled = !busy, onClick = review) { Text("Revisar") }
    }
}

@Composable
private fun ShoppingSelectionSheet(
    initialActiveOnly: Boolean, initialStatus: ListStatus?, initialPriority: ListPriority?,
    categories: List<String>, initialCategory: String?, platforms: List<String>, initialPlatform: String?,
    source: List<ShoppingItem>, query: String, resetSearch: () -> Unit, initialSort: ShoppingSort, onSort: (ShoppingSort) -> Unit,
    onClose: () -> Unit, apply: (Boolean, ListStatus?, ListPriority?, String?, String?) -> Unit,
) {
    var order by rememberSaveable { mutableStateOf(initialSort) }
    var onlyActive by rememberSaveable { mutableStateOf(initialActiveOnly) }
    var status by rememberSaveable { mutableStateOf(initialStatus) }
    var priority by rememberSaveable { mutableStateOf(initialPriority) }
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    var platform by rememberSaveable { mutableStateOf(initialPlatform) }
    val statuses = listOf(null, ListStatus.CART, ListStatus.OPEN, ListStatus.BOUGHT)
    val priorities = ListPriority.entries.reversed()
    val counts = remember(source, query, priority, category, platform) {
        val candidates = filterShoppingItems(source, null, category, query, ShoppingSort.DEFAULT).filter {
            (priority == null || it.priority == priority) && (platform == null || shoppingStoreKey(it.platform) == platform)
        }
        statuses.map { stage -> candidates.count { stage == null || stage == it.status } }
    }
    val matches = if (onlyActive) counts[1] + counts[2] else counts[statuses.indexOf(status)]
    fun clearDraft() {
        onlyActive = true
        order = ShoppingSort.DEFAULT
        status = null
        priority = null
        category = null
        platform = null
    }
    ArcanumSheet(onDismissRequest = onClose, title = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Filtros e ordenação", Modifier.weight(1f))
            ContextAction(enabled = order != ShoppingSort.DEFAULT || !onlyActive || priority != null || category != null || platform != null, onClick = ::clearDraft) { Text("Limpar", fontSize = 13.sp) }
        }
    }, text = {
        Text("ORDENAR POR", style = MaterialTheme.typography.labelSmall)
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column {
                ShoppingSort.entries.forEachIndexed { index, option ->
                    val (glyph, title, subtitle) = when (option) {
                        ShoppingSort.DEFAULT -> Triple("≡", "Ordem padrão", "Agrupado por status")
                        ShoppingSort.PRICE_ASC -> Triple("↓", "Menor preço", "Mais baratos primeiro")
                        ShoppingSort.PRICE_DESC -> Triple("↑", "Maior preço", "Mais caros primeiro")
                        ShoppingSort.PRIORITY -> Triple("◇", "Maior prioridade", "Alta → Média → Baixa")
                        ShoppingSort.RECENT -> Triple("◷", "Mais recentes", "Adicionados por último")
                        ShoppingSort.NAME -> Triple("Aa", "Ordem alfabética (A–Z)", "Por nome do produto")
                    }
                    if (index != 0) HorizontalDivider(Modifier.padding(start = 48.dp))
                    Row(Modifier.fillMaxWidth().selectable(order == option,
                        role = androidx.compose.ui.semantics.Role.RadioButton) { order = option }
                        .heightIn(min = 59.dp).padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(glyph, Modifier.width(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleSmall)
                            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(shape = androidx.compose.foundation.shape.CircleShape,
                            color = if (order == option) MaterialTheme.colorScheme.onSurface else androidx.compose.ui.graphics.Color.Transparent,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.size(20.dp)) {
                            if (order == option) Icon(br.com.contasalfa.app.ArcanumLineIcons.Check, null,
                                Modifier.padding(3.dp), tint = MaterialTheme.colorScheme.surface)
                        }
                    }
                }
            }
        }
        Text("STATUS", style = MaterialTheme.typography.labelSmall)
        val colors = MaterialTheme.colorScheme
        val labels = listOf("Todos", "Carrinho", "Lista", "Comprados")
        val columns = if (compactTextSpace()) 2 else 4
        Column(Modifier.fillMaxWidth().background(colors.surfaceVariant, RoundedCornerShape(14.dp)).padding(4.dp)) {
            labels.indices.chunked(columns).forEach { line ->
                Row(Modifier.fillMaxWidth()) {
                    line.forEach { i ->
                        val active = !onlyActive && statuses[i] == status
                        Column(Modifier.testTag("shopping-status-$i").weight(if (columns == 4 && i == 3) 1.24f else 1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (active) colors.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                            .selectable(active, role = androidx.compose.ui.semantics.Role.RadioButton) { onlyActive = false; status = statuses[i] }
                            .heightIn(min = 48.dp).padding(vertical = 6.dp),
                            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            val ink = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant
                            Text(labels[i], style = MaterialTheme.typography.labelMedium, color = ink)
                            Text(counts[i].toString(), style = MaterialTheme.typography.labelSmall, color = ink)
                        }
                    }
                }
            }
        }
        Text("Prioridade", style = MaterialTheme.typography.titleMedium)
        FilterChipRow(priorities.map { it.label }, setOf(priorities.indexOfFirst { it == priority })) {
            priority = priorities[it].takeUnless { selected -> priority == selected }
        }
        if (categories.isNotEmpty()) {
            Text("Categoria", style = MaterialTheme.typography.titleMedium)
            FilterChipRow(categories, setOf(categories.indexOf(category))) {
                category = categories[it].takeUnless { choice -> choice == category }
            }
        }
        if (platforms.isNotEmpty()) {
            Text("Loja", style = MaterialTheme.typography.titleMedium)
            FilterChipRow(platforms, setOf(platforms.indexOfFirst { shoppingStoreKey(it) == platform })) {
                platform = shoppingStoreKey(platforms[it]).takeUnless { choice -> choice == platform }
            }
        }
    }, confirmButton = {
        if (matches == 0) FilledTonalButton(onClick = {
            clearDraft()
            if (query.isNotBlank()) resetSearch()
        }, modifier = Modifier.fillMaxWidth()) { Text("Nenhum produto encontrado · Limpar") }
        else SheetButton(onClick = { onSort(order); apply(onlyActive, status, priority, category, platform) }) {
            Text(if (matches == 1) "Ver 1 produto" else "Ver $matches produtos")
        }
    })
}


@Composable
internal fun ShoppingThumbnail(bitmap: androidx.compose.ui.graphics.ImageBitmap?, name: String, size: androidx.compose.ui.unit.Dp) {
    Surface(modifier = Modifier.size(size), shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        color = shoppingColor(0xFF2B2C44, MaterialTheme.colorScheme.primaryContainer), contentColor = shoppingColor(0xFFB8BAFF, MaterialTheme.colorScheme.onPrimaryContainer)) {
        if (bitmap != null) Image(bitmap, "Foto de $name", contentScale = ContentScale.Crop)
        else Box(contentAlignment = Alignment.Center) {
            ReferenceItemGlyph(name, Modifier.size(size * .48f), LocalContentColor.current)
        }
    }
}

@Composable
private fun ShoppingPriority(priority: ListPriority, enabled: Boolean, onChange: (ListPriority) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(12.dp),contentPadding=PaddingValues(horizontal=6.dp),onClick={expanded=true}) {
            Text("Prioridade ${priority.label.lowercase()}",style=MaterialTheme.typography.labelSmall)
        }
        androidx.compose.material3.DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            ListPriority.entries.forEach { option ->
                androidx.compose.material3.DropdownMenuItem(text = { Text(option.label) }, onClick = {
                    expanded = false
                    if (option != priority) onChange(option)
                })
            }
        }
    }
}

@Composable
private fun ProductLink(label: String, active: Boolean, enabled: Boolean, single: Boolean, toggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val role = if (single) androidx.compose.ui.semantics.Role.RadioButton else androidx.compose.ui.semantics.Role.Checkbox
    val target = if (single) Modifier.selectable(active, enabled = enabled, role = role, onClick = toggle)
        else Modifier.toggleable(active, enabled = enabled, role = role) { toggle() }
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
        .background(if (active) colors.primaryContainer else colors.surfaceContainerHigh)
        .then(target).heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
            color = if (active) colors.onPrimaryContainer else colors.onSurface)
        if (single) RadioButton(active, onClick = null, enabled = enabled)
        else Checkbox(active, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun ShoppingStatusSegments(status: ListStatus, enabled: Boolean, onChange: (ListStatus) -> Unit) {
    AlfaSegments(ListStatus.entries.map { it.label }, status.ordinal, enabled) { index ->
        val option = ListStatus.entries[index]
        if (option != status) onChange(option)
    }
}


@Composable
private fun ShoppingShortcut(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(),
        shape = AlfaTokens.Card, color = colors.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)) {
        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(18.dp), tint = colors.primary)
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text("›", color = colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun ReferenceItemGlyph(name: String, modifier: Modifier, tint: androidx.compose.ui.graphics.Color) {
    val label = name.lowercase()
    androidx.compose.foundation.Canvas(modifier) {
        val u = size.minDimension / 24f
        fun pt(x: Int, y: Int) = Offset(x * u, y * u)
        fun line(a: Int, b: Int, c: Int, d: Int) =
            drawLine(tint, pt(a,b), pt(c,d), 1.7f*u, androidx.compose.ui.graphics.StrokeCap.Round)
        val stroke = Stroke(1.7f*u)
        when {
            "cartões" in label -> {
                drawRoundRect(tint,pt(2,5),androidx.compose.ui.geometry.Size(20*u,14*u),androidx.compose.ui.geometry.CornerRadius(3*u),style=stroke)
                line(2,10,22,10); line(5,15,10,15)
            }
            "contas fixas" in label -> {
                drawArc(tint, 20f, 130f, false,pt(3,3),androidx.compose.ui.geometry.Size(18*u,18*u),style=stroke)
                drawArc(tint, 200f, 130f, false,pt(3,3),androidx.compose.ui.geometry.Size(18*u,18*u),style=stroke)
                line(20,4,20,9); line(20,9,15,9); line(4,20,4,15); line(4,15,9,15)
            }
            "limites" in label -> {
                line(12,2,12,10); line(2,12,10,12); line(12,14,12,22); line(14,12,22,12)
                line(5,5,9,9); line(15,15,19,19); line(5,19,9,15); line(15,9,19,5)
            }
            "dinheiro a guardar" in label -> {
                val star = listOf(12 to 2,15 to 9,22 to 9,17 to 14,19 to 21,12 to 17,5 to 21,7 to 14,2 to 9,9 to 9,12 to 2)
                star.zipWithNext().forEach { (a,b) -> line(a.first,a.second,b.first,b.second) }
            }
            "fone" in label || "áudio" in label || "headset" in label -> {
                drawArc(tint, 180f, 180f, false, pt(3,3), androidx.compose.ui.geometry.Size(18*u,18*u), style = stroke)
                for (x in listOf(3,17)) drawRoundRect(tint, pt(x,12), androidx.compose.ui.geometry.Size(4*u,8*u),
                    androidx.compose.ui.geometry.CornerRadius(2*u), style = stroke)
            }
            "viagem" in label || "voo" in label -> {
                line(2,21,22,21); line(3,12,7,16); line(7,16,21,6); line(21,6,19,4)
                line(19,4,13,8); line(13,8,5,6); line(5,6,10,11)
            }
            "monitor" in label || "notebook" in label || "escritório" in label || "computador" in label -> {
                drawRoundRect(tint,pt(4,4),androidx.compose.ui.geometry.Size(16*u,13*u),
                    androidx.compose.ui.geometry.CornerRadius(2*u),style=stroke)
                line(2,20,22,20)
            }
            "suporte" in label || "ferramenta" in label -> {
                line(3,19,13,9); line(5,21,15,11); line(3,19,5,21)
                drawArc(tint,0f,270f,false,pt(12,2),androidx.compose.ui.geometry.Size(10*u,10*u),style=stroke)
            }
            else -> {
                drawCircle(tint,9*u,style=stroke)
                drawCircle(tint,5*u,style=stroke)
                drawCircle(tint,1.5f*u)
            }
        }
    }
}

@Composable
internal fun carbonShopping() =
    br.com.contasalfa.app.LocalReferenceSwatch.current?.seed == br.com.contasalfa.app.CarbonAccent

@Composable
internal fun shoppingColor(reference: Long, themed: androidx.compose.ui.graphics.Color) =
    if (carbonShopping()) androidx.compose.ui.graphics.Color(reference) else themed

@Composable
internal fun ShareRecovery(snapshot: String, close: () -> Unit) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    ArcanumSheet(onDismissRequest = close,
        title = { Text("Compartilhamento indisponível") },
        text = {
            ReadingNote("O Android não encontrou um aplicativo para receber a lista.")
            FormLabel("Prévia da cópia", br.com.contasalfa.app.ArcanumLineIcons.Cart)
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large) {
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(snapshot, Modifier.fillMaxWidth().padding(14.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = { SheetButton(onClick = {
            clipboard.setText(androidx.compose.ui.text.AnnotatedString(snapshot))
            close()
        }) { Text("Copiar lista") } },
        dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth(), onClick = close) { Text("Fechar") } })
}

@Composable
private fun ProductChoices(labels: List<String>, selected: Int, enabled: Boolean, status: Boolean, select: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    var expanded by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val vertical = maxWidth / scale < (if (status) 324.dp else 198.dp)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (vertical && status) {
                ArcanumActionRow(labels[selected], { expanded = !expanded },
                    Modifier.testTag("edit-status").semantics {
                        stateDescription = if (expanded) "Opções abertas" else "Alterar status"
                    }, enabled)
            }
            if (!vertical || !status || expanded) {
                Column(Modifier.fillMaxWidth().selectableGroup().background(colors.surfaceContainerHigh,
                    RoundedCornerShape(14.dp)).padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    labels.indices.chunked(if (vertical) 1 else labels.size).forEach { indices ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            indices.forEach { index ->
                                val active = selected == index
                                val shape = RoundedCornerShape(10.dp)
                                Row(Modifier.weight(1f).testTag("product-choice-$status-$index").clip(shape)
                                    .background(if (active) colors.primary else androidx.compose.ui.graphics.Color.Transparent)
                                    .selectable(selected = active, enabled = enabled, role = androidx.compose.ui.semantics.Role.RadioButton) {
                                        select(index)
                                        expanded = false
                                    }.heightIn(min = 48.dp).padding(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center) {
                                    val ink = if (active) colors.onPrimary else colors.onSurfaceVariant
                                    if (vertical && active) Icon(Icons.Filled.Check, null,
                                        Modifier.padding(end = 6.dp).size(18.dp), tint = ink)
                                    Text(labels[index], style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium, color = ink)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
