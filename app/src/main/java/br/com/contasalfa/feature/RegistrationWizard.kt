package br.com.contasalfa.feature

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import br.com.contasalfa.app.readableRoleColor
import br.com.contasalfa.app.readableOn
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.com.contasalfa.app.ArcanumLineIcons
import br.com.contasalfa.finance.formatMoney
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal enum class RegistrationInput { Text, Choice, Money, Day, Quantity }

internal data class RegistrationChoice(val value: String, val label: String, val icon: ImageVector? = null, val tint: Color? = null, val level: Int? = null, val detail: String? = null, val symbol: String? = null)

internal data class RegistrationStep(
    val label: String,
    val question: String,
    val input: RegistrationInput = RegistrationInput.Text,
    val hint: String? = null,
    val optional: Boolean = false,
    val options: List<RegistrationChoice> = emptyList(),
    val contextualOptions: ((List<String>) -> List<RegistrationChoice>)? = null,
    val range: IntRange = 0..100,
    val iconGrid: Boolean = false,
    val swatches: Boolean = false,
    val suffix: String = "",
    val length: Int = 80,
    val validate: (String) -> Boolean = { it.isNotBlank() },
    val visible: (List<String>) -> Boolean = { true },
    val allowCustomText: Boolean = false,
    val displayValue: ((String) -> String)? = null,
    val autoAdvance: Boolean = true,
    val editingChoice: Boolean = false,
    val cancelChoice: () -> Unit = {},
    val choiceAction: (@Composable ((String) -> Unit) -> Unit)? = null,
    val canAdvance: Boolean = true,
    val shortChoices: Boolean = false,
    val invalidMessage: String? = null,
    val showInvalidWhileTyping: Boolean = false,
    val daySummary: ((List<String>) -> Pair<String, String>)? = null,
    val placeholder: String? = null,
    val textLines: Int = 1,
    val keyboard: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
    val customContent: (@Composable (String, (String) -> Unit) -> Unit)? = null,
) {
    fun answered(value: String) = when (input) {
        RegistrationInput.Money -> (value.toLongOrNull() ?: 0L) > 0
        RegistrationInput.Day, RegistrationInput.Quantity -> value.toIntOrNull()?.let { it in range } == true
        RegistrationInput.Choice -> options.any { it.value == value } || (allowCustomText && value.isNotBlank())
        RegistrationInput.Text -> validate(value)
    }

    fun display(value: String): String = displayValue?.invoke(value) ?: when (input) {
        RegistrationInput.Money -> value.toLongOrNull()?.let(::formatMoney).orEmpty()
        RegistrationInput.Choice -> options.firstOrNull { it.value == value }?.label ?: if (allowCustomText) value.trim() else ""
        else -> value.trim().let { if (it.isEmpty()) it else it + suffix }
    }
}

private val WizardBackground: Color
    @Composable get() = MaterialTheme.colorScheme.background
private val WizardSurface: Color
    @Composable get() = MaterialTheme.colorScheme.surface
private val WizardField: Color
    @Composable get() = MaterialTheme.colorScheme.surfaceVariant
private val WizardText: Color
    @Composable get() = MaterialTheme.colorScheme.onBackground
private val WizardMuted: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val RegistrationBlue = Color(0xFFAABEFF)
internal val RegistrationGreen = Color(0xFF79C9AD)
internal val RegistrationPink = Color(0xFFE7B0D5)
internal val RegistrationYellow = Color(0xFFE9C77D)

@Composable
internal fun RegistrationWizard(
    title: String,
    steps: List<RegistrationStep>,
    busy: Boolean,
    error: String?,
    close: () -> Unit,
    save: (List<String>, () -> Unit) -> Unit,
    undo: ((() -> Unit) -> Unit)? = null,
    initial: List<String> = List(steps.size) { "" },
    tint: (List<String>) -> Color = { RegistrationBlue },
    impact: (List<String>) -> String? = { null },
    reviewPanel: (@Composable (List<String>) -> Unit)? = null,
    receiptPanel: (@Composable (List<String>) -> Unit)? = null,
    blockingReason: (Int?, List<String>) -> String? = { _, _ -> null },
    saveLabel: String = "Salvar",
    alternative: Pair<String, () -> Unit>? = null,
    onAlternativeDraft: (List<String>) -> Unit = {},
    choiceDelayMillis: Long = 230L,
    preview: @Composable (Int, List<String>) -> Unit = { _, _ -> },
) {
    var values by rememberSaveable { mutableStateOf(ArrayList(initial)) }
    val visible = steps.indices.filter { steps[it].visible(values) }
    var current by rememberSaveable { mutableIntStateOf(visible.first()) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var saved by rememberSaveable { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val accent = readableRoleColor(tint(values), WizardBackground)
    val focus = LocalFocusManager.current
    fun resolved(index: Int) = steps[index].let { candidate ->
        candidate.contextualOptions?.let { candidate.copy(options = it(values)) } ?: candidate
    }
    val step = current.takeIf { it in steps.indices }?.let(::resolved)
    val restriction = if (saved) null else blockingReason(current.takeIf { step != null }, values)
    fun set(index: Int, value: String) {
        values = ArrayList(values).apply { this[index] = value }
    }
    fun next(from: Int) {
        val shown = steps.indices.filter { steps[it].visible(values) }
        val missing = shown.firstOrNull { !steps[it].optional && !resolved(it).answered(values[it]) }
        current = if (editing) missing ?: steps.size else shown.firstOrNull { it > from } ?: steps.size
        if (current == steps.size) editing = false
    }
    fun back() {
        if (busy) return
        pending?.cancel()
        if (step?.editingChoice == true) {
            step.cancelChoice()
            return
        }
        val previous = visible.lastOrNull { it < current }
        when {
            saved -> close()
            editing -> { current = steps.size; editing = false }
            previous == null -> close()
            else -> current = previous
        }
    }
    Dialog(onDismissRequest = ::back, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Surface(Modifier.fillMaxSize().testTag("registration-form"), color = WizardBackground, contentColor = WizardText) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                LocalDemoExit.current?.let { DemoBanner(it, statusInset = false) }
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    val first = current == visible.first() && !editing || saved
                    IconButton(onClick = ::back, enabled = !busy) {
                        Icon(if (first) ArcanumLineIcons.Close else ArcanumLineIcons.Back, if (first) "Fechar" else "Voltar")
                    }
                    val position = (visible.indexOf(current) + 1).takeIf { it > 0 } ?: visible.size
                    Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,color=WizardText)
                    if(!saved) Text("$position de ${visible.size}", Modifier.background(WizardField,MaterialTheme.shapes.small).padding(horizontal=12.dp,vertical=7.dp),color=WizardMuted,style=MaterialTheme.typography.labelMedium)
                }
                if (!saved) {
                    val position = visible.indexOf(current).takeIf { it >= 0 } ?: visible.size
                    Row(Modifier.padding(horizontal = 22.dp).fillMaxWidth().semantics {
                        progressBarRangeInfo = ProgressBarRangeInfo(position.toFloat(), 0f..visible.size.toFloat())
                    }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        visible.forEachIndexed { index, _ ->
                            val fill = when {
                                index == position -> accent
                                index < position -> accent.copy(alpha = .55f)
                                else -> WizardField
                            }
                            Box(Modifier.weight(if (position == index) 1.6f else 1f).height(5.dp)
                                .background(fill, RoundedCornerShape(4.dp)))
                        }
                    }
                }
                key(current, saved, step?.editingChoice) {
                    Column(Modifier.weight(1f,fill=false).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 10.dp)) {
                        when {
                            saved -> {
                                val animated = ValueAnimator.areAnimatorsEnabled()
                                val scale = remember { Animatable(if (animated) .3f else 1f) }
                                LaunchedEffect(animated) {
                                    if (animated) scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                                    else scale.snapTo(1f)
                                }
                                Row(Modifier.fillMaxWidth().padding(bottom = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
                                    Box(Modifier.size(36.dp).scale(scale.value)
                                        .background(accent, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                                        Icon(ArcanumLineIcons.Check, null, Modifier.size(20.dp), tint = readableOn(accent))
                                    }
                                    Text("Salvo!", Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                        style = MaterialTheme.typography.titleMedium)
                                }
                                val receipt = visible.filter { steps[it].label == "Nome" || steps[it].input == RegistrationInput.Money }
                                    .map { resolved(it).display(values[it]) }.filter { it.isNotBlank() }
                                if (receiptPanel != null) receiptPanel(values) else if (receipt.isNotEmpty()) {
                                    Column(Modifier.fillMaxWidth().padding(top = 12.dp).background(WizardSurface, RoundedCornerShape(16.dp))
                                        .padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        receipt.forEach { Text(it, style = MaterialTheme.typography.titleSmall, color = WizardText, textAlign = TextAlign.Center) }
                                    }
                                }
                            }
                            step == null -> {
                                Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    val amountIndex = visible.firstOrNull { steps[it].input == RegistrationInput.Money && values[it].isNotBlank() }
                                    val name = visible.firstOrNull { steps[it].label == "Nome" }
                                        ?.let { resolved(it).display(values[it]) }?.takeIf { it.isNotBlank() }
                                    StatusMark("Revisar antes de salvar", accent)
                                    Spacer(Modifier.height(10.dp))
                                    if (reviewPanel != null) reviewPanel(values) else if (amountIndex == null && name != null) {
                                        Text(name, fontSize = 19.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
                                    }
                                    if (reviewPanel == null) amountIndex?.let { i ->
                                        Text(resolved(i).display(values[i]), color = accent, style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"))
                                    }
                                    impact(values)?.let { message ->
                                        Surface(Modifier.fillMaxWidth().padding(top = 10.dp),
                                            shape = RoundedCornerShape(12.dp), color = WizardSurface) {
                                            Text(message, Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                color = WizardText, fontSize = 13.sp, textAlign = TextAlign.Center)
                                        }
                                    }
                                }
                                Column(Modifier.padding(top = 18.dp).clip(RoundedCornerShape(18.dp)).background(WizardSurface)) {
                                    visible.forEachIndexed { row, i ->
                                        if (row > 0) HorizontalDivider(color = WizardField)
                                        Surface(onClick = { current = i; editing = true }, enabled = !busy, color = Color.Transparent) {
                                            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Text(steps[i].label, color = WizardMuted, style = MaterialTheme.typography.labelMedium)
                                                    Text(resolved(i).display(values[i]).ifBlank { "—" },
                                                        color = WizardText, style = MaterialTheme.typography.titleSmall)
                                                }
                                                Icon(ArcanumLineIcons.Edit, "Editar ${steps[i].label}",
                                                    Modifier.size(18.dp), tint = accent)
                                            }
                                        }
                                    }
                                }
                            }
                            else -> {
                                val index = current
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    val symbol = when (step.input) {
                                        RegistrationInput.Money -> ArcanumLineIcons.Cash
                                        RegistrationInput.Quantity -> ArcanumLineIcons.Sliders
                                        RegistrationInput.Day -> ArcanumLineIcons.Calendar
                                        RegistrationInput.Choice -> ArcanumLineIcons.List
                                        RegistrationInput.Text -> ArcanumLineIcons.Edit
                                    }
                                    Box(Modifier.size(36.dp).background(accent.copy(alpha = .10f), RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center) {
                                        Icon(symbol, null, Modifier.size(20.dp), tint = accent)
                                    }
                                    Text(step.question, Modifier.weight(1f).semantics { heading() },
                                        style = MaterialTheme.typography.titleMedium, color = WizardText)
                                }
                                step.hint?.let { Text(it, Modifier.padding(top = 8.dp), color = WizardMuted, style = MaterialTheme.typography.bodySmall) }
                                if (step.allowCustomText) {
                                    androidx.compose.material3.OutlinedTextField(values[index], { value ->
                                        pending?.cancel()
                                        set(index, value.take(step.length))
                                    }, label = { Text("Digitar categoria") },
                                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                                        enabled = !busy, singleLine = true,
                                        trailingIcon = if (values[index].isEmpty()) null else {{
                                            androidx.compose.material3.IconButton(onClick = {
                                                pending?.cancel()
                                                set(index, "")
                                            }, enabled = !busy) {
                                                Icon(ArcanumLineIcons.Close, "Limpar categoria")
                                            }
                                        }})
                                    if (step.options.isNotEmpty()) Text("Categorias disponíveis",
                                        Modifier.padding(top = 14.dp), style = MaterialTheme.typography.labelMedium,
                                        color = WizardMuted)
                                }
                                if (step.swatches) preview(index, values)
                                when (step.input) {
                                    RegistrationInput.Text -> if (step.customContent != null) {
                                        step.customContent.invoke(values[index]) { set(index, it) }
                                    } else {
                                        var focused by remember(index) { mutableStateOf(false) }
                                        val multi = step.textLines > 1
                                        BasicTextField(values[index], { set(index, it.take(step.length)) },
                                            singleLine = !multi, maxLines = step.textLines,
                                            enabled = !busy,
                                            keyboardOptions = KeyboardOptions(keyboardType = step.keyboard,
                                                imeAction = if (multi) ImeAction.Default else ImeAction.Done),
                                            keyboardActions = KeyboardActions(onDone = {
                                                if (!busy && (step.optional || step.answered(values[index]))) {
                                                    focus.clearFocus()
                                                    next(index)
                                                }
                                            }),
                                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = WizardText),
                                            cursorBrush = SolidColor(accent),
                                            modifier = Modifier.fillMaxWidth().padding(top = 14.dp).onFocusChanged { focused = it.isFocused }.semantics { contentDescription = step.label },
                                            decorationBox = { input ->
                                                Surface(shape = RoundedCornerShape(18.dp), color = WizardSurface,
                                                    border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused) accent else WizardField)) {
                                                    Box(Modifier.fillMaxWidth().heightIn(min = if (multi) 116.dp else 56.dp)
                                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                                        contentAlignment = if (multi) Alignment.TopStart else Alignment.CenterStart) {
                                                        if (values[index].isEmpty()) Text(step.placeholder ?: "Digite aqui", color = WizardMuted,
                                                            style = MaterialTheme.typography.bodyLarge)
                                                        input()
                                                    }
                                                }
                                            },
                                        )
                                        if (step.invalidMessage != null && values[index].isNotBlank() &&
                                            (step.showInvalidWhileTyping || !focused || values[index].length >= step.length) && !step.answered(values[index])) {
                                            Text(step.invalidMessage, Modifier.padding(top = 6.dp).semantics {
                                                liveRegion = LiveRegionMode.Polite
                                            }, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                        }
                                        if (multi || (step.length > 12 && values[index].length >= step.length * 4 / 5)) {
                                            Text("${values[index].length} / ${step.length}",
                                                Modifier.fillMaxWidth().padding(top = 6.dp),
                                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (values[index].length == step.length) accent else WizardMuted)
                                        }
                                    }
                                    RegistrationInput.Choice -> if (!step.editingChoice) RegistrationChoices(step.options, values[index], accent, step.iconGrid, step.swatches, step.shortChoices, !step.allowCustomText, select = { value ->
                                        pending?.cancel()
                                        set(index, value)
                                        if (!step.swatches && step.autoAdvance) pending = scope.launch {
                                            delay(choiceDelayMillis)
                                            if (blockingReason(index, values) == null) next(index)
                                        }
                                    }, clear = {
                                        pending?.cancel()
                                        set(index, "")
                                    })
                                    else -> {
                                        RegistrationNumber(step, values[index], accent) { set(index, it) }
                                        if (step.input == RegistrationInput.Day && values[index].isNotBlank()) {
                                            val summary = step.daySummary?.invoke(values)
                                            if (summary == null) ContextAction(onClick = { set(index, "") }) {
                                                Text("Remover escolha", color = WizardMuted)
                                            } else Row(Modifier.fillMaxWidth().padding(top = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(summary.first, style = MaterialTheme.typography.labelMedium, color = WizardMuted)
                                                    Text(summary.second, style = MaterialTheme.typography.titleSmall, color = WizardText)
                                                }
                                                androidx.compose.material3.FilledTonalIconButton(onClick = { set(index, "") },
                                                    modifier = Modifier.size(48.dp)) {
                                                    Icon(ArcanumLineIcons.Minus, "Remover escolha")
                                                }
                                            }
                                        }
                                    }
                                }
                                step.choiceAction?.invoke { value ->
                                    pending?.cancel()
                                    set(index, value)
                                }
                                if (!step.swatches) preview(index, values)
                                if (index == visible.first() && !editing && alternative != null) {
                                    OutlinedButton(onClick = { pending?.cancel(); focus.clearFocus(); onAlternativeDraft(values.toList()); alternative.second() }, enabled = !busy,
                                        modifier = Modifier.padding(top=12.dp).fillMaxWidth().heightIn(min=48.dp),shape=MaterialTheme.shapes.extraSmall) { Text(alternative.first) }
                                }
                            }
                        }
                        (restriction ?: error)?.let {
                            Box(Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                                ReadingNote(it, warning = true)
                            }
                        }
                    }
                }
                if (step?.editingChoice != true) HorizontalDivider(color = WizardField)
                if (step?.editingChoice != true) Column(Modifier.padding(horizontal = 22.dp).padding(top = 8.dp, bottom = 22.dp)) {
                    val missing = visible.firstOrNull { !steps[it].optional && !resolved(it).answered(values[it]) }
                    Button(
                        onClick = {
                            pending?.cancel()
                            when {
                                saved -> {
                                    values = ArrayList(initial)
                                    current = steps.indices.first { steps[it].visible(values) }
                                    saved = false
                                }
                                step != null -> { focus.clearFocus(); next(current) }
                                missing != null -> { current = missing; editing = true }
                                else -> save(values.toList()) { saved = true }
                            }
                        },
                        enabled = !busy && restriction == null && step?.canAdvance != false && (saved || step == null || step.optional || step.answered(values[current])),
                        modifier = Modifier.fillMaxWidth().heightIn(min=50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = readableOn(accent),
                            disabledContainerColor = WizardField, disabledContentColor = WizardMuted),
                    ) {
                        Text(when {
                            saved -> "Cadastrar outro"
                            step == null -> saveLabel
                            step.optional && !step.answered(values[current]) -> "Pular"
                            else -> "Continuar"
                        }, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }
                    if (saved) {
                        androidx.compose.material3.OutlinedButton(
                            enabled = !busy, onClick = close,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
                        ) { Text("Concluir", color = WizardText) }
                        if (undo != null) androidx.compose.material3.OutlinedButton(
                            enabled = !busy, onClick = { undo { saved = false } },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
                        ) { Text("Desfazer", color = WizardMuted) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegistrationChoices(
    options: List<RegistrationChoice>, current: String, accent: Color, grid: Boolean, swatches: Boolean, shortChoices: Boolean, showClear: Boolean, select: (String) -> Unit, clear: () -> Unit,
) {
    Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (shortChoices) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = ((maxWidth + 8.dp) / (if (compactTextSpace()) 108.dp else 88.dp)).toInt().coerceIn(1, 3)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.chunked(columns).forEach { group ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            group.forEach { option ->
                                val active = current == option.value
                                Surface(onClick = { select(option.value) },
                                    modifier = Modifier.weight(1f).testTag("registration-choice-${option.value}")
                                        .semantics { selected = active },
                                    color = if (active) accent else WizardSurface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, if (active) accent else WizardField)) {
                                    Column(Modifier.heightIn(min = 54.dp).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
                                        Text(option.label, style = MaterialTheme.typography.titleSmall,
                                            color = if (active) readableOn(accent) else WizardText)
                                        option.detail?.let { text ->
                                            Text(text, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                                                color = if (active) readableOn(accent) else WizardMuted)
                                        }
                                    }
                                }
                            }
                            repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        } else if (swatches) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val capacity = ((maxWidth + 8.dp) / 60.dp).toInt().coerceAtLeast(1)
                val span = if (capacity > 2 && options.size % capacity == 1) capacity - 1 else capacity
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.chunked(span).forEach { group ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                            group.forEach { option ->
                                val active = option.value == current
                                val fill = option.tint ?: accent
                                Surface(onClick = { select(option.value) }, modifier = Modifier.size(52.dp)
                                    .semantics { selected = active; contentDescription = option.label },
                                    shape = RoundedCornerShape(50), color = fill,
                                    border = BorderStroke(2.dp, if (active) WizardText else WizardField)) {
                                    if (active) Box(contentAlignment = Alignment.Center) {
                                        Icon(ArcanumLineIcons.Check, null, Modifier.size(20.dp),
                                            tint = br.com.contasalfa.app.readableOn(fill))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (grid) {
            val span=if(androidx.compose.ui.platform.LocalDensity.current.fontScale>1.15f || androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp<370) 2 else 3
            options.chunked(span).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { option ->
                        val active = option.value == current
                        Surface(onClick = { select(option.value) }, modifier = Modifier.weight(1f).semantics { selected = active },
                            shape = RoundedCornerShape(14.dp), color = WizardSurface,
                            border = BorderStroke(1.5.dp, if (active) accent else Color.Transparent)) {
                            Column(Modifier.heightIn(min = 84.dp).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                                val tint = option.tint ?: accent
                                Box(Modifier.size(36.dp).background(tint.copy(alpha = .16f), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center) {
                                    option.icon?.let {
                                        val background = androidx.compose.ui.graphics.lerp(WizardSurface, tint, .16f)
                                        br.com.contasalfa.app.ArcanumGlassIcon(it, 32.dp, accent = readableRoleColor(tint, background))
                                    }
                                }
                                Text(option.label, color = if (active) WizardText else WizardMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                    repeat(span - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        } else if(options.size == 2 && options.all { it.icon != null && it.detail == null }) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                options.forEach { option ->
                    val active=option.value==current
                    val ink = readableRoleColor(option.tint ?: accent, WizardSurface)
                    Surface(onClick={select(option.value)},modifier=Modifier.weight(1f).testTag("registration-choice-${option.value}").semantics{selected=active},
                        color=if(active)ink.copy(alpha=.12f) else WizardSurface,shape=RoundedCornerShape(16.dp),
                        border=BorderStroke(1.dp,if(active)ink else MaterialTheme.colorScheme.outlineVariant)){
                        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                                Icon(checkNotNull(option.icon),null,tint=ink)
                                if(active)Icon(ArcanumLineIcons.Check,null,tint=ink)
                            }
                            Text(option.label,style=MaterialTheme.typography.titleSmall,color=WizardText)
                        }
                    }
                }
            }
        } else options.forEach { option ->
            val marked = option.value == current
            val tint = option.tint ?: accent
            Surface(onClick = { select(option.value) }, modifier = Modifier.testTag("registration-choice-${option.value}").semantics { selected = marked },
                shape = RoundedCornerShape(14.dp), color = WizardSurface,
                border = BorderStroke(1.5.dp, if (marked) accent else WizardField)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (option.symbol != null) {
                        val ink = readableRoleColor(tint, WizardSurface)
                        Box(Modifier.size(40.dp).background(ink.copy(alpha = .12f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center) {
                            CollectionSymbol(option.symbol, ink)
                        }
                    } else if (option.level != null) {
                        Row(Modifier.size(36.dp).background(accent.copy(alpha = .10f), RoundedCornerShape(10.dp)),
                            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.Bottom) {
                            repeat(3) { bar ->
                                Box(Modifier.padding(bottom = 9.dp).width(5.dp).height((8 + bar * 5).dp)
                                    .background(if (bar < option.level) accent else accent.copy(alpha = .20f),
                                        RoundedCornerShape(2.dp)))
                            }
                        }
                    } else if (option.icon != null || option.tint != null) {
                        Box(Modifier.size(40.dp).background(tint.copy(alpha = if (option.icon == null) 1f else .16f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center) {
                            option.icon?.let {
                                val background = androidx.compose.ui.graphics.lerp(WizardSurface, tint, .16f)
                                br.com.contasalfa.app.ArcanumGlassIcon(it, 32.dp, accent = readableRoleColor(tint, background))
                            }
                        }
                    }
                    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        Text(option.label, color = WizardText, style = MaterialTheme.typography.titleSmall)
                        option.detail?.let { Text(it, color = WizardMuted, style = MaterialTheme.typography.bodySmall) }
                    }
                    val mark = RoundedCornerShape(50)
                    Surface(Modifier.size(24.dp), color = if (marked) accent else Color.Transparent, shape = mark,
                        border = BorderStroke(2.dp, if (marked) accent else MaterialTheme.colorScheme.outline)) {
                        if (marked) Icon(ArcanumLineIcons.Check, null, Modifier.padding(3.dp), tint = readableOn(accent))
                    }
                }
            }
        }
        if (showClear && current.isNotBlank()) ContextAction(onClick = clear, modifier = Modifier.align(Alignment.End)) {
            Icon(ArcanumLineIcons.Close,null,Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Remover escolha")
        }
    }
}

@Composable
private fun RegistrationNumber(step: RegistrationStep, value: String, accent: Color, change: (String) -> Unit) {
    when (step.input) {
        RegistrationInput.Money -> {
            var input by rememberSaveable(step.label, step.input) {
                mutableStateOf(value.toLongOrNull()?.let(::moneyInput).orEmpty())
            }
            Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                SheetMoneyField(input, { entered ->
                    input = entered
                    change(br.com.contasalfa.finance.parseMoney(entered.trimEnd(','))
                        ?.takeIf { it <= 999_999_999L }?.toString().orEmpty())
                }, step.label)
                if (input.isNotBlank() && value.isBlank()) {
                    val overLimit = (br.com.contasalfa.finance.parseMoney(input.trimEnd(',')) ?: 0L) > 999_999_999L
                    Text(if (overLimit) "O máximo é ${formatMoney(999_999_999L)}." else "Informe um valor maior que zero.",
                        Modifier.padding(top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        RegistrationInput.Day -> BoxWithConstraints(
            Modifier.padding(top = 14.dp).widthIn(max = 430.dp).fillMaxWidth(),
        ) {
            val gap = 6.dp
            val columns = ((maxWidth + gap) / (48.dp + gap)).toInt().coerceIn(1, 7)
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                step.range.chunked(columns).forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        week.forEach { day ->
                            val active = value == day.toString()
                            Surface(onClick = { change(day.toString()) },
                                modifier = Modifier.weight(1f).aspectRatio(1f).semantics { selected = active },
                                color = if (active) accent else WizardSurface, shape = RoundedCornerShape(50)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(day.toString(), color = if (active) readableOn(accent) else WizardText)
                                }
                            }
                        }
                        repeat(columns - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        RegistrationInput.Quantity -> {
            val quantity = value.toIntOrNull()
            Row(Modifier.fillMaxWidth().padding(top = 16.dp).background(WizardSurface, RoundedCornerShape(18.dp)).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically) {
                listOf(-1, 1).forEach { delta ->
                    if (delta == 1) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(quantity?.toString() ?: "—", color = accent, fontSize = if(compactTextSpace())22.sp else 28.sp,
                                letterSpacing = (-.5).sp, fontWeight = FontWeight.SemiBold)
                            if (quantity != null && step.suffix.isNotEmpty()) {
                                Text(step.suffix, color = WizardMuted, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    val enabled = if (quantity == null) delta > 0 else quantity + delta in step.range
                    Surface(enabled = enabled, onClick = { change((quantity?.plus(delta) ?: step.range.first).coerceIn(step.range).toString()) },
                        shape = RoundedCornerShape(16.dp), color = WizardField, modifier = Modifier.size(50.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(if (delta < 0) ArcanumLineIcons.Minus else ArcanumLineIcons.Plus,
                                if (delta < 0) "Diminuir" else "Aumentar", Modifier.size(24.dp), tint = if (enabled) WizardText else WizardMuted.copy(alpha = .48f))
                        }
                    }
                }
            }
        }
        else -> Unit
    }
}


@Composable
internal fun RegistrationAction(label: String, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, WizardMuted.copy(alpha = .35f)),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = WizardSurface, contentColor = WizardText),
    ) { Text(label) }
}
