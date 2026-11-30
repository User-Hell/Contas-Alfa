package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.HomeLayout
import br.com.contasalfa.data.HomeModule
import br.com.contasalfa.data.decodeHomeModules
import br.com.contasalfa.data.originalModules

@Composable
internal fun HomeModuleEditor(layout: HomeLayout, initial: List<HomeModule>, available: List<HomeModule>,
    close: () -> Unit, apply: (List<HomeModule>) -> Unit) {
    var encoded by rememberSaveable(layout.name) { mutableStateOf(initial.joinToString(",") { it.name }) }
    val order = decodeHomeModules(encoded) ?: layout.originalModules
    fun update(modules: List<HomeModule>) { encoded = modules.joinToString(",") { it.name } }
    fun move(index: Int, next: Int) {
        val modules = order.toMutableList()
        modules.add(next, modules.removeAt(index))
        update(modules)
    }
    ArcanumSheet(onDismissRequest = close, title = { Text("Organizar ${layout.label}") }, text = {
        Text("Componentes ativos", style = MaterialTheme.typography.titleMedium)
        if (order.isEmpty()) Text("Nenhum componente selecionado.")
        order.forEachIndexed { index, module ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(module.label, Modifier.weight(1f))
                IconButton(enabled = index > 0, onClick = { move(index, index - 1) },
                    modifier = Modifier.semantics { contentDescription = "Subir ${module.label}" }) { Text("↑") }
                IconButton(enabled = index < order.lastIndex, onClick = { move(index, index + 1) },
                    modifier = Modifier.semantics { contentDescription = "Descer ${module.label}" }) { Text("↓") }
                IconButton(onClick = { update(order - module) },
                    modifier = Modifier.semantics { contentDescription = "Ocultar ${module.label}" }) { Text("−") }
            }
        }
        val inactive = available.filterNot { it in order }
        if (inactive.isNotEmpty()) {
            HorizontalDivider()
            Text("Componentes disponíveis", style = MaterialTheme.typography.titleMedium)
            inactive.forEach { module ->
                TextButton(onClick = { update(order + module) }) { Text("Adicionar ${module.label}") }
            }
        }
        TextButton(onClick = { update(layout.originalModules) }) { Text("Restaurar organização original") }
    }, confirmButton = { SheetButton(onClick = { apply(order) }) { Text("Aplicar") } },
        dismissButton = { TextButton(onClick = close) { Text("Cancelar") } })
}
