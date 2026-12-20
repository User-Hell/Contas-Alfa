package br.com.contasalfa.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import br.com.contasalfa.feature.AlfaSegments
import br.com.contasalfa.feature.FinanceCard
import br.com.contasalfa.feature.FinanceScreen

@Composable
internal fun NavigationEditor(initial: NavigationOptions, back: () -> Unit, save: (NavigationOptions) -> Unit) {
    var encoded by rememberSaveable { mutableStateOf(initial.encode()) }
    val options = NavigationOptions.decode(encoded) ?: NavigationOptions()
    fun move(index: Int, next: Int) {
        val tabs = options.tabs.toMutableList()
        tabs.add(next, tabs.removeAt(index))
        encoded = options.copy(tabs = tabs).encode()
    }
    FinanceScreen(title = null) {
        br.com.contasalfa.feature.ArcanumInternalHeader("Personalizar Navegação", back)
        AlfaSegments(listOf("Barra flutuante", "Barra integrada"), if (options.floating) 0 else 1) {
            encoded = options.copy(floating = it == 0).encode()
        }
        FinanceCard {
            Text("Destinos ativos (3–5 · Home obrigatória)", style = MaterialTheme.typography.titleSmall)
            options.tabs.forEachIndexed { index, tab ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tab.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    if (tab == AppTab.HOME) Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                        Text("Obrigatório", Modifier.padding(5.dp), style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(enabled = index > 0, onClick = { move(index, index - 1) },
                        modifier = Modifier.semantics { contentDescription = "Subir ${tab.label}" }) { Text("↑") }
                    IconButton(enabled = index < options.tabs.lastIndex, onClick = { move(index, index + 1) },
                        modifier = Modifier.semantics { contentDescription = "Descer ${tab.label}" }) { Text("↓") }
                    if (tab != AppTab.HOME) IconButton(enabled = options.tabs.size > 3,
                        onClick = { encoded = options.copy(tabs = options.tabs - tab).encode() },
                        modifier = Modifier.semantics { contentDescription = "Remover ${tab.label} da barra" }) { Text("−") }
                }
            }
            if (options.tabs.size == 5) Text("A barra está com cinco destinos. Remova um para adicionar outro.")
            AppTab.entries.filterNot { it in options.tabs }.forEach { tab ->
                TextButton(enabled = options.tabs.size < 5,
                    onClick = { encoded = options.copy(tabs = options.tabs + tab).encode() }) {
                    Text("Adicionar ${tab.label}")
                }
            }
        }
        FinanceCard {
            AppBottomBar(AppTab.HOME, options, preview = true) {}
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Mostrar nomes", Modifier.weight(1f))
                Switch(options.labels, { encoded = options.copy(labels = it).encode() })
            }
        }
        TextButton(onClick = { encoded = NavigationOptions().encode() }) { Text("Restaurar navegação original") }
        Button(onClick = { save(options) }, modifier = Modifier.fillMaxWidth()) { Text("Aplicar navegação") }
    }
}
