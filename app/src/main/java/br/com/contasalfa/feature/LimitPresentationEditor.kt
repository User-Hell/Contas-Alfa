package br.com.contasalfa.feature

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Cor e aviso · $name") },
        text = {
            Column {
                OutlinedTextField(color, { color = it }, singleLine = true, label = { Text("Cor hexadecimal (opcional)") },
                    placeholder = { Text("#9050DD") }, isError = hex.isNotBlank() && parsedColor == null)
                OutlinedTextField(threshold, { threshold = it }, singleLine = true,
                    label = { Text("Aviso de utilização (%)") }, isError = threshold.isNotBlank() && percent == null)
                Text("Deixe em branco para usar a cor padrão ou desativar o aviso. Notificações exigem permissão no Android.")
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                save(if (parsedColor == null && percent == null) null else LimitPresentation(parsedColor, percent))
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Cancelar") } },
    )
}
