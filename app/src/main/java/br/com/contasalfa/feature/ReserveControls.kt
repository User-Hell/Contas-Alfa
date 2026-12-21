package br.com.contasalfa.feature

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    val shape = RoundedCornerShape(if (warning) 22.dp else 18.dp)
    Surface(Modifier.fillMaxWidth(), shape = shape, color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, if (warning) Color(0x3DE9C77D) else Color(0xFF567060))) {
        val fill = if (warning) Modifier.background(Color(0xFF201C15)) else
            Modifier.background(Brush.linearGradient(listOf(Color(0xFF2C3B31), Color(0xFF202723))))
        Column(fill.padding(horizontal = 20.dp, vertical = 18.dp),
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
