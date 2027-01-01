package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.LimitIcon

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FixedAppearanceFields(
    name: String,
    symbol: LimitIcon?,
    rgb: Int?,
    onSymbol: (LimitIcon?) -> Unit,
    onColor: (Int?) -> Unit,
    enabled: Boolean = true,
) {
    var hue by rememberSaveable(rgb) {
        val hsv = FloatArray(3)
        if (rgb != null) android.graphics.Color.colorToHSV(rgb or 0xff000000.toInt(), hsv)
        mutableFloatStateOf(if (rgb != null && hsv[1] > 0f) hsv[0] else 210f)
    }
    Surface(modifier = Modifier.fillMaxWidth(), color = rgb?.let { lerp(MaterialTheme.colorScheme.surface, Color(0xff000000.toInt() or it), .14f) }
        ?: MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            symbol?.let { LimitGlyph(it); Spacer(Modifier.width(8.dp)) }
            Text(name.ifBlank { "Prévia da recorrência" }, style = MaterialTheme.typography.titleSmall)
        }
    }
    FormLabel("Ícone", br.com.contasalfa.app.ArcanumLineIcons.Mark)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LimitIcon.entries.forEach { choice ->
            FilterChip(symbol == choice, { onSymbol(choice.takeUnless { it == symbol }) },
                { Text(choice.label) }, enabled = enabled, leadingIcon = { LimitGlyph(choice) })
        }
    }
    FormLabel("Cor", br.com.contasalfa.app.ArcanumLineIcons.Sliders)
    val swatches = listOf("Azul" to 0x507bd6, "Roxo" to 0x805ad5, "Verde" to 0x29936e,
        "Rosa" to 0xcc608e, "Laranja" to 0xc67936, "Cinza" to 0x7b818c)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        swatches.forEach { (label, color) ->
            FilterChip(rgb == color, { onColor(color.takeUnless { it == rgb }) }, { Text(label) }, enabled = enabled,
                leadingIcon = {
                    Box(Modifier.size(16.dp).background(Color(color or 0xff000000.toInt()), androidx.compose.foundation.shape.CircleShape))
                })
        }
    }
    FormLabel("Matiz personalizada", br.com.contasalfa.app.ArcanumLineIcons.Sliders)
    Slider(hue, { selected ->
        hue = selected
        onColor(android.graphics.Color.HSVToColor(floatArrayOf(selected, .62f, .82f)) and 0xffffff)
    }, modifier = Modifier.semantics { contentDescription = "Matiz personalizada" }, valueRange = 0f..359f, enabled = enabled)
    if (rgb != null) {
        val tone = Color(rgb or 0xff000000.toInt())
        Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = tone,
            contentColor = br.com.contasalfa.app.readableOn(tone)) {
            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                symbol?.let { LimitGlyph(it) }
                Text("#%06X".format(java.util.Locale.ROOT, rgb), style = MaterialTheme.typography.titleSmall)
            }
        }
        ContextAction(modifier = Modifier.fillMaxWidth(), enabled = enabled,
            onClick = { onColor(null) }) { Text("Restaurar cor padrão") }
    }

}

@Composable
internal fun FixedAppearanceEditor(
    item: FixedCommitment,
    busy: Boolean,
    error: String?,
    close: () -> Unit,
    save: (String, LimitIcon?, Int?) -> Unit,
) {
    var note by rememberSaveable(item.seriesId) { mutableStateOf(item.note.orEmpty()) }
    var iconName by rememberSaveable(item.seriesId) { mutableStateOf(item.symbol?.name) }
    var rgb by rememberSaveable(item.seriesId) { mutableStateOf(item.colorRgb) }
    val symbol = LimitIcon.entries.firstOrNull { it.name == iconName }
    ArcanumSheet(onDismissRequest = { if (!busy) close() }, title = { Text("Observação e aparência") }, text = {
        ReadingNote("Estas preferências se aplicam à recorrência. Os movimentos conservam suas próprias observações.")
        AlfaField(note, { note = it.take(500) }, label = { Text("Observação · opcional") },
            modifier = Modifier.fillMaxWidth(), enabled = !busy)
        Text("${note.length} / 500", Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.End,
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        FixedAppearanceFields(item.name, symbol, rgb, { iconName = it?.name }, { rgb = it }, enabled = !busy)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }, confirmButton = {
        SheetButton(enabled = !busy, onClick = { save(note, symbol, rgb) }) { Text("Salvar preferências") }
    }, dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = close) { Text("Voltar") } })
}
