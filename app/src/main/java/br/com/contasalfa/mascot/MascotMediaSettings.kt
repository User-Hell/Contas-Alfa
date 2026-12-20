package br.com.contasalfa.mascot

import androidx.compose.foundation.layout.padding
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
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
internal fun MascotMediaSettings(editExpression: ((MascotExpression) -> Unit)? = null, active: MascotExpression? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var revision by rememberSaveable { mutableStateOf(0) }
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
                    revision++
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
        if (active == null) Text("Expressões do Kyu", style = MaterialTheme.typography.titleMedium)
        MascotExpression.entries.forEachIndexed { index, expression ->
            if (index > 0) androidx.compose.material3.HorizontalDivider()
            Row(Modifier.fillMaxWidth().clickable(enabled = pending == null) {
                if (editExpression != null) editExpression(expression) else {
                    pending = expression
                    picker.launch(arrayOf("image/*"))
                }
            }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                androidx.compose.runtime.key(revision) {
                    MascotAvatar(MascotPresentation(expression, ""), Modifier.size(36.dp))
                }
                Column(Modifier.weight(1f).padding(vertical = 9.dp)) {
                    Text(mascotLabel(expression), style = MaterialTheme.typography.titleSmall)
                    Text(when (expression) {
                        MascotExpression.CONFIDENT -> "Ritmo saudável e caixa positivo"
                        MascotExpression.SIX_EYES -> "Superávit a partir de 55% da renda"
                        MascotExpression.SERIOUS -> "Margem abaixo de 25% da renda"
                        MascotExpression.HURT -> "Algum limite de categoria excedido"
                        MascotExpression.DISAPPOINTED -> "Saldo realizado negativo"
                    }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (expression == active) Text("Ativa", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                androidx.compose.material3.Icon(br.com.contasalfa.app.ArcanumLineIcons.ChevronRight, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (editExpression == null) MascotExpression.entries.filter { mascotMedia(context, it).exists() }.forEach { expression ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(mascotLabel(expression), modifier = Modifier.weight(1f))
                if (mascotMedia(context, expression).exists()) {
                    TextButton(enabled = pending == null, onClick = {
                        scope.launch {
                            try {
                                if (removeMascotMedia(context, expression)) { revision++; message = "Arte original restaurada." }
                            } catch (failure: CancellationException) { throw failure }
                            catch (_: Exception) { message = "Não foi possível restaurar a arte." }
                        }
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
