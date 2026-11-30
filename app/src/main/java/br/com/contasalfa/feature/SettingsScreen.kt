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
    agendaList: Boolean = false,
    onAgendaList: (Boolean) -> Unit = {},
    dataSettings: @Composable () -> Unit = {},
) {
    FinanceScreen(title = "Ajustes") {
        FinanceCard {
            Text("Aparência", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Tema claro", Modifier.weight(1f))
                Switch(checked = lightTheme, onCheckedChange = onThemeChange)
            }
            ColorPicker(accent, !lightTheme, onAccentChange)
        }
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
            MascotMediaSettings()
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
