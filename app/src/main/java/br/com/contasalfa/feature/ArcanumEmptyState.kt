package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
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
    Surface(modifier.fillMaxWidth().padding(top = 8.dp), shape = br.com.contasalfa.app.AlfaTokens.Card,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        br.com.contasalfa.app.ArcanumGlassIcon(icon, 48.dp)
        Text(title, Modifier.semantics { heading() }, style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        Text(description, Modifier.widthIn(max = 270.dp), fontSize = 13.sp, lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (primaryLabel != null && onPrimary != null) {
            Button(onClick = onPrimary, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = MaterialTheme.shapes.medium) {
                Icon(ArcanumLineIcons.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(primaryLabel)
            }
        }
        if (secondaryLabel != null && onSecondary != null) {
            ContextAction(onClick = onSecondary, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(secondaryLabel) }
        }
        if (suggestions.isNotEmpty()) {
            Text(suggestions.joinToString(" · "), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    }
}

@Composable
internal fun ArcanumEmptyMessage(message: String, icon: ImageVector = ArcanumLineIcons.Gauge) {
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EmptyIconPlate(icon)
        Text(message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyIconPlate(icon: ImageVector) {
    br.com.contasalfa.app.ArcanumGlassIcon(icon, 34.dp)
}

@Composable
internal fun ArcanumInternalHeader(title: String, onBack: () -> Unit, onAdd: (() -> Unit)? = null) {
    ReferenceHeader(onBack, null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            if (onAdd != null) IconButton(onClick = onAdd) { Icon(ArcanumLineIcons.Plus, "Adicionar") }
        }
    }
}

@Composable
internal fun ArcanumBackButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    androidx.compose.material3.Surface(onClick = onClick, modifier = modifier.size(48.dp), enabled = enabled,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
            Icon(ArcanumLineIcons.Back, "Voltar", Modifier.size(20.dp))
        }
    }
}

@Composable
internal fun ArcanumActionRow(label: String, onClick: () -> Unit) =
    ArcanumActionRow(label, onClick, Modifier, true)

@Composable
internal fun ArcanumActionRow(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().semantics { role = androidx.compose.ui.semantics.Role.Button },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        color = colors.surfaceContainerHigh, contentColor = if (enabled) colors.onSurface else colors.onSurfaceVariant.copy(alpha = .55f),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)) {
        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Icon(ArcanumLineIcons.ChevronRight, null, Modifier.size(18.dp), tint = if (enabled) colors.primary else colors.onSurfaceVariant.copy(alpha = .55f))
        }
    }
}

@Composable
internal fun ReferenceLoading(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val fill = androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(
        colors.surface.copy(alpha = .55f), colors.surfaceVariant.copy(alpha = .55f), colors.surface.copy(alpha = .55f),
    ))
    Column(modifier.fillMaxWidth().semantics { contentDescription = "Carregando" },
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(4) {
            Spacer(Modifier.fillMaxWidth().height(82.dp).background(fill, br.com.contasalfa.app.AlfaTokens.Card))
        }
    }
}
