package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.contasalfa.app.ArcanumLineIcons
import br.com.contasalfa.data.LimitPresentation

@Composable
internal fun LimitPresentationEditor(
    name: String, initial: LimitPresentation?, close: () -> Unit, save: (LimitPresentation?) -> Unit,
) {
    var color by rememberSaveable(name) { mutableStateOf(initial?.color?.toString(16)?.padStart(6, '0').orEmpty()) }
    var threshold by rememberSaveable(name) { mutableStateOf(initial?.warningPercent?.toString().orEmpty()) }
    val hex = color.trim().removePrefix("#")
    val parsedColor = hex.takeIf { it.matches(Regex("[0-9a-fA-F]{6}")) }?.toIntOrNull(16)
    val percent = threshold.trim().toIntOrNull()?.takeIf { it in 1..100 }
    val valid = (hex.isBlank() || parsedColor != null) && (threshold.isBlank() || percent != null)
    ArcanumSheet(
        onDismissRequest = close,
        title = { Text("Cor e aviso · $name") },
        text = {
            val colors = MaterialTheme.colorScheme
            val swatch = parsedColor?.let { Color(it or 0xff000000.toInt()) } ?: colors.primary
            FormLabel("Cor da categoria", ArcanumLineIcons.Sliders)
            OutlinedTextField(color, { color = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Cor hexadecimal (opcional)") },
                leadingIcon = {
                    Surface(Modifier.size(26.dp), shape = MaterialTheme.shapes.small,
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outline), color = swatch) {}
                }, placeholder = { Text("#9050DD") }, isError = hex.isNotBlank() && parsedColor == null)
            if (hex.isNotBlank() && parsedColor == null) ReadingNote("Use seis dígitos de 0 a 9 ou A a F.", warning = true)
            else if (color.isNotBlank()) ContextAction(onClick = { color = "" }) { Text("Usar cor padrão") }
            HorizontalDivider()
            FormLabel("Aviso de utilização", ArcanumLineIcons.Gauge)
            OutlinedTextField(threshold, { threshold = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Aviso de utilização (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = threshold.isNotBlank() && percent == null)
            if (threshold.isNotBlank() && percent == null) ReadingNote("Escolha um percentual de 1 a 100.", warning = true)
            if (percent != null) {
                Text("Avisar a partir de $percent%", style = MaterialTheme.typography.labelLarge)
                LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = br.com.contasalfa.app.readableRoleColor(swatch, colors.surface))
            }
            AlfaSegments(listOf("75%", "90%", "100%"), listOf(75, 90, 100).indexOf(percent ?: -1)) {
                threshold = listOf("75", "90", "100")[it]
            }
            if (threshold.isNotBlank()) ContextAction(onClick = { threshold = "" }) { Text("Desativar aviso") }
            ReadingNote("Deixe em branco para usar a cor padrão ou desativar o aviso. Notificações exigem permissão no Android.")
        },
        confirmButton = {
            SheetButton(enabled = valid, onClick = {
                save(if (parsedColor == null && percent == null) null else LimitPresentation(parsedColor, percent))
            }) { Text("Salvar") }
        },
        dismissButton = { ContextAction(onClick = close) { Text("Cancelar") } },
    )
}
