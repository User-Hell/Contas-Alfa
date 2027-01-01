package br.com.contasalfa.feature

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import br.com.contasalfa.data.collectionHue
import br.com.contasalfa.data.collectionSwatches
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import br.com.contasalfa.app.ArcanumLineIcons
import br.com.contasalfa.data.collectionIcons
import br.com.contasalfa.data.collectionTints
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.CollectionProduct
import br.com.contasalfa.data.ShoppingCollection

@Composable
internal fun CollectionGallery(collections: List<ShoppingCollection>, counts: Map<String, Int>, total: Int,
    selected: String?, select: (String?) -> Unit, manage: () -> Unit) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        FilterChip(selected == null, { select(null) }, { Text("Todas  $total", style = MaterialTheme.typography.labelMedium) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary))
        collections.sortedWith(compareByDescending<ShoppingCollection> { counts[it.id] ?: 0 }
            .thenBy { java.text.Normalizer.normalize(it.name.lowercase(), java.text.Normalizer.Form.NFD) }).forEach { group ->
            key(group.id) {
                FilterChip(selected == group.id, { select(group.id) }, colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surface, selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary), label = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        if (group.icon.isNullOrBlank()) ReferenceItemGlyph(group.name, Modifier.size(18.dp), group.tint?.let { Color(it) } ?: shoppingColor(if ("áudio" in group.name.lowercase()) 0xFFB49AFF else 0xFF78B7FF, MaterialTheme.colorScheme.primary))
                        group.icon?.let { CollectionSymbol(it, group.tint?.let { value -> Color(value) } ?: LocalContentColor.current) }
                        Text(group.name, maxLines = 1, style = MaterialTheme.typography.labelMedium,
                            color = LocalContentColor.current)
                        Text("${counts[group.id] ?: 0}", style = MaterialTheme.typography.labelSmall)
                    }
                })
            }
        }
        }
        FilledTonalIconButton(onClick=manage,shape=RoundedCornerShape(14.dp),modifier=Modifier.size(48.dp)){
            Icon(br.com.contasalfa.app.ArcanumLineIcons.Edit,"Gerenciar coleções",Modifier.size(20.dp))
        }
    }
}

@Composable
internal fun CollectionManager(collections: List<ShoppingCollection>, links: List<CollectionProduct>,
    busy: Boolean, error: String?, close: () -> Unit, delete: (ShoppingCollection) -> Unit,
    create: (ShoppingCollection, () -> Unit) -> Unit, undoCreate: (ShoppingCollection, () -> Unit) -> Unit) {
    val editor = remember { BringIntoViewRequester() }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var icon by rememberSaveable { mutableStateOf<String?>("tag") }
    var tint by rememberSaveable { mutableStateOf<Int?>(collectionSwatches.first()) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    var lastCreated by rememberSaveable { mutableStateOf<String?>(null) }
    var hue by rememberSaveable { mutableFloatStateOf(211f) }
    fun setSwatch(value: Int?) {
        tint = value
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(value ?: collectionSwatches.first(), hsv)
        hue = hsv[0]
    }
    fun resetEditor() {
        editing = null
        name = ""
        icon = "tag"
        tint = collectionSwatches.first()
        hue = 211f
    }
    LaunchedEffect(editing) {
        if (editing != null) {
            withFrameNanos { }
            editor.bringIntoView()
        }
    }
    ArcanumSheet(onDismissRequest = { if (!busy) close() }, title = { Text("Gerenciar coleções") }, text = {
        if (collections.isEmpty()) ArcanumEmptyMessage("Nenhuma coleção", ArcanumLineIcons.Cart)
        val ordered = remember(collections) {
            val collator = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("pt-BR"))
            collections.sortedWith { a, b -> collator.compare(a.name, b.name) }
        }
        ordered.forEachIndexed { index, group ->
            key(group.id) {
                val colors = MaterialTheme.colorScheme
                val accent = group.tint?.let { Color(it) } ?: shoppingColor(
                    listOf(0xFFA992FA, 0xFF80B9FF, 0xFF5FD3A4, 0xFFF0C46B)[index % 4], colors.primary)
                FinanceCard(compact = true) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(color = accent, shape = MaterialTheme.shapes.medium) {
                            Box(Modifier.size(36.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                if (group.icon.isNullOrBlank()) ReferenceItemGlyph(group.name, Modifier.size(21.dp), symbolInk(accent))
                                else CollectionSymbol(group.icon.orEmpty(), symbolInk(accent))
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(group.name, style = MaterialTheme.typography.titleSmall)
                            val count = links.count { it.collectionId == group.id }
                            Text(if (count == 1) "1 produto" else "$count produtos",
                                color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                        }
                        FilledTonalIconButton(modifier = Modifier.size(48.dp), onClick = { editing = group.id; name = group.name; icon = group.icon; setSwatch(group.tint) },
                            enabled = !busy) {
                            Icon(ArcanumLineIcons.Edit, "Editar ${group.name}", Modifier.size(18.dp))
                        }
                        FilledTonalIconButton(modifier = Modifier.size(48.dp), onClick = { removing = group.id }, enabled = !busy) {
                            Icon(ArcanumLineIcons.Trash, "Excluir ${group.name}", Modifier.size(18.dp), tint = colors.error)
                        }
                    }
                }
            }
        }
        val colors = MaterialTheme.colorScheme
        val accent = tint?.let { Color(it) } ?: colors.primary
        Surface(shape = RoundedCornerShape(16.dp), color = colors.surface) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth().bringIntoViewRequester(editor), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = MaterialTheme.shapes.medium, color = accent) {
                        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            icon?.let { CollectionSymbol(it, symbolInk(accent)) } ?: ReferenceItemGlyph(name, Modifier.size(22.dp), symbolInk(accent))
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(if (editing == null) "Nova coleção" else "Editar coleção", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                        Text(name.ifBlank { "Sem nome" }, Modifier.testTag("collection-preview"), style = MaterialTheme.typography.titleSmall)
                    }
                }
                OutlinedTextField(name, { name = it.take(80) }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Nome da coleção") }, placeholder = { Text("Ex: Viagem, Cozinha...") }, enabled = !busy, singleLine = true,
                    shape = RoundedCornerShape(12.dp))
                val columns = if (compactTextSpace()) 4 else 5
                collectionArt.keys.chunked(columns).forEach { group ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        group.forEach { key ->
                            val active = icon == key
                            Surface(onClick = { icon = key.takeUnless { active } }, enabled = !busy,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { selected = active }, shape = RoundedCornerShape(11.dp),
                                color = if (active) accent else colors.surfaceVariant,
                                border = if (active) androidx.compose.foundation.BorderStroke(1.dp, accent) else null) {
                                Box(contentAlignment = Alignment.Center) {
                                    CollectionSymbol(key, if (active) symbolInk(accent) else colors.onSurfaceVariant)
                                    if (active) Icon(ArcanumLineIcons.Check, null,
                                        Modifier.align(Alignment.TopEnd).padding(3.dp).size(12.dp), tint = symbolInk(accent))
                                }
                            }
                        }
                        repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                FormLabel("Cor da coleção", ArcanumLineIcons.Sliders)
                val swatchNames = listOf("Azul", "Verde", "Lilás", "Rosa", "Amarelo", "Laranja", "Turquesa", "Cinza")
                collectionSwatches.indices.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { i ->
                            val swatch = collectionSwatches[i]
                            Surface(onClick = { setSwatch(swatch.takeUnless { it == tint }) }, enabled = !busy,
                                modifier = Modifier.weight(1f).height(48.dp).semantics {
                                    contentDescription = swatchNames[i]
                                    selected = tint == swatch
                                }, shape = MaterialTheme.shapes.medium, color = colors.surfaceContainerHigh,
                                border = if (tint == swatch) androidx.compose.foundation.BorderStroke(1.dp, colors.primary) else null) {
                                Box(contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(27.dp).background(Color(swatch), CircleShape), contentAlignment = Alignment.Center) {
                                        if (tint == swatch) Icon(ArcanumLineIcons.Check, null, Modifier.size(17.dp), tint = Color.Black)
                                    }
                                }
                            }
                        }
                    }
                }
                Box(contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxWidth().height(9.dp).background(androidx.compose.ui.graphics.Brush.horizontalGradient(
                        (0..360 step 60).map { Color(collectionHue(it)) }), CircleShape))
                    Slider(hue, { hue = it; tint = collectionHue(it.toInt()) }, modifier = Modifier.semantics { contentDescription = "Matiz da coleção" }, enabled = !busy, valueRange = 0f..360f,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = Color.Transparent,
                            inactiveTrackColor = Color.Transparent))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (editing != null) OutlinedButton(onClick = ::resetEditor, enabled = !busy) { Text("Cancelar") }
                    Button(modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp),
                        enabled = !busy && name.isNotBlank(), onClick = {
                            val previous = editing
                            val item = ShoppingCollection(previous ?: java.util.UUID.randomUUID().toString(), name.trim(), icon, tint)
                            create(item) {
                                lastCreated = item.id.takeIf { previous == null }
                                resetEditor()
                            }
                        }) { Text(if (editing == null) "Criar coleção" else "Salvar") }
                }
                collections.firstOrNull { it.id == lastCreated }?.let { item ->
                    FilledTonalButton(onClick = { undoCreate(item) { lastCreated = null } }, enabled = !busy) {
                        Text("Desfazer criação de ${item.name}")
                    }
                }
                var other by rememberSaveable { mutableStateOf(false) }
                OutlinedButton(onClick = { other = !other }) { Text("Mais ícones e cores") }
                if (other) {
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        collectionIcons.filterNot { it in collectionArt }.forEach { item ->
                            FilterChip(icon == item, { icon = item.takeUnless { it == icon } }, { Text(item) })
                        }
                    }
                    val deepNames = listOf("Violeta", "Azul profundo", "Verde escuro", "Vinho", "Ocre", "Ardósia")
                    collectionTints.indices.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { i ->
                                val item = collectionTints[i]
                                Surface(onClick = { setSwatch(item.takeUnless { it == tint }) }, enabled = !busy,
                                    modifier = Modifier.weight(1f).height(48.dp).semantics {
                                        contentDescription = deepNames[i]
                                        selected = tint == item
                                    }, color = Color(item), shape = MaterialTheme.shapes.medium) {
                                    if (tint == item) Box(contentAlignment = Alignment.Center) {
                                        Icon(ArcanumLineIcons.Check, null, Modifier.size(20.dp), tint = symbolInk(Color(item)))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        error?.let { Text(it, color = colors.error) }
    })
    collections.firstOrNull { it.id == removing }?.let { group ->
        ArcanumSheet(onDismissRequest = { removing = null }, title = { Text("Excluir ${group.name}?") },
            text = {
                Column(Modifier.testTag("collection-removal")) {
                    AmountLine("Produtos vinculados", links.count { it.collectionId == group.id }.toString())
                }
                ReadingNote("Os produtos continuam na lista e nas outras coleções.")
            },
            confirmButton = { SheetButton(enabled = !busy, destructive = true, onClick = { delete(group); if (editing == group.id) resetEditor(); removing = null }) { Text("Excluir coleção") } },
            dismissButton = { ContextAction(onClick = { removing = null }) { Text("Cancelar") } })
    }
}

private fun symbolInk(background: Color) = if (background.luminance() > .179f) Color.Black else Color.White

private val symbolNames = mapOf(
    "headphones" to "Fones de ouvido", "monitor" to "Monitor", "keyboard" to "Teclado",
    "chair" to "Cadeira", "lamp" to "Luminária", "coffee" to "Café", "phone" to "Celular",
    "laptop" to "Notebook", "camera" to "Câmera", "watch" to "Relógio", "shirt" to "Camiseta",
    "sneaker" to "Tênis", "book" to "Livro", "gamepad" to "Controle", "tool" to "Ferramenta",
    "home" to "Casa", "backpack" to "Mochila", "plant" to "Planta", "utensils" to "Talheres",
    "dumbbell" to "Halter", "gift" to "Presente", "music" to "Música", "cpu" to "Processador", "tag" to "Etiqueta"
)

private val collectionArt = mapOf(
    "headphones" to br.com.contasalfa.R.drawable.shop_headphones,
    "monitor" to br.com.contasalfa.R.drawable.shop_monitor,
    "keyboard" to br.com.contasalfa.R.drawable.shop_keyboard,
    "chair" to br.com.contasalfa.R.drawable.shop_chair,
    "lamp" to br.com.contasalfa.R.drawable.shop_lamp,
    "coffee" to br.com.contasalfa.R.drawable.shop_coffee,
    "phone" to br.com.contasalfa.R.drawable.shop_phone,
    "laptop" to br.com.contasalfa.R.drawable.shop_laptop,
    "camera" to br.com.contasalfa.R.drawable.shop_camera,
    "watch" to br.com.contasalfa.R.drawable.shop_watch,
    "shirt" to br.com.contasalfa.R.drawable.shop_shirt,
    "sneaker" to br.com.contasalfa.R.drawable.shop_sneaker,
    "book" to br.com.contasalfa.R.drawable.shop_book,
    "gamepad" to br.com.contasalfa.R.drawable.shop_gamepad,
    "tool" to br.com.contasalfa.R.drawable.shop_tool,
    "home" to br.com.contasalfa.R.drawable.shop_home,
    "backpack" to br.com.contasalfa.R.drawable.shop_backpack,
    "plant" to br.com.contasalfa.R.drawable.shop_plant,
    "utensils" to br.com.contasalfa.R.drawable.shop_utensils,
    "dumbbell" to br.com.contasalfa.R.drawable.shop_dumbbell,
    "gift" to br.com.contasalfa.R.drawable.shop_gift,
    "music" to br.com.contasalfa.R.drawable.shop_music,
    "cpu" to br.com.contasalfa.R.drawable.shop_cpu,
    "tag" to br.com.contasalfa.R.drawable.shop_tag,
)

@Composable
internal fun CollectionSymbol(key: String, color: Color) {
    val resource = collectionArt[key]
    if (resource == null) Text(key, color = color)
    else Icon(painterResource(resource), symbolNames[key] ?: key, Modifier.size(21.dp), tint = color)
}
