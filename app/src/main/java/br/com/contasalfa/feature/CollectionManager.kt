package br.com.contasalfa.feature

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import br.com.contasalfa.app.ArcanumLineIcons
import br.com.contasalfa.data.collectionIcons
import br.com.contasalfa.data.collectionTints
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.CollectionProduct
import br.com.contasalfa.data.ShoppingCollection

@Composable
internal fun CollectionGallery(collections: List<ShoppingCollection>, counts: Map<String, Int>, total: Int,
    selected: String?, select: (String?) -> Unit, manage: () -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        FilterChip(selected == null, { select(null) }, { Text("Todas  $total", style = MaterialTheme.typography.labelMedium) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.surface))
        collections.sortedWith(compareByDescending<ShoppingCollection> { counts[it.id] ?: 0 }
            .thenBy { java.text.Normalizer.normalize(it.name.lowercase(), java.text.Normalizer.Form.NFD) }).forEach { group ->
            key(group.id) {
                FilterChip(selected == group.id, { select(group.id) }, colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surface, selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary), label = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        if (group.icon.isNullOrBlank()) ReferenceItemGlyph(group.name, Modifier.size(18.dp), group.tint?.let { Color(it) } ?: shoppingColor(if ("áudio" in group.name.lowercase()) 0xFFB49AFF else 0xFF78B7FF, MaterialTheme.colorScheme.primary))
                        Text("${group.icon?.plus(" ") ?: ""}${group.name}", maxLines = 1, style = MaterialTheme.typography.labelMedium,
                            color = group.tint?.let { Color(it) } ?: LocalContentColor.current)
                        Text("${counts[group.id] ?: 0}", style = MaterialTheme.typography.labelSmall)
                    }
                })
            }
        }
        OutlinedButton(onClick = manage) { Text("Gerenciar coleções") }
    }
}

@Composable
internal fun CollectionManager(collections: List<ShoppingCollection>, links: List<CollectionProduct>,
    busy: Boolean, error: String?, close: () -> Unit, save: (String?, String, String?, Int?) -> Unit, delete: (ShoppingCollection) -> Unit,
    create: (ShoppingCollection, () -> Unit) -> Unit, undoCreate: (ShoppingCollection, () -> Unit) -> Unit) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var icon by rememberSaveable { mutableStateOf<String?>(null) }
    var tint by rememberSaveable { mutableStateOf<Int?>(null) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var createdId by rememberSaveable { mutableStateOf<String?>(null) }
    var createdName by rememberSaveable { mutableStateOf("") }
    var createdIcon by rememberSaveable { mutableStateOf<String?>(null) }
    if (creating) {
        val icons = ArcanumLineIcons
        val illustrations = listOf(icons.Target, icons.Gauge, icons.Home, icons.Shield, icons.Check)
        val labels = listOf("Favoritos", "Organização", "Casa", "Preferidos", "Concluídos")
        RegistrationWizard(
            title = "Nova coleção",
            steps = listOf(
                RegistrationStep("Nome", "Como se chama a coleção?"),
                RegistrationStep("Ícone", "Qual ícone representa a coleção?", RegistrationInput.Choice, iconGrid = true,
                    options = collectionIcons.mapIndexed { index, icon ->
                        RegistrationChoice(icon, labels[index], illustrations[index])
                    }),
            ),
            close = { creating = false; createdId = null },
            save = { answers, complete ->
                val item = ShoppingCollection(java.util.UUID.randomUUID().toString(), answers[0].trim(), answers[1])
                create(item) {
                    createdId = item.id
                    createdName = item.name
                    createdIcon = item.icon
                    complete()
                }
            },
            undo = { complete ->
                createdId?.let { id ->
                    undoCreate(ShoppingCollection(id, createdName, createdIcon)) {
                        createdId = null
                        complete()
                    }
                }
            },
            busy = busy,
            error = error,
        )
        return
    }
    ArcanumSheet(onDismissRequest = { if (!busy) close() }, title = { Text("Gerenciar coleções") }, text = {
        if (collections.isEmpty()) ArcanumEmptyMessage("Nenhuma coleção", ArcanumLineIcons.Cart)
        collections.forEachIndexed { index, group ->
            key(group.id) {
                val colors = MaterialTheme.colorScheme
                val accent = group.tint?.let { Color(it) } ?: shoppingColor(
                    listOf(0xFFA992FA, 0xFF80B9FF, 0xFF5FD3A4, 0xFFF0C46B)[index % 4], colors.primary)
                FinanceCard(compact = true) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(color = accent.copy(alpha = .17f), shape = MaterialTheme.shapes.medium) {
                            Box(Modifier.size(42.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                if (group.icon.isNullOrBlank()) ReferenceItemGlyph(group.name, Modifier.size(21.dp), accent)
                                else Text(group.icon.orEmpty(), color = accent)
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(group.name, style = MaterialTheme.typography.titleSmall)
                            val count = links.count { it.collectionId == group.id }
                            Text(if (count == 1) "1 produto" else "$count produtos",
                                color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { editing = group.id; name = group.name; icon = group.icon; tint = group.tint },
                            enabled = !busy) {
                            Icon(ArcanumLineIcons.Edit, "Editar ${group.name}", Modifier.size(18.dp))
                        }
                        IconButton(onClick = { removing = group.id }, enabled = !busy) {
                            Icon(ArcanumLineIcons.Trash, "Excluir ${group.name}", Modifier.size(18.dp), tint = colors.error)
                        }
                    }
                }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }, confirmButton = {
        SheetButton(enabled = !busy, onClick = { creating = true }) { Text("Nova coleção") }
    })
    editing?.let { id ->
        AlertDialog(onDismissRequest = { editing = null },
            title = { Text(if (id.isEmpty()) "Nova coleção" else "Renomear coleção") },
            text = {
                Column {
                    OutlinedTextField(name, { name = it.take(80) }, label = { Text("Nome") }, singleLine = true)
                    Text("Ícone")
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        collectionIcons.forEach { option ->
                            FilterChip(icon == option, { icon = option.takeUnless { it == icon } }, { Text(option) })
                        }
                    }
                    Text("Cor")
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        collectionTints.forEachIndexed { index, option ->
                            FilterChip(tint == option, { tint = option.takeUnless { it == tint } },
                                { Text("● ${index + 1}", color = Color(option)) })
                        }
                    }
                }
            },
            confirmButton = { TextButton(enabled = name.isNotBlank() && !busy, onClick = {
                save(id.takeIf { it.isNotEmpty() }, name, icon, tint)
                editing = null
            }) { Text("Salvar coleção") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancelar") } })
    }
    collections.firstOrNull { it.id == removing }?.let { group ->
        AlertDialog(onDismissRequest = { removing = null }, title = { Text("Excluir ${group.name}?") },
            text = { Text("Os produtos continuam na lista e nas outras coleções.") },
            confirmButton = { TextButton(enabled = !busy, onClick = { delete(group); removing = null }) { Text("Excluir coleção") } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancelar") } })
    }
}
