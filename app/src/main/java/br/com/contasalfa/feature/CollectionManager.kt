package br.com.contasalfa.feature

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.CollectionProduct
import br.com.contasalfa.data.ShoppingCollection

@Composable
internal fun CollectionGallery(collections: List<ShoppingCollection>, counts: Map<String, Int>,
    selected: String?, select: (String?) -> Unit, manage: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Coleções", style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = manage) { Text("Gerenciar coleções") }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected == null, { select(null) }, { Text("Todos") })
        collections.forEach { group ->
            key(group.id) {
                FilterChip(selected == group.id, { select(group.id) }, {
                    Column(Modifier.padding(vertical = 8.dp)) {
                        Text(group.name, maxLines = 2)
                        Text("${counts[group.id] ?: 0} produtos", style = MaterialTheme.typography.labelSmall)
                    }
                })
            }
        }
    }
}

@Composable
internal fun CollectionManager(collections: List<ShoppingCollection>, links: List<CollectionProduct>,
    busy: Boolean, error: String?, close: () -> Unit, save: (String?, String) -> Unit, delete: (ShoppingCollection) -> Unit) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = !busy, onBack = close)
    FinanceScreen(title = "Gerenciar coleções") {
        TextButton(onClick = close, enabled = !busy) { Text("‹ Voltar") }
        Button(onClick = { editing = ""; name = "" }, enabled = !busy) { Text("Nova coleção") }
        if (collections.isEmpty()) Text("Nenhuma coleção criada.")
        collections.forEach { group ->
            key(group.id) {
                FinanceCard {
                    OverviewLine(group.name, "", "${links.count { it.collectionId == group.id }} produtos")
                    Row {
                        TextButton(onClick = { editing = group.id; name = group.name }, enabled = !busy) { Text("Renomear") }
                        TextButton(onClick = { removing = group.id }, enabled = !busy) { Text("Excluir coleção") }
                    }
                }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    editing?.let { id ->
        AlertDialog(onDismissRequest = { editing = null },
            title = { Text(if (id.isEmpty()) "Nova coleção" else "Renomear coleção") },
            text = { OutlinedTextField(name, { name = it.take(80) }, label = { Text("Nome") }, singleLine = true) },
            confirmButton = { TextButton(enabled = name.isNotBlank() && !busy, onClick = {
                save(id.takeIf { it.isNotEmpty() }, name)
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
