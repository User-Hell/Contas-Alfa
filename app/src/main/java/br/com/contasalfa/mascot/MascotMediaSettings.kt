package br.com.contasalfa.mascot

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun MascotMediaSettings() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by rememberSaveable { mutableStateOf<MascotExpression?>(null) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val expression = pending
        if (uri == null || expression == null) {
            pending = null
        } else {
            scope.launch {
                try {
                    importMascotMedia(context, expression, uri)
                    message = "Imagem atualizada."
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    message = "Use uma imagem válida de até 12 MB e 4.096 pixels por lado."
                } finally {
                    pending = null
                }
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Artes do Gojo", style = MaterialTheme.typography.titleMedium)
        Text("Escolha uma foto ou GIF para cada expressão.", style = MaterialTheme.typography.bodySmall)
        MascotExpression.entries.forEach { expression ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(mascotLabel(expression), modifier = Modifier.weight(1f))
                if (mascotMedia(context, expression).exists()) {
                    TextButton(enabled = pending == null, onClick = {
                        if (mascotMedia(context, expression).delete()) message = "Arte original restaurada."
                    }) { Text("Restaurar") }
                }
                TextButton(enabled = pending == null, onClick = {
                    pending = expression
                    picker.launch(arrayOf("image/*"))
                }) { Text("Trocar") }
            }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}
