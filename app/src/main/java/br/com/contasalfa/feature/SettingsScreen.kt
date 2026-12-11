package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import br.com.contasalfa.app.ColorRole
import br.com.contasalfa.app.SemanticColors
import br.com.contasalfa.app.decodeRoles
import br.com.contasalfa.app.encodeRoles
import br.com.contasalfa.app.roleColor
import androidx.compose.material3.Slider
import androidx.compose.ui.graphics.toArgb
import br.com.contasalfa.app.DefaultAccent
import br.com.contasalfa.app.ContasAlfaTheme
import br.com.contasalfa.app.readableOn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import br.com.contasalfa.mascot.MascotMediaSettings

@Composable
fun SettingsScreen(
    mascotEnabled: Boolean,
    onMascotEnabled: (Boolean) -> Unit,
    lightTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    error: String?,
    accent: Int = DefaultAccent,
    onAccentChange: (Int) -> Unit = {},
    financialMonthStart: Int = 1,
    onFinancialMonthStart: (Int) -> Unit = {},
    navigationSettings: @Composable () -> Unit = {},
    expressionEditor: ((br.com.contasalfa.mascot.MascotExpression) -> Unit)? = null,
    followsSystem: Boolean = false,
    themeSeeds: Pair<Int, Int> = accent to accent,
    kyuReduceMotion: Boolean = false,
    setKyuReduceMotion: (Boolean) -> Unit = {},
    semanticColors: SemanticColors = SemanticColors(),
    applyAppearance: (Boolean, Boolean, Int, Int, SemanticColors) -> Unit = { _, light, day, night, _ ->
        onThemeChange(light)
        onAccentChange(if (light) day else night)
    },
    agendaList: Boolean = false,
    onAgendaList: (Boolean) -> Unit = {},
    dataSettings: @Composable () -> Unit = {},
    onOpenData: (() -> Unit)? = null,
) {
    FinanceScreen(title = "Ajustes") {
        val colors = MaterialTheme.colorScheme
        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
            color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
            Text("Arcanum", Modifier.padding(16.dp), style = MaterialTheme.typography.headlineSmall)
        }
        Text("Personalização", style = MaterialTheme.typography.titleMedium)
        FinanceCard {
            Text("Aparência", style = MaterialTheme.typography.titleMedium)
            var editing by rememberSaveable { mutableStateOf(false) }
            Text(if (followsSystem) "Seguir tema do sistema" else if (lightTheme) "Tema claro" else "Tema escuro")
            TextButton(onClick = { editing = true }) { Text("Editar aparência") }
            if (editing) AppearanceEditor(followsSystem, lightTheme, themeSeeds, semanticColors, { editing = false }) { system, light, day, night, semantic ->
                applyAppearance(system, light, day, night, semantic)
                editing = false
            }
        }
        FinanceCard {
            Text("Agenda da Home", style = MaterialTheme.typography.titleMedium)
            AlfaSegments(listOf("Mensal", "Compromissos"), if (agendaList) 1 else 0) { onAgendaList(it == 1) }
            navigationSettings()
        }
        FinanceCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Mascote", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Switch(checked = mascotEnabled, onCheckedChange = onMascotEnabled,
                    modifier = Modifier.semantics { contentDescription = "Mostrar mascote" })
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Reduzir movimento do Kyu", Modifier.weight(1f))
                Switch(kyuReduceMotion, setKyuReduceMotion)
            }
            MascotMediaSettings(expressionEditor)
        }
        Text("Preferências financeiras", style = MaterialTheme.typography.titleMedium)
        FinanceCard {
            Text("Mês financeiro", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onFinancialMonthStart(financialMonthStart - 1) },
                    enabled = financialMonthStart > 1) { Text("−") }
                Text("Início no dia $financialMonthStart")
                TextButton(onClick = { onFinancialMonthStart(financialMonthStart + 1) },
                    enabled = financialMonthStart < 31) { Text("+") }
            }
        }
        Text("Dados", style = MaterialTheme.typography.titleMedium)
        if (onOpenData != null) FinanceCard {
            TextButton(onClick = onOpenData) { Text("Backup e restauração") }
        } else dataSettings()
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun AppearanceEditor(system: Boolean, light: Boolean, seeds: Pair<Int, Int>, semantic: SemanticColors, close: () -> Unit,
    apply: (Boolean, Boolean, Int, Int, SemanticColors) -> Unit) {
    val deviceLight = !androidx.compose.foundation.isSystemInDarkTheme()
    var mode by rememberSaveable { mutableIntStateOf(if (system) 2 else if (light) 0 else 1) }
    var day by rememberSaveable { mutableIntStateOf(seeds.first) }
    var night by rememberSaveable { mutableIntStateOf(seeds.second) }
    var custom by rememberSaveable { mutableStateOf(false) }
    var dayRoles by rememberSaveable { mutableStateOf(semantic.light.encodeRoles()) }
    var nightRoles by rememberSaveable { mutableStateOf(semantic.dark.encodeRoles()) }
    var role by rememberSaveable { mutableStateOf(ColorRole.ACCENT) }
    var systemPreviewLight by rememberSaveable { mutableStateOf(deviceLight) }
    val previewLight = if (mode == 2) systemPreviewLight else mode == 0
    val seed = if (previewLight) day else night
    val overrides = decodeRoles(if (previewLight) dayRoles else nightRoles).orEmpty()
    fun override(value: Int?) {
        val next = if (value == null) overrides - role else overrides + (role to value)
        if (previewLight) dayRoles = next.encodeRoles() else nightRoles = next.encodeRoles()
    }
    fun choose(value: Int) { if (previewLight) day = value else night = value }
    val palettes = listOf("Original" to DefaultAccent, "Oceano" to 0xFF126E92.toInt(),
        "Ametista" to 0xFF9253AC.toInt(), "Floresta" to 0xFF228064.toInt(),
        "Grafite" to 0xFF626673.toInt(), "Âmbar" to 0xFFB17620.toInt())
    ArcanumSheet(onDismissRequest = close, title = { Text("Aparência") }, text = {
        AlfaSegments(listOf("Claro", "Escuro", "Sistema"), mode) { mode = it }
        if (mode == 2) {
            Text("Editar variante", style = MaterialTheme.typography.labelLarge)
            AlfaSegments(listOf("Paleta clara", "Paleta escura"), if (systemPreviewLight) 0 else 1) {
                systemPreviewLight = it == 0
            }
        }
        Text(if (previewLight) "Paleta do tema claro" else "Paleta do tema escuro")
        palettes.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (name, color) ->
                    ContasAlfaTheme(!previewLight, color) {
                        val colors = MaterialTheme.colorScheme
                        Surface(onClick = { choose(color) }, modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.medium, color = colors.background,
                            border = androidx.compose.foundation.BorderStroke(if (seed == color) 2.dp else 1.dp,
                                if (seed == color) colors.primary else colors.outlineVariant)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Surface(color = colors.surfaceContainerHighest, shape = MaterialTheme.shapes.small) {
                                    Row(Modifier.fillMaxWidth().padding(8.dp)) {
                                        Surface(color = colors.primary, shape = CircleShape, modifier = Modifier.size(18.dp)) {}
                                    }
                                }
                                Text(name)
                            }
                        }
                    }
                }
            }
        }
        TextButton(onClick = { custom = !custom }) { Text(if (custom) "Recolher cores" else "Personalizar cores") }
        if (custom) {
            FilterChipRow(ColorRole.entries.map { it.label }, setOf(role.ordinal), onSelect = {
                role = ColorRole.entries[it]
            })
            val chosen = overrides[role]
            val swatches = listOf(0xFF6558BD, 0xFF126E92, 0xFF228064, 0xFFC54770, 0xFFB17620, 0xFF494954)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                swatches.forEach { value ->
                    val argb = value.toInt()
                    val hex = (argb and 0xFFFFFF).toString(16).uppercase().padStart(6, '0')
                    Box(Modifier.size(48.dp).selectable(chosen == argb, role = Role.RadioButton) { override(argb) }
                        .semantics { contentDescription = "Cor #$hex" }, contentAlignment = Alignment.Center) {
                        Surface(Modifier.size(32.dp), shape = CircleShape, color = Color(argb)) {
                            if (argb == chosen) Icon(Icons.Default.Check, null, tint = readableOn(Color(argb)))
                        }
                    }
                }
            }
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(chosen ?: seed, hsv)
            Text("Matiz de ${role.label.lowercase()}")
            Slider(value = hsv[0], onValueChange = {
                override(Color.hsv(it, hsv[1].coerceAtLeast(.40f), hsv[2].coerceAtLeast(.45f)).toArgb())
            }, valueRange = 0f..359f)
            TextButton(onClick = { override(null) }, enabled = chosen != null) { Text("Redefinir ${role.label.lowercase()}") }
            ContasAlfaTheme(!previewLight, seed, overrides) {
                val colors = MaterialTheme.colorScheme
                Surface(color = colors.background, shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(8.dp)) {
                        Surface(color = colors.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Entradas", color = roleColor(ColorRole.INCOME, colors.tertiary))
                                Text("Saídas", color = colors.error)
                                Text("Limite próximo", color = roleColor(ColorRole.WARNING, colors.error))
                                Text("Meta", color = roleColor(ColorRole.GOAL, colors.tertiary))
                                Text("Arco", color = roleColor(ColorRole.ARC, colors.primary))
                                Text("Ação principal", color = colors.primary)
                            }
                        }
                    }
                }
            }
        }
        TextButton(onClick = {
            mode = 1
            systemPreviewLight = deviceLight
            day = DefaultAccent
            night = DefaultAccent
            dayRoles = ""
            nightRoles = ""
        }) { Text("Restaurar aparência original") }
    }, confirmButton = {
        SheetButton(onClick = { apply(mode == 2, if (mode == 2) deviceLight else previewLight, day, night, SemanticColors(decodeRoles(dayRoles).orEmpty(), decodeRoles(nightRoles).orEmpty())) }) { Text("Aplicar aparência") }
    }, dismissButton = { TextButton(onClick = close) { Text("Cancelar") } })
}
