package br.com.contasalfa.feature

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.contasalfa.finance.formatMoney

@Composable
internal fun ProtectionPanel(warning: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(if (warning) 22.dp else 24.dp)
    Surface(Modifier.fillMaxWidth(), shape = shape, color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, if (warning) Color(0x3DE9C77D) else Color(0xFF385346))) {
        val fill = if (warning) Modifier.background(Color(0xFF201C15)) else
            Modifier.background(Brush.linearGradient(listOf(Color(0xFF283630), Color(0xFF202723))))
        Column(fill.padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
internal fun ProtectionChoice(label: String, amount: Long, active: Boolean, enabled: Boolean,
    modifier: Modifier = Modifier, choose: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(onClick = choose, enabled = enabled, modifier = modifier.semantics { selected = active },
        color = if (active) c.primary.copy(alpha = .12f) else c.surface,
        contentColor = c.onSurface, shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (active) c.primary else c.outlineVariant)) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(formatMoney(amount), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
    }
}

@Composable
internal fun ContributionAmount(label: String, value: String, enabled: Boolean, change: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        BasicTextField(value, change, singleLine = true, enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            cursorBrush = SolidColor(c.primary),
            modifier = Modifier.semantics { contentDescription = label }.fillMaxWidth().heightIn(min = 48.dp),
            textStyle = MaterialTheme.typography.headlineMedium.copy(color = c.primary,
                textAlign = TextAlign.Center, fontWeight = FontWeight.ExtraBold),
            decorationBox = { field ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("R$", color = c.onSurfaceVariant, style = MaterialTheme.typography.titleMedium)
                    Box(Modifier.weight(1f)) { field() }
                    Spacer(Modifier.width(24.dp))
                }
            })
        Text("Toque para editar", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
    }
}

@Composable
internal fun ReserveBar(title: String, back: () -> Unit, help: String? = null,
                        actions: @Composable RowScope.() -> Unit = {}) {
    val showing = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp), verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        FilledTonalIconButton(colors = protectionIconColors(), onClick = back, modifier = Modifier.size(48.dp)) {
            Icon(br.com.contasalfa.app.ArcanumLineIcons.Back, "Voltar à tela anterior", Modifier.size(19.dp))
        }
        Text(title,Modifier.weight(1f),color=MaterialTheme.colorScheme.onSurface,style=MaterialTheme.typography.titleMedium)
        Row( horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            actions()
            if (help != null) FilledTonalIconButton(colors = protectionIconColors(), onClick = { showing.value = true }, modifier = Modifier.size(48.dp)) {
                Text("?", Modifier.semantics { contentDescription = "Ajuda" })
            }
        }
    }
    if (help != null && showing.value) AlertDialog(onDismissRequest = { showing.value = false },
        title = { Text(title) }, text = { Text(help) },
        confirmButton = { ContextAction(onClick = { showing.value = false }) { Text("Entendi") } })
}

@Composable
internal fun ReserveAdjust(label: String, click: () -> Unit) {
    ContextAction(onClick = click, modifier = Modifier.semantics { contentDescription = label }) {
        Text("Ajustar ›", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun RecoveryTrack(saved: Long, reference: Long, target: Long) {
    val scale = maxOf(1L, target, reference).toFloat()
    val amber = Color(0xFFE9C77D)
    val accent = MaterialTheme.colorScheme.primary
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(8.dp).background(
        Color.White.copy(alpha = .08f), RoundedCornerShape(4.dp))) {
        val end = size.width * (reference / scale).coerceIn(0f, 1f)
        drawRect(amber.copy(alpha = .28f), size = size.copy(width = end))
        drawRect(accent, size = size.copy(width = size.width * (saved / scale).coerceIn(0f, 1f)))
        drawLine(amber, androidx.compose.ui.geometry.Offset(end, -2.dp.toPx()),
            androidx.compose.ui.geometry.Offset(end, size.height + 2.dp.toPx()), 2.dp.toPx())
    }
}

@Composable
internal fun protectionIconColors() = IconButtonDefaults.filledTonalIconButtonColors(
    containerColor = Color(0xFF242B28), contentColor = Color(0xFFECEFEB))


@Composable
internal fun ReserveHistoryMonth(label: String, entries: List<br.com.contasalfa.data.ReserveMovement>, net: Long) {
    val c = MaterialTheme.colorScheme
    fun signed(value: Long) = (if (value > 0) "+" else "") + formatMoney(value)
    var selected by androidx.compose.runtime.saveable.rememberSaveable(label) {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    val formatter = java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy", java.util.Locale.forLanguageTag("pt-BR"))
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label.uppercase(), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            Text(signed(net), style = MaterialTheme.typography.labelLarge, color = if (net >= 0) c.primary else c.error)
        }
        Surface(shape = RoundedCornerShape(20.dp), color = c.surface, border = BorderStroke(1.dp, c.outlineVariant)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)) {
                entries.forEachIndexed { index, movement ->
                    if (index > 0) HorizontalDivider()
                    val deposit = movement.cents > 0
                    val ink = if (deposit) c.primary else c.error
                    Surface(modifier = Modifier.testTag("reserve-move-${movement.operationId}"), onClick = { selected = movement.operationId }, color = c.surface) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(color = ink.copy(alpha = .12f), shape = RoundedCornerShape(12.dp)) {
                                Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                                    Text(if (deposit) "↑" else "↓", color = ink, style = MaterialTheme.typography.titleLarge)
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(if (deposit) "Aporte" else "Retirada", style = MaterialTheme.typography.titleSmall)
                                Text(java.time.LocalDate.ofEpochDay(movement.epochDay).format(formatter),
                                    style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                                Text(signed(movement.cents), color = ink, style = MaterialTheme.typography.titleSmall)
                            }
                            Text("›", color = c.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    entries.firstOrNull { it.operationId == selected }?.let { movement ->
        ArcanumSheet(onDismissRequest = { selected = null }, title = { Text("Detalhes da movimentação") }, text = {
            val deposit = movement.cents > 0
            MovementPanel(if (deposit) "Aporte" else "Retirada", br.com.contasalfa.app.ArcanumLineIcons.Swap,
                listOf("Data" to java.time.LocalDate.ofEpochDay(movement.epochDay).format(formatter)),
                "Variação da reserva" to signed(movement.cents))
            ReadingNote(if (deposit) "O valor passou do saldo livre para a reserva." else "O valor voltou da reserva para o saldo livre.")
        })
    }
}
