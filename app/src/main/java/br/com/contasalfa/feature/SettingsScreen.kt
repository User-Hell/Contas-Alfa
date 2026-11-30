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
    applyAppearance: (Boolean, Boolean, Int, Int) -> Unit = { _, light, day, night ->
        onThemeChange(light)
        onAccentChange(if (light) day else night)
    },
    agendaList: Boolean = false,
    onAgendaList: (Boolean) -> Unit = {},
    dataSettings: @Composable () -> Unit = {},
) {
    FinanceScreen(title = "Ajustes") {
        FinanceCard {
            Text("Aparência", style = MaterialTheme.typography.titleMedium)
            var editing by rememberSaveable { mutableStateOf(false) }
            Text(if (followsSystem) "Seguir tema do sistema" else if (lightTheme) "Tema claro" else "Tema escuro")
            TextButton(onClick = { editing = true }) { Text("Editar aparência") }
            if (editing) AppearanceEditor(followsSystem, lightTheme, themeSeeds, { editing = false }) { system, light, day, night ->
                applyAppearance(system, light, day, night)
                editing = false
            }
        }
        navigationSettings()
        FinanceCard {
            Text("Agenda da Home", style = MaterialTheme.typography.titleMedium)
            AlfaSegments(listOf("Mensal", "Compromissos"), if (agendaList) 1 else 0) { onAgendaList(it == 1) }
        }
        FinanceCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Mascote", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Switch(checked = mascotEnabled, onCheckedChange = onMascotEnabled,
                    modifier = Modifier.semantics { contentDescription = "Mostrar mascote" })
            }
            MascotMediaSettings(expressionEditor)
        }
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
        dataSettings()
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

private val appColors = listOf(
    "Roxo" to DefaultAccent, "Azul" to 0xFF306DDE.toInt(), "Verde" to 0xFF258852.toInt(),
    "Laranja" to 0xFFEA731F.toInt(), "Rosa" to 0xFFE55998.toInt(), "Vermelho" to 0xFFD63443.toInt(),
    "Ciano" to 0xFF168EAA.toInt(), "Amarelo" to 0xFFF0CD37.toInt(),
)

@Composable
private fun ColorPicker(accent: Int, dark: Boolean, onAccentChange: (Int) -> Unit) {
    var customizing by rememberSaveable { mutableStateOf(false) }
    var hex by rememberSaveable { mutableStateOf("") }
    val custom = hex.removePrefix("#").takeIf { it.length == 6 }?.toIntOrNull(16)
        ?.or(0xFF000000.toInt())
    Text("Cor do app", style = MaterialTheme.typography.titleSmall)
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        appColors.forEach { (name, seed) ->
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .selectable(accent == seed, role = Role.RadioButton) { onAccentChange(seed) }
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Surface(Modifier.size(32.dp), shape = CircleShape, color = Color(seed)) {
                    Box(contentAlignment = Alignment.Center) {
                        if (seed == accent) Icon(Icons.Default.Check, null, Modifier.size(18.dp), tint = readableOn(Color(seed)))
                    }
                }
            }
        }
    }
    TextButton(onClick = {
        hex = (accent and 0xFFFFFF).toString(16).uppercase().padStart(6, '0')
        customizing = true
    }) { Text("Cor personalizada") }
    if (customizing) ArcanumSheet(
        onDismissRequest = { customizing = false },
        title = { Text("Cor personalizada") },
        text = {
            AlfaField(hex, { hex = it.filter { c -> c in "0123456789ABCDEFabcdef#" }.take(7) },
                label = { Text("Hexadecimal · #RRGGBB") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            ContasAlfaTheme(dark, custom ?: accent) {
                Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("Prévia", Modifier.weight(1f))
                        Surface(color = MaterialTheme.colorScheme.primary, shape = CircleShape) {
                            Text("Destaque", Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            SheetButton(onClick = { custom?.let(onAccentChange); customizing = false }, enabled = custom != null) {
                Text("Aplicar cor")
            }
        },
        dismissButton = { TextButton(onClick = { customizing = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun AppearanceEditor(system: Boolean, light: Boolean, seeds: Pair<Int, Int>, close: () -> Unit,
    apply: (Boolean, Boolean, Int, Int) -> Unit) {
    val deviceLight = !androidx.compose.foundation.isSystemInDarkTheme()
    var mode by rememberSaveable { mutableIntStateOf(if (system) 2 else if (light) 0 else 1) }
    var day by rememberSaveable { mutableIntStateOf(seeds.first) }
    var night by rememberSaveable { mutableIntStateOf(seeds.second) }
    var custom by rememberSaveable { mutableStateOf(false) }
    val previewLight = mode == 0 || (mode == 2 && deviceLight)
    val seed = if (previewLight) day else night
    fun choose(value: Int) { if (previewLight) day = value else night = value }
    val palettes = listOf("Original" to DefaultAccent, "Oceano" to 0xFF126E92.toInt(),
        "Ametista" to 0xFF9253AC.toInt(), "Floresta" to 0xFF228064.toInt(),
        "Grafite" to 0xFF626673.toInt(), "Âmbar" to 0xFFB17620.toInt())
    ArcanumSheet(onDismissRequest = close, title = { Text("Aparência") }, text = {
        AlfaSegments(listOf("Claro", "Escuro", "Sistema"), mode) { mode = it }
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
        if (custom) ColorPicker(seed, !previewLight, ::choose)
    }, confirmButton = {
        SheetButton(onClick = { apply(mode == 2, previewLight, day, night) }) { Text("Aplicar aparência") }
    }, dismissButton = { TextButton(onClick = close) { Text("Cancelar") } })
}
