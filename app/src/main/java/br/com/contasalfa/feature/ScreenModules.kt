package br.com.contasalfa.feature

import br.com.contasalfa.app.ArcanumLineIcons as DetailIcons

import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.contasalfa.app.AlfaTokens

internal val LocalOrganizeScreen = compositionLocalOf<(() -> Unit)?> { null }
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
    fun Header(title: String, inlineTools: Boolean = false, content: @Composable () -> Unit) {
        var editing by rememberSaveable { mutableStateOf(false) }
        Column(Modifier.fillMaxWidth()) {
            if (inlineTools) {
                val organize: () -> Unit = { editing = true }
                CompositionLocalProvider(LocalOrganizeScreen provides organize) { content() }
            } else {
                ModuleTrigger { editing = true }
                content()
            }
        }
        if (editing) ArcanumSheet(onDismissRequest = { editing = false }, title = { Text("Organizar módulos") },
            text = {
                Text(title, style = MaterialTheme.typography.labelMedium)
                positions.value.forEachIndexed { position, index ->
                    key(index) {
                        val name = labels[index]
                        val off = index in hidden.value
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(14.dp)) {
                            Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                Text(name, style = MaterialTheme.typography.titleSmall)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(enabled = position > 0, onClick = { move(position, position - 1) },
                                        modifier = Modifier.semantics { contentDescription = "Subir $name" }) { Text("↑") }
                                    IconButton(enabled = position < labels.lastIndex, onClick = { move(position, position + 1) },
                                        modifier = Modifier.semantics { contentDescription = "Descer $name" }) { Text("↓") }
                                    TextButton(onClick = {
                                        hidden.value = if (off) hidden.value - index else hidden.value + index
                                    }) { Text(if (off) "Mostrar" else "Ocultar") }
                                    var open by remember { mutableStateOf(false) }
                                    val choices = listOf("Padrão", "Compacto", "Grande")
                                    Box {
                                        TextButton(onClick = { open = true }) { Text(choices[density.value[index]]) }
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
                }
                TextButton(onClick = {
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
internal fun ModuleTrigger(open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val palette = br.com.contasalfa.app.LocalReferenceSwatch.current
    val day = !br.com.contasalfa.app.LocalShellDark.current && palette != null
    val rail = if (day) checkNotNull(palette).rail else palette?.night ?: colors.surfaceVariant
    val ink = if (day) androidx.compose.ui.graphics.Color(0xFF14171F) else if (palette != null)
        androidx.compose.ui.graphics.Color(0xFFFFF8E8) else colors.onSurface
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(DetailIcons.Mark, null, Modifier.size(18.dp), tint = colors.onBackground)
        HorizontalDivider(Modifier.weight(1f), color = colors.onBackground.copy(alpha = .2f))
        FilledTonalButton(onClick = open, modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = rail, contentColor = ink)) {
            DetailLabel(DetailIcons.Settings, "Organizar esta tela")
        }
    }
}
