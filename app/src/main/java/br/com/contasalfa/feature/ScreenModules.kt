package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.ui.draw.rotate
import br.com.contasalfa.app.ArcanumLineIcons
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.contasalfa.app.AlfaTokens

internal val LocalToolsMenu = staticCompositionLocalOf<(() -> Unit)?> { null }
internal val LocalPageBack = staticCompositionLocalOf<(() -> Unit)?> { null }

// Only presentation state belongs here. In particular, hiding a module does not
// delete its records or change the calculation shown in another module.
@Stable
internal class ScreenModules(
    val labels: List<String>,
    private val positions: MutableState<List<Int>>,
    private val hidden: MutableState<List<Int>>,
    private val density: MutableState<List<Int>>,
) {
    val visible: List<Int> get() = positions.value.filterNot { it in hidden.value }
    private fun move(from: Int, to: Int) {
        if (to !in labels.indices) return
        val next = positions.value.toMutableList()
        next.add(to, next.removeAt(from))
        positions.value = next
    }

    @Composable
    fun Block(index: Int, content: @Composable ColumnScope.() -> Unit) {
        val size = density.value[index]
        val gap = when (size) { 1 -> 4.dp; 2 -> 16.dp; else -> 8.dp }
        Column(Modifier.fillMaxWidth().padding(vertical = if (size == 2) 8.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(gap)) {
            CompositionLocalProvider(LocalModuleSpacing provides gap) { content() }
        }
    }

    @Composable
    fun Header(title: String, inline: Boolean = false, section: String = title, content: @Composable () -> Unit) {
        var editing by rememberSaveable { mutableStateOf(false) }
        Column(Modifier.fillMaxWidth()) {
            if (!inline) ModuleTrigger(section) { editing = true }
            CompositionLocalProvider(LocalOrganize provides { editing = true }) { content() }
        }
        if (editing) ArcanumSheet(onDismissRequest = { editing = false }, title = { Text("Organizar módulos") },
            text = {
                SectionLabel(title, visible.size)
                positions.value.forEachIndexed { position, index ->
                    key(index) {
                        val name = labels[index]
                        val off = index in hidden.value
                        val colors = MaterialTheme.colorScheme
                        Surface(color = if (off) colors.surfaceContainerLow else colors.surfaceContainerHigh,
                            shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text((position + 1).toString(), Modifier.background(colors.primaryContainer, MaterialTheme.shapes.small)
                                        .padding(horizontal = 9.dp, vertical = 5.dp), style = MaterialTheme.typography.labelLarge,
                                        color = colors.onPrimaryContainer)
                                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    OrderButtons(name, position, labels.lastIndex) { target -> move(position, target) }
                                    ContextAction(onClick = {
                                        hidden.value = if (off) hidden.value - index else hidden.value + index
                                    }, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        contentPadding = PaddingValues(horizontal = 4.dp)) { Text(if (off) "Mostrar" else "Ocultar") }
                                }
                                var open by remember { mutableStateOf(false) }
                                val choices = listOf("Padrão", "Compacto", "Grande")
                                Box {
                                    ArcanumActionRow("Espaçamento · ${choices[density.value[index]]}") { open = true }
                                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                                        choices.forEachIndexed { value, label ->
                                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                                density.value = density.value.toMutableList().apply { set(index, value) }
                                                open = false
                                            })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                FilledTonalButton(onClick = {
                    positions.value = labels.indices.toList()
                    hidden.value = emptyList()
                    density.value = List(labels.size) { 0 }
                }) { Text("Restaurar esta tela") }
            }, confirmButton = { SheetButton(onClick = { editing = false }) { Text("Fechar") } })
    }
}

internal val LocalModuleSpacing = compositionLocalOf { 8.dp }

@Composable
internal fun rememberScreenModules(vararg names: String): ScreenModules {
    val labels = names.toList()
    val positions = rememberSaveable(labels) { mutableStateOf(labels.indices.toList()) }
    val hidden = rememberSaveable(labels) { mutableStateOf(emptyList<Int>()) }
    val density = rememberSaveable(labels) { mutableStateOf(List(labels.size) { 0 }) }
    return remember(labels) { ScreenModules(labels, positions, hidden, density) }
}

@Composable
internal fun ModuleTrigger(section: String, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(4.dp, 16.dp).background(colors.primary, RoundedCornerShape(2.dp)))
        Text(section, Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
        Surface(onClick = open, shape = RoundedCornerShape(14.dp),
            color = colors.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)) {
            Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val iconOnly = compactTextSpace()
                Icon(br.com.contasalfa.app.ArcanumLineIcons.Sliders,
                    if (iconOnly) "Organizar esta tela" else null, Modifier.size(18.dp), tint = colors.primary)
                if (!iconOnly) Text("Organizar esta tela", style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant)
            }
        }
    }
}

internal val LocalOrganize = staticCompositionLocalOf<()->Unit> { {} }

@Composable
internal fun SectionLabel(title:String, count:Int) {
    val c=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants=true){}.padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(4.dp,16.dp).background(c.primary,MaterialTheme.shapes.small))
        Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleSmall,color=c.onSurface)
        Text(count.toString(),Modifier.background(c.primaryContainer,MaterialTheme.shapes.extraSmall).padding(horizontal=10.dp, vertical=5.dp),color=c.onPrimaryContainer,style=MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun OrderButtons(label: String, position: Int, last: Int, move: (Int) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(enabled = position > 0, onClick = { move(position - 1) }, modifier = Modifier.size(48.dp)) {
                Icon(ArcanumLineIcons.ChevronRight, "Subir $label", Modifier.size(20.dp).rotate(-90f))
            }
            Box(Modifier.width(1.dp).height(20.dp).background(MaterialTheme.colorScheme.outlineVariant))
            IconButton(enabled = position < last, onClick = { move(position + 1) }, modifier = Modifier.size(48.dp)) {
                Icon(ArcanumLineIcons.ChevronRight, "Descer $label", Modifier.size(20.dp).rotate(90f))
            }
        }
    }
}
