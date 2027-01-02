package br.com.contasalfa.mascot

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import br.com.contasalfa.feature.ArcanumSheet
import br.com.contasalfa.feature.SheetButton
import br.com.contasalfa.feature.MovementPanel
import br.com.contasalfa.feature.AlfaSegments
import br.com.contasalfa.feature.ContextAction
import br.com.contasalfa.feature.FormLabel
import br.com.contasalfa.feature.MetricGroup
import br.com.contasalfa.feature.PanelTitle
import br.com.contasalfa.feature.ReadingNote
import br.com.contasalfa.feature.compactTextSpace
import br.com.contasalfa.app.ArcanumLineIcons
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import br.com.contasalfa.feature.FinanceCard
import br.com.contasalfa.feature.FinanceScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun KyuExpressionEditor(expression: MascotExpression, initial: KyuPhrases, initialMedia: KyuMediaOptions, reducedMotion: Boolean,
    back: () -> Unit, committed: suspend () -> String?, save: suspend (KyuPhrases, KyuMediaOptions, String) -> Unit,
    switchExpression: ((MascotExpression) -> Unit)? = null) {
    val context = LocalContext.current
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val draftId = rememberSaveable(expression) { java.util.UUID.randomUUID().toString() }
    val draftContext = remember(context, draftId) {
        object : android.content.ContextWrapper(context) {
            override fun getFilesDir(): java.io.File =
                java.io.File(context.cacheDir, "kyu-drafts/$draftId").apply { mkdirs() }
        }
    }
    var removed by rememberSaveable { mutableStateOf(ArrayList<Int>()) }
    var lines by rememberSaveable(expression) { mutableStateOf(ArrayList(initial.lines)) }
    var fixed by rememberSaveable(expression) { mutableIntStateOf(initial.fixed) }
    var mode by rememberSaveable(expression) { mutableStateOf(initial.mode) }
    var newLine by rememberSaveable(expression) { mutableStateOf("") }
    var expressionMenu by remember { mutableStateOf(false) }
    var editingLine by rememberSaveable(expression) { mutableStateOf<Int?>(null) }
    var originalLine by rememberSaveable(expression) { mutableStateOf("") }
    var pendingExpression by remember { mutableStateOf<MascotExpression?>(null) }
    var phraseQuery by rememberSaveable(expression) { mutableStateOf("") }
    var visiblePhrases by rememberSaveable(expression) { mutableIntStateOf(8) }
    var preview by rememberSaveable(expression) { mutableIntStateOf(initial.fixed) }
    var revision by remember { mutableIntStateOf(0) }
    var importing by remember { mutableStateOf(false) }
    var applying by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var mediaDraft by rememberSaveable(expression) { mutableStateOf(initialMedia.encode()) }
    val media = decodeKyuMedia(mediaDraft) ?: initialMedia
    var slot by rememberSaveable(expression) { mutableIntStateOf(initialMedia.fixedSlot) }
    var pendingSlot by rememberSaveable(expression) { mutableIntStateOf(0) }
    var removing by rememberSaveable { mutableStateOf(false) }
    val slots = remember(revision, expression, context) { (availableMascotSlots(context, expression) + availableMascotSlots(draftContext, expression))
            .distinct().sorted().filterNot { it in removed }
    }
    fun staged(slot: Int) = mascotMedia(draftContext, expression, slot).takeIf { slot >= 0 && it.isFile && slot !in removed }
    fun discard() {
        if (importing || applying) return
        draftContext.filesDir.deleteRecursively()
        back()
    }
    androidx.activity.compose.BackHandler { discard() }
    if (applying) {
        FinanceScreen(title = mascotLabel(expression)) { CircularProgressIndicator() }
        return
    }
    val currentCrop = media.crops[slot] ?: AvatarCrop()
    fun crop(value: AvatarCrop) {
        mediaDraft = media.copy(crops = media.crops + (slot to value)).encode()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !applying) scope.launch {
            importing = true
            try {
                importMascotMedia(draftContext, expression, uri, pendingSlot)
                if (pendingSlot in removed) mediaDraft = media.copy(crops = media.crops - pendingSlot,
                    fixedSlot = if (media.fixedSlot == pendingSlot) -1 else media.fixedSlot).encode()
                removed = ArrayList(removed.filterNot { it == pendingSlot })
                slot = pendingSlot
                revision++
                error = null
            } catch (failure: CancellationException) { throw failure }
            catch (_: Exception) { error = "Não foi possível importar. Use uma imagem válida de até 12 MB e 4.096 px. A biblioteca comporta 60 MB." }
            finally { importing = false }
        }
    }
    FinanceScreen(title = null) {
        br.com.contasalfa.feature.ArcanumInternalHeader("Expressão do Kyu", { if (!importing) discard() })
        FinanceCard {
            Text("Falas do Kyu", style = MaterialTheme.typography.titleMedium)
            Text("Expressão", style = MaterialTheme.typography.labelLarge)
            Box {
                KyuDropdownButton(mascotLabel(expression), switchExpression != null && !importing) { expressionMenu = true }
                DropdownMenu(expressionMenu, { expressionMenu = false }) {
                    MascotExpression.entries.forEach { candidate ->
                        DropdownMenuItem(text = { Text(mascotLabel(candidate)) }, onClick = {
                            expressionMenu = false
                            if (candidate != expression) {
                                val changed = lines != initial.lines || fixed != initial.fixed || mode != initial.mode ||
                                    newLine.isNotBlank() || media != initialMedia || revision > 0 || removed.isNotEmpty()
                                if (changed) pendingExpression = candidate
                                else switchExpression?.invoke(candidate)
                            }
                        })
                    }
                }
            }
            FormLabel("Modo de alternância de frases", ArcanumLineIcons.Repeat)
            AlfaSegments(PhraseMode.entries.map { it.label }, mode.ordinal) {
                mode = PhraseMode.entries[it]
            }
            FormLabel("Adicionar nova frase personalizada", ArcanumLineIcons.Edit)
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(newLine, { newLine = it }, Modifier.fillMaxWidth(),
                    label = { Text("Nova fala") },
                    placeholder = { Text("Ex.: Foco total nas metas!", style = MaterialTheme.typography.bodySmall) })
                if (newLine.isNotBlank()) Surface(shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MascotAvatar(MascotPresentation(expression, ""), Modifier.size(48.dp),
                            style = AvatarStyle(slot, currentCrop, reducedMotion), previewFile = staged(slot))
                        Text(newLine.trim(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Button(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = newLine.isNotBlank(), onClick = {
                    focus.clearFocus()
                    lines = ArrayList(lines).apply { add(newLine.trim()) }
                    preview = lines.lastIndex
                    newLine = ""
                    phraseQuery = ""
                    visiblePhrases = maxOf(visiblePhrases, lines.size)
                }) { Text("Adicionar") }
            }
        }
        FinanceCard {
            PanelTitle("Frases ativas", ArcanumLineIcons.List)
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Text(lines.getOrNull(preview) ?: "Usar comentário original",
                    Modifier.fillMaxWidth().padding(10.dp), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(4.dp))
            MetricGroup { slot ->
                FilledTonalButton(shape = MaterialTheme.shapes.medium, onClick = { preview = (preview + 1) % lines.size },
                    enabled = lines.size > 1, modifier = slot.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                    Text("Testar outra fala", style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(shape = MaterialTheme.shapes.medium, onClick = {
                    val existing = lines.toHashSet()
                    lines = ArrayList(lines + expression.defaultPhrases().lines.filterNot(existing::contains))
                }, modifier = slot.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                    Text("Adicionar do catálogo", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
            OutlinedTextField(phraseQuery, { phraseQuery = it; visiblePhrases = 8 },
                Modifier.fillMaxWidth(), label = { Text("Buscar fala") }, singleLine = true,
                trailingIcon = {
                    if (phraseQuery.isNotEmpty()) IconButton(onClick = { focus.clearFocus(); phraseQuery = ""; visiblePhrases = 8 }) {
                        Icon(androidx.compose.material.icons.Icons.Outlined.Close, "Limpar busca de falas")
                    }
                }, placeholder = { Text("Digite uma palavra") })
            val matches = lines.withIndex().filter { it.index == editingLine || it.value.contains(phraseQuery.trim(), ignoreCase = true) }
            Text("${matches.size} de ${lines.size} falas", style = MaterialTheme.typography.labelMedium)
            val page = matches.take(visiblePhrases)
            val active = matches.firstOrNull { it.index == editingLine }
            val visible = if (active != null && active !in page) listOf(active) + page else page
            visible.forEach { (index, line) ->
                HorizontalDivider()
                if (editingLine != index) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = editingLine == null) { focus.clearFocus(); originalLine = line; editingLine = index }
                        .padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(line.ifBlank { "Editar frase" }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Icon(ArcanumLineIcons.Edit, "Editar fala ${index + 1}", Modifier.size(18.dp))
                    }
                } else {
                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FormLabel("Fala ${index + 1}", ArcanumLineIcons.Edit)
                            OutlinedTextField(line, { value ->
                                lines = ArrayList(lines).apply { set(index, value) }
                            }, Modifier.fillMaxWidth(), textStyle = MaterialTheme.typography.bodyMedium,
                                label = { Text("Texto da fala") }, isError = line.isBlank(),
                                shape = MaterialTheme.shapes.medium)
                            if (line.isBlank()) ReadingNote("Escreva uma fala ou restaure o texto.", warning = true)
                            if (line != originalLine) ContextAction(modifier = Modifier.fillMaxWidth(), onClick = {
                                focus.clearFocus()
                                lines = ArrayList(lines).apply { set(index, originalLine) }
                            }) { Text("Restaurar texto") }
                            MetricGroup { width ->
                                FilledTonalButton(modifier = width.heightIn(min = 48.dp),
                                    onClick = { preview = index }, enabled = line.isNotBlank()) { Text("Testar") }
                                val pinned = mode == PhraseMode.FIXED && fixed == index
                                FilledTonalButton(modifier = width.heightIn(min = 48.dp),
                                    onClick = { mode = PhraseMode.FIXED; fixed = index; preview = index },
                                    enabled = line.isNotBlank() && !pinned) { Text(if (pinned) "Fixada" else "Fixar") }
                            }
                            if (preview == index && line.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MascotAvatar(MascotPresentation(expression, ""), Modifier.size(44.dp),
                                        style = AvatarStyle(slot, currentCrop, reducedMotion), previewFile = staged(slot))
                                    Text(line.trim(), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            SheetButton(onClick = { focus.clearFocus(); editingLine = null }, enabled = line.isNotBlank()) { Text("Concluir edição") }
                            OutlinedButton(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), onClick = {
                                lines = ArrayList(lines).apply { removeAt(index) }
                                fixed = (if (index < fixed) fixed - 1 else fixed).coerceIn(0, lines.lastIndex.coerceAtLeast(0))
                                preview = fixed
                                editingLine = null
                            }) { Text("Remover", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
            if (matches.size > visiblePhrases) {
                ContextAction(onClick = { visiblePhrases += 8 }) { Text("Mostrar mais falas") }
            }
            if (matches.isEmpty() && phraseQuery.isNotBlank()) {
                ReadingNote("Nenhuma fala encontrada.")
                ContextAction(modifier = Modifier.fillMaxWidth(), onClick = { focus.clearFocus(); phraseQuery = "" }) { Text("Exibir todas as falas") }
            }
            if (lines.isEmpty()) ReadingNote("O Kyu usa o comentário original desta expressão.")
        }
        pendingExpression?.let { next ->
            ArcanumSheet(onDismissRequest = { pendingExpression = null },
                title = { Text("Trocar de expressão?") },
                text = {
                    MovementPanel("Expressão do Kyu", ArcanumLineIcons.Swap,
                        listOf("Atual" to mascotLabel(expression)), "Destino" to mascotLabel(next))
                    ReadingNote("As alterações ainda não salvas serão descartadas.", warning = true)
                },
                confirmButton = { SheetButton(destructive = true, onClick = {
                    draftContext.filesDir.deleteRecursively()
                    pendingExpression = null
                    switchExpression?.invoke(next)
                }) { Text("Descartar e trocar") } },
                dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth(), onClick = { pendingExpression = null }) { Text("Cancelar") } })
        }
        FinanceCard {
            PanelTitle("Imagens e GIFs", ArcanumLineIcons.Mark)
            key(revision) {
                MascotAvatar(MascotPresentation(expression, ""), Modifier.size(88.dp),
                    style = AvatarStyle(slot, currentCrop, reducedMotion), previewFile = staged(slot))
            }
            AlfaSegments(PhraseMode.entries.map { it.label }, media.mode.ordinal) {
                mediaDraft = media.copy(mode = PhraseMode.entries[it]).encode()
            }
            if (media.mode == PhraseMode.FIXED) FilterChip(media.fixedSlot !in slots, {
                mediaDraft = media.copy(fixedSlot = -1).encode()
                slot = -1
            }, { Text("Arte original") })
            slots.chunked(if (compactTextSpace()) 2 else 3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { imageSlot ->
                        FilterChip(imageSlot == slot, {
                            slot = imageSlot
                            if (media.mode == PhraseMode.FIXED) mediaDraft = media.copy(fixedSlot = slot).encode()
                        }, {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                key(revision, imageSlot) {
                                    MascotAvatar(MascotPresentation(expression, ""), Modifier.size(44.dp),
                                        style = AvatarStyle(imageSlot, media.crops[imageSlot] ?: AvatarCrop(), true), previewFile = staged(imageSlot))
                                }
                                Text("Mídia ${imageSlot + 1}")
                            }
                        })
                    }
                }
            }
            val free = (0 until KYU_MEDIA_SLOTS).firstOrNull { it !in slots }
            if (free != null) ContextAction(enabled = !importing, onClick = {
                pendingSlot = free
                picker.launch(arrayOf("image/*"))
            }) { Text("Importar imagem ou GIF") }
            if (slot in slots) {
                if (media.mode == PhraseMode.FIXED) ContextAction(onClick = {
                    mediaDraft = media.copy(fixedSlot = slot).encode()
                }, enabled = media.fixedSlot != slot) { Text("Usar como imagem fixa") }
                ContextAction(enabled = !importing, onClick = {
                    pendingSlot = slot
                    picker.launch(arrayOf("image/*"))
                }) { Text("Substituir mídia") }
                FormLabel("Enquadramento horizontal", ArcanumLineIcons.Sliders)
                Slider(currentCrop.horizontal.toFloat(), { crop(currentCrop.copy(horizontal = it.toInt())) },
                    modifier = Modifier.semantics { contentDescription = "Enquadramento horizontal" },
                    valueRange = -100f..100f)
                FormLabel("Enquadramento vertical", ArcanumLineIcons.Sliders)
                Slider(currentCrop.vertical.toFloat(), { crop(currentCrop.copy(vertical = it.toInt())) },
                    modifier = Modifier.semantics { contentDescription = "Enquadramento vertical" },
                    valueRange = -100f..100f)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MascotAvatar(MascotPresentation(expression, ""), Modifier.size(60.dp),
                        style = AvatarStyle(slot, currentCrop, reducedMotion), previewFile = staged(slot))
                    Column(Modifier.weight(1f)) {
                        Text("Horizontal · ${currentCrop.horizontal}", style = MaterialTheme.typography.labelMedium)
                        Text("Vertical · ${currentCrop.vertical}", style = MaterialTheme.typography.labelMedium)
                    }
                }
                ContextAction(modifier = Modifier.fillMaxWidth(), onClick = { crop(AvatarCrop()) }) { Text("Centralizar") }
                ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !importing, onClick = { removing = true }) { Text("Remover mídia") }
            }
        }
        if (removing) ArcanumSheet(onDismissRequest = { removing = false }, title = { Text("Remover mídia?") },
            text = {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MascotAvatar(MascotPresentation(expression, ""), Modifier.size(72.dp),
                        style = AvatarStyle(slot, currentCrop, reducedMotion), previewFile = staged(slot))
                    Text(mascotLabel(expression), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                }
                ReadingNote("A remoção será aplicada ao salvar a expressão.")
            },
            confirmButton = { SheetButton(destructive = true, onClick = {
                removed = ArrayList(removed + slot)
                revision++
                slot = -1
                removing = false
            }) { Text("Confirmar remoção") } },
            dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth(), onClick = { removing = false }) { Text("Cancelar") } })
        if (removed.isNotEmpty()) FinanceCard {
            FormLabel("Remoções pendentes", ArcanumLineIcons.Mark)
            removed.forEach { index ->
                ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !importing, onClick = {
                    removed = ArrayList(removed.filterNot { it == index })
                    slot = index
                    revision++
                }) { Text("Recuperar mídia ${index + 1}") }
            }
        }
        if (newLine.isNotBlank()) ReadingNote("Toque em Adicionar ou limpe o campo Nova fala antes de salvar.")
        Button(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !importing && lines.all { it.isNotBlank() } && newLine.isBlank(), onClick = {
            val phrases = KyuPhrases(mode, lines.map(String::trim), fixed)
            val removedSlots = removed.toSet()
            val options = media.copy(crops = media.crops - removedSlots,
                fixedSlot = if (media.fixedSlot in removedSlots) -1 else media.fixedSlot)
            applying = true
            scope.launch {
                try {
                    applyMascotDraft(context, draftContext, expression, removedSlots, committed) { commit ->
                        save(phrases, options, commit)
                    }
                    draftContext.filesDir.deleteRecursively()
                    back()
                } catch (failure: CancellationException) {
                    throw failure
                } catch (_: Exception) {
                    error = "Não foi possível salvar a expressão."
                } finally {
                    applying = false
                }
            }
        }) { Text("Salvar expressão") }
    }
}


@Composable
private fun KyuDropdownButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth(), 
        shape = MaterialTheme.shapes.medium) {
        Text(label, Modifier.weight(1f))
        Text("⌄")
    }
}
