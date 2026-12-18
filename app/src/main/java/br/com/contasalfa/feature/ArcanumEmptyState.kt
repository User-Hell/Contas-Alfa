package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.contasalfa.app.ArcanumLineIcons

@Composable
internal fun ArcanumEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    suggestions: List<String> = emptyList(),
) {
    Column(
        modifier.fillMaxWidth().heightIn(min = 360.dp).padding(top = 20.dp, bottom = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        EmptyIconPlate(icon, compact = false)
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(description, Modifier.widthIn(max = 270.dp), fontSize = 15.sp, lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (primaryLabel != null && onPrimary != null) {
            Button(onClick = onPrimary, modifier = Modifier.heightIn(min = 52.dp), shape = CircleShape) {
                Icon(ArcanumLineIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(primaryLabel)
            }
        }
        if (secondaryLabel != null && onSecondary != null) {
            TextButton(onClick = onSecondary, modifier = Modifier.heightIn(min = 48.dp)) { Text(secondaryLabel) }
        }
        if (suggestions.isNotEmpty()) {
            Text(suggestions.joinToString(" · "), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun ArcanumEmptyMessage(message: String, icon: ImageVector = ArcanumLineIcons.Gauge) {
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EmptyIconPlate(icon, compact = true)
        Text(message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyIconPlate(icon: ImageVector, compact: Boolean) {
    br.com.contasalfa.app.ArcanumGlassIcon(icon, if (compact) 34.dp else 84.dp)
}

@Composable
internal fun ArcanumInternalHeader(title: String, onBack: () -> Unit, onAdd: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ArcanumBackButton(onBack)
        Text(title, Modifier.weight(1f), style = br.com.contasalfa.app.AlfaTokens.Title)
        if (onAdd != null) IconButton(onClick = onAdd) { Icon(ArcanumLineIcons.Plus, "Adicionar") }
    }
}

@Composable
internal fun ArcanumBackButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    androidx.compose.material3.Surface(onClick = onClick, modifier = modifier.size(46.dp), enabled = enabled,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
            Icon(ArcanumLineIcons.Back, "Voltar", Modifier.size(20.dp))
        }
    }
}

@Composable
internal fun ArcanumActionRow(label: String, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Icon(ArcanumLineIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
