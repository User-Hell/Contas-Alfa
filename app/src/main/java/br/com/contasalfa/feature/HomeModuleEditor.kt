package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import br.com.contasalfa.data.HomeDensity
import br.com.contasalfa.data.HomeDisplay
import br.com.contasalfa.data.HomeLimitStyle
import br.com.contasalfa.data.canUseHalfWidth
import br.com.contasalfa.data.decodeHomeDisplay
import br.com.contasalfa.data.originalDisplay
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
internal fun HomeModuleEditor(layout: HomeLayout, initial: List<HomeModule>, initialDisplay: HomeDisplay, available: List<HomeModule>,
    close: () -> Unit, apply: (List<HomeModule>, HomeDisplay) -> Unit) {
    var encoded by rememberSaveable(layout.name) { mutableStateOf(initial.joinToString(",") { it.name }) }
    var displayDraft by rememberSaveable(layout.name) { mutableStateOf(initialDisplay.encode()) }
    val display = decodeHomeDisplay(displayDraft) ?: layout.originalDisplay
    val dragStep = with(LocalDensity.current) { 54.dp.toPx() }
    val order = decodeHomeModules(encoded) ?: layout.originalModules
    fun update(modules: List<HomeModule>) { encoded = modules.joinToString(",") { it.name } }
    fun move(index: Int, next: Int) {
        val modules = order.toMutableList()
        modules.add(next, modules.removeAt(index))
        update(modules)
    }
    val moveByDrag by rememberUpdatedState<(HomeModule, Int) -> Boolean>({ module, direction ->
        val from = order.indexOf(module)
        val to = from + direction
        if (from < 0 || to !in order.indices) false else {
            move(from, to)
            true
        }
    })
    ArcanumSheet(onDismissRequest = close, title = { Text("Organizar ${layout.label}") }, text = {
        Text("Componentes ativos", style = MaterialTheme.typography.titleMedium)
        if (order.isEmpty()) Text("Nenhum componente selecionado.")
        order.forEachIndexed { index, module ->
            key(module) {
              Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).pointerInput(module, dragStep) {
                    var offset = 0f
                    detectDragGesturesAfterLongPress(onDragStart = { offset = 0f }) { change, amount ->
                        change.consume()
                        offset += amount.y
                        if (kotlin.math.abs(offset) >= dragStep) {
                            val direction = if (offset > 0) 1 else -1
                            moveByDrag(module, direction)
                            offset = 0f
                        }
                    }
                }.semantics { contentDescription = "Arrastar ${module.label}" }, contentAlignment = Alignment.Center) { Text("≡") }
                Text(module.label, Modifier.weight(1f))
                IconButton(enabled = index > 0, onClick = { move(index, index - 1) },
                    modifier = Modifier.semantics { contentDescription = "Subir ${module.label}" }) { Text("↑") }
                IconButton(enabled = index < order.lastIndex, onClick = { move(index, index + 1) },
                    modifier = Modifier.semantics { contentDescription = "Descer ${module.label}" }) { Text("↓") }
                IconButton(onClick = { update(order - module) },
                    modifier = Modifier.semantics { contentDescription = "Ocultar ${module.label}" }) { Text("−") }
                }
                if (module.canUseHalfWidth) FilterChip(module in display.halfWidth, {
                    val next = if (module in display.halfWidth) display.halfWidth - module else display.halfWidth + module
                    displayDraft = display.copy(halfWidth = next).encode()
                }, { Text("Meia largura") })
              }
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
        HorizontalDivider()
        Text("Densidade", style = MaterialTheme.typography.titleMedium)
        AlfaSegments(HomeDensity.entries.map { it.label }, display.density.ordinal) {
            displayDraft = display.copy(density = HomeDensity.entries[it]).encode()
        }
        Text("Estilo dos limites", style = MaterialTheme.typography.titleMedium)
        HomeLimitStyle.entries.chunked(2).forEach { styles ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                styles.forEach { style ->
                    FilterChip(display.limits == style, { displayDraft = display.copy(limits = style).encode() }, { Text(style.label) })
                }
            }
        }
        Text("Prévia da organização", style = MaterialTheme.typography.titleMedium)
        val gap = when (display.density) {
            HomeDensity.COMPACT -> 4.dp
            HomeDensity.BALANCED -> 8.dp
            HomeDensity.SPACIOUS -> 12.dp
        }
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            order.forEach { module ->
                Box(Modifier.fillMaxWidth(if (module in display.halfWidth) .5f else 1f)
                    .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium).padding(8.dp)) {
                    Text(if (module == HomeModule.LIMITS) "${module.label} · ${display.limits.label}" else module.label,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        TextButton(onClick = {
            update(layout.originalModules)
            displayDraft = layout.originalDisplay.encode()
        }) { Text("Restaurar organização original") }
    }, confirmButton = { SheetButton(onClick = { apply(order, display) }) { Text("Aplicar") } },
        dismissButton = { TextButton(onClick = close) { Text("Cancelar") } })
}
