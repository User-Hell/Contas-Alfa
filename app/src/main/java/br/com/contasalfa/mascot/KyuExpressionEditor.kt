package br.com.contasalfa.mascot

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import br.com.contasalfa.feature.AlfaSegments
import br.com.contasalfa.feature.FinanceCard
import br.com.contasalfa.feature.FinanceScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun KyuExpressionEditor(expression: MascotExpression, initial: KyuPhrases,
    back: () -> Unit, save: (KyuPhrases) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lines by rememberSaveable(expression) { mutableStateOf(ArrayList(initial.lines)) }
    var fixed by rememberSaveable(expression) { mutableIntStateOf(initial.fixed) }
    var mode by rememberSaveable(expression) { mutableStateOf(initial.mode) }
    var newLine by rememberSaveable(expression) { mutableStateOf("") }
    var preview by rememberSaveable(expression) { mutableIntStateOf(initial.fixed) }
    var revision by remember { mutableIntStateOf(0) }
    var importing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            importing = true
            try {
                importMascotMedia(context, expression, uri)
                revision++
                error = null
            } catch (failure: CancellationException) { throw failure }
            catch (_: Exception) { error = "Escolha uma imagem válida de até 12 MB e 4.096 pixels por lado." }
            finally { importing = false }
        }
    }
    FinanceScreen(title = mascotLabel(expression)) {
        TextButton(onClick = back) { Text("‹ Voltar") }
        FinanceCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                key(revision) { MascotAvatar(MascotPresentation(expression, ""), Modifier.size(72.dp)) }
                Text(lines.getOrNull(preview) ?: "Usar comentário original", Modifier.weight(1f))
            }
            if (lines.size > 1) TextButton(onClick = { preview = (preview + 1) % lines.size }) { Text("Testar outra frase") }
            TextButton(enabled = !importing, onClick = { picker.launch(arrayOf("image/*")) }) { Text("Trocar imagem ou GIF") }
            if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
        }
        FinanceCard {
            Text("Frases da expressão", style = MaterialTheme.typography.titleMedium)
            AlfaSegments(PhraseMode.entries.map { it.label }, mode.ordinal) { mode = PhraseMode.entries[it] }
            lines.forEachIndexed { index, line ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (mode == PhraseMode.FIXED) RadioButton(selected = fixed == index,
                        onClick = { fixed = index; preview = index })
                    OutlinedTextField(line, { value ->
                        lines = ArrayList(lines).apply { set(index, value) }
                    }, Modifier.weight(1f), label = { Text("Frase ${index + 1}") })
                    TextButton(onClick = {
                        lines = ArrayList(lines).apply { removeAt(index) }
                        fixed = (if (index < fixed) fixed - 1 else fixed).coerceIn(0, lines.lastIndex.coerceAtLeast(0))
                        preview = fixed
                    }) { Text("Remover") }
                }
            }
            OutlinedTextField(newLine, { newLine = it }, Modifier.fillMaxWidth(), label = { Text("Nova frase") })
            TextButton(enabled = newLine.isNotBlank(), onClick = {
                lines = ArrayList(lines).apply { add(newLine.trim()) }
                newLine = ""
            }) { Text("Adicionar frase") }
            if (lines.isEmpty()) Text("O Kyu usa o comentário original desta expressão.")
        }
        Button(enabled = lines.all { it.isNotBlank() } && newLine.isBlank(), onClick = {
            save(KyuPhrases(mode, lines.map(String::trim), fixed))
            back()
        }) { Text("Salvar frases") }
    }
}
