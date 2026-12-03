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
internal fun KyuExpressionEditor(expression: MascotExpression, initial: KyuPhrases, initialMedia: KyuMediaOptions, reducedMotion: Boolean,
    back: () -> Unit, save: (KyuPhrases, KyuMediaOptions) -> Unit) {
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
    var mediaDraft by rememberSaveable(expression) { mutableStateOf(initialMedia.encode()) }
    val media = decodeKyuMedia(mediaDraft) ?: initialMedia
    var slot by rememberSaveable(expression) { mutableIntStateOf(initialMedia.fixedSlot) }
    var pendingSlot by rememberSaveable(expression) { mutableIntStateOf(0) }
    var removing by rememberSaveable { mutableStateOf(false) }
    val slots = remember(revision, expression, context) { availableMascotSlots(context, expression) }
    val currentCrop = media.crops[slot] ?: AvatarCrop()
    fun crop(value: AvatarCrop) {
        mediaDraft = media.copy(crops = media.crops + (slot to value)).encode()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            importing = true
            try {
                importMascotMedia(context, expression, uri, pendingSlot)
                slot = pendingSlot
                revision++
                error = null
            } catch (failure: CancellationException) { throw failure }
            catch (_: Exception) { error = "Não foi possível importar. Use uma imagem válida de até 12 MB e 4.096 px. A biblioteca comporta 60 MB." }
            finally { importing = false }
        }
    }
    FinanceScreen(title = mascotLabel(expression)) {
        TextButton(onClick = back) { Text("‹ Voltar") }
        FinanceCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                key(revision) {
                    MascotAvatar(MascotPresentation(expression, ""), Modifier.size(88.dp),
                        style = AvatarStyle(slot, currentCrop, reducedMotion))
                }
                Text(lines.getOrNull(preview) ?: "Usar comentário original", Modifier.weight(1f))
            }
            if (lines.size > 1) TextButton(onClick = { preview = (preview + 1) % lines.size }) { Text("Testar outra frase") }

            if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
        }
        FinanceCard {
            Text("Imagens e GIFs", style = MaterialTheme.typography.titleMedium)
            AlfaSegments(PhraseMode.entries.map { it.label }, media.mode.ordinal) {
                mediaDraft = media.copy(mode = PhraseMode.entries[it]).encode()
            }
            if (media.mode == PhraseMode.FIXED) FilterChip(media.fixedSlot == -1, {
                mediaDraft = media.copy(fixedSlot = -1).encode()
                slot = -1
            }, { Text("Arte original") })
            slots.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { imageSlot ->
                        FilterChip(imageSlot == slot, {
                            slot = imageSlot
                            if (media.mode == PhraseMode.FIXED) mediaDraft = media.copy(fixedSlot = slot).encode()
                        }, {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                key(revision, imageSlot) {
                                    MascotAvatar(MascotPresentation(expression, ""), Modifier.size(44.dp),
                                        style = AvatarStyle(imageSlot, media.crops[imageSlot] ?: AvatarCrop(), true))
                                }
                                Text("Mídia ${imageSlot + 1}")
                            }
                        })
                    }
                }
            }
            val free = (0 until KYU_MEDIA_SLOTS).firstOrNull { it !in slots }
            if (free != null) TextButton(enabled = !importing, onClick = {
                pendingSlot = free
                picker.launch(arrayOf("image/*"))
            }) { Text("Importar imagem ou GIF") }
            if (slot in slots) {
                if (media.mode == PhraseMode.FIXED) TextButton(onClick = {
                    mediaDraft = media.copy(fixedSlot = slot).encode()
                }, enabled = media.fixedSlot != slot) { Text("Usar como imagem fixa") }
                Text("Enquadramento horizontal")
                Slider(currentCrop.horizontal.toFloat(), { crop(currentCrop.copy(horizontal = it.toInt())) },
                    valueRange = -100f..100f)
                Text("Enquadramento vertical")
                Slider(currentCrop.vertical.toFloat(), { crop(currentCrop.copy(vertical = it.toInt())) },
                    valueRange = -100f..100f)
                TextButton(onClick = { crop(AvatarCrop()) }) { Text("Centralizar") }
                TextButton(enabled = !importing, onClick = { removing = true }) { Text("Remover mídia") }
            }
        }
        if (removing) AlertDialog(onDismissRequest = { removing = false }, title = { Text("Remover mídia?") },
            confirmButton = { TextButton(onClick = {
                if (mascotMedia(context, expression, slot).delete()) {
                    mediaDraft = media.copy(crops = media.crops - slot).encode()
                    revision++
                    slot = availableMascotSlots(context, expression).firstOrNull() ?: -1
                } else error = "Não foi possível remover a mídia."
                removing = false
            }) { Text("Remover mídia") } },
            dismissButton = { TextButton(onClick = { removing = false }) { Text("Cancelar") } })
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
            save(KyuPhrases(mode, lines.map(String::trim), fixed), media)
            back()
        }) { Text("Salvar expressão") }
    }
}
