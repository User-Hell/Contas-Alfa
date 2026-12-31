package br.com.contasalfa.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.selection.toggleable
import br.com.contasalfa.feature.OrderButtons
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
                if (index > 0) HorizontalDivider()
                Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(tab.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text(tab.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    if (tab == AppTab.HOME) {
                        Surface(shape = MaterialTheme.shapes.large, color = incomeAccent().copy(alpha = .12f)) {
                            Text("Obrigatória", Modifier.padding(5.dp), style = MaterialTheme.typography.labelSmall, color = incomeAccent())
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp,Alignment.End)){
                    OrderButtons(tab.label, index, options.tabs.lastIndex) { move(index, it) }
                    if (tab != AppTab.HOME) OutlinedIconButton(enabled = options.tabs.size > 3,
                        onClick = { encoded = options.copy(tabs = options.tabs - tab).encode() },
                        modifier = Modifier.size(48.dp)) {
                        Icon(ArcanumLineIcons.Minus, "Remover ${tab.label} da barra")
                    }
                }
                }
            }
            if (options.tabs.size == 5) br.com.contasalfa.feature.ReadingNote("A barra está com cinco destinos. Remova um para adicionar outro.")
            AppTab.entries.filterNot { it in options.tabs }.forEach { tab ->
                FilledTonalButton(modifier=Modifier.fillMaxWidth(),enabled = options.tabs.size < 5,
                    onClick = { encoded = options.copy(tabs = options.tabs + tab).encode() }) {
                    Text("Adicionar ${tab.label}")
                }
            }
        }
        FinanceCard {
            AppBottomBar(AppTab.HOME, options, preview = true) {}
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(options.labels,
                role = androidx.compose.ui.semantics.Role.Switch) { encoded = options.copy(labels = it).encode() },
                verticalAlignment = Alignment.CenterVertically) {
                Text("Mostrar nomes", Modifier.weight(1f))
                Switch(options.labels, onCheckedChange = null)
            }
        }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { encoded = NavigationOptions().encode() }) { Text("Restaurar navegação original") }
        Button(onClick = { save(options) }, modifier = Modifier.fillMaxWidth()) { Text("Aplicar navegação") }
    }
}
