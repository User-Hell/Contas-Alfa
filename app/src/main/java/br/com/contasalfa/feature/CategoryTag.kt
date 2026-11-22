package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val tagAccents = listOf(
    Color(0xFF659AD4), Color(0xFF81B69E), Color(0xFFC5A371),
    Color(0xFFAE94CC), Color(0xFFCD8D96), Color(0xFF75B3B9),
)

@Composable
internal fun CategoryTag(name: String, selected: Boolean = false, onClick: (() -> Unit)? = null) {
    val accent = tagAccents[Math.floorMod(name.lowercase().hashCode(), tagAccents.size)]
    val fill = accent.copy(alpha = if (selected) 0.32f else 0.17f)
    val textColor = MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(7.dp)
    if (onClick == null) {
        Text(
            name,
            modifier = Modifier.background(fill, shape).padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    } else {
        FilterChip(
            selected = selected,
            onClick = onClick,
            label = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            shape = shape,
            colors = FilterChipDefaults.filterChipColors(
                containerColor = fill,
                selectedContainerColor = fill,
                labelColor = textColor,
                selectedLabelColor = textColor,
            ),
            border = null,
        )
    }
}
