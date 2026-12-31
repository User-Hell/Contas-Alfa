package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import br.com.contasalfa.app.ArcanumLineIcons
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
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
    val narrow=compactTextSpace()
    val dragStep = with(LocalDensity.current) { if(narrow) 98.dp.toPx() else 62.dp.toPx() }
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
    ArcanumSheet(onDismissRequest = close, title = { Text("Organizar módulos") }, text = {
        SectionLabel("Início · ${layout.label}",order.size)
        if (order.isEmpty()) ArcanumEmptyMessage("Nenhum componente selecionado.")
        order.forEachIndexed { index, module ->
            key(module) {
              Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh,MaterialTheme.shapes.extraSmall).padding(6.dp)) {
                if(narrow) Text(module.label,Modifier.padding(horizontal=10.dp,vertical=6.dp),style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.onSurface)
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
                }.semantics { contentDescription = "Arrastar ${module.label}" }, contentAlignment = Alignment.Center) { Icon(ArcanumLineIcons.List,null,Modifier.size(18.dp)) }
                if(narrow) Spacer(Modifier.weight(1f)) else Text(module.label, Modifier.weight(1f),style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurface)
                OrderButtons(module.label, index, order.lastIndex) { move(index, it) }
                Spacer(Modifier.width(6.dp))
                FilledTonalIconButton(onClick = { update(order - module) },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer),
                    modifier = Modifier.size(48.dp)) { Icon(ArcanumLineIcons.Minus,"Ocultar ${module.label}",Modifier.size(18.dp)) }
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
            SectionLabel("Componentes disponíveis",inactive.size)
            inactive.forEach { module ->
                OutlinedButton(onClick={update(order+module)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=MaterialTheme.shapes.extraSmall) {
                    Text("Adicionar ${module.label}",Modifier.weight(1f),style=MaterialTheme.typography.labelLarge)
                    Icon(ArcanumLineIcons.Plus,null,Modifier.size(18.dp))
                }
            }
        }
        HorizontalDivider()
        Text("Densidade", style = MaterialTheme.typography.titleMedium)
        AlfaSegments(HomeDensity.entries.map { it.label }, display.density.ordinal) {
            displayDraft = display.copy(density = HomeDensity.entries[it]).encode()
        }
        Text("Estilo dos limites", style = MaterialTheme.typography.titleMedium)
        HomeLimitStyle.entries.chunked(if(narrow)1 else 2).forEach { styles ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                styles.forEach { style ->
                    FilterChip(modifier = Modifier.weight(1f).heightIn(min = 48.dp), selected = display.limits == style,
                        onClick = { displayDraft = display.copy(limits = style).encode() },
                        leadingIcon = { LimitSample(style) }, label = { Text(style.label, style = MaterialTheme.typography.labelMedium) })
                }
            }
        }
        Text("Prévia da organização", style = MaterialTheme.typography.titleMedium)
        val gap = when (display.density) {
            HomeDensity.COMPACT -> 4.dp
            HomeDensity.BALANCED -> 8.dp
            HomeDensity.SPACIOUS -> 12.dp
        }
        HomeModuleGrid(order.filter { it in available }, display.halfWidth, gap) { module ->
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.medium).padding(10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                if (module == HomeModule.LIMITS) LimitSample(display.limits)
                else Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    repeat(if (module == HomeModule.AGENDA) 7 else 1) {
                        Box(Modifier.weight(1f).height(7.dp).background(MaterialTheme.colorScheme.primary.copy(alpha=if(it==0).75f else .28f),MaterialTheme.shapes.small))
                    }
                }
                Text(if (module == HomeModule.LIMITS) "${module.label} · ${display.limits.label}" else module.label,
                    style = MaterialTheme.typography.labelMedium)
            }
        }
        OutlinedButton(onClick = {
            update(layout.originalModules)
            displayDraft = layout.originalDisplay.encode()
        }) { Text("Restaurar esta tela") }
    }, confirmButton = { SheetButton(onClick = { apply(order, display) }) { Text("Aplicar") } },
        dismissButton = { ContextAction(onClick = close) { Text("Cancelar") } })
}

@Composable
private fun LimitSample(style: HomeLimitStyle) {
    val ink = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(26.dp)) {
        val unit = size.width / 26f
        fun bar(x: Int, y: Int, end: Int) = drawLine(ink, Offset(x * unit, y * unit),
            Offset(end * unit, y * unit), 3f * unit, StrokeCap.Round)
        when (style) {
            HomeLimitStyle.RINGS -> drawArc(ink, -90f, 270f, false, Offset(4 * unit, 4 * unit),
                androidx.compose.ui.geometry.Size(18 * unit, 18 * unit),
                style = androidx.compose.ui.graphics.drawscope.Stroke(3 * unit, cap = StrokeCap.Round))
            HomeLimitStyle.BARS -> { bar(3, 6, 22); bar(3, 13, 14); bar(3, 20, 18) }
            HomeLimitStyle.SEGMENTS -> { bar(2, 13, 6); bar(11, 13, 15); bar(20, 13, 24) }
            HomeLimitStyle.COMPACT -> { drawCircle(ink, 3 * unit, Offset(5 * unit, 13 * unit)); bar(12, 13, 23) }
        }
    }
}
