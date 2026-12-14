package br.com.contasalfa.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

internal val LocalGlassIcons = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
internal fun ArcanumGlassIcon(
    icon: ImageVector,
    size: Dp,
    label: String? = null,
    accent: Color = Color.Unspecified,
) {
    if (!LocalGlassIcons.current) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(icon, label, Modifier.size(size * .68f), tint = accent)
        }
        return
    }
    Box(Modifier.size(size).clip(RoundedCornerShape(size * .31f)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val angle = 20.0 * Math.PI / 180.0
            val direction = Offset(sin(angle).toFloat(), cos(angle).toFloat())
            val reach = (this.size.width * direction.x + this.size.height * direction.y) / 2f
            drawRect(Brush.linearGradient(listOf(Color(0xFF7A7C85), Color(0xFF2B2D32)),
                start = center - direction * reach, end = center + direction * reach))
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = .28f), Color.Transparent),
                endY = this.size.height * .35f))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .30f)),
                startY = this.size.height * .78f, endY = this.size.height))
        }
        Icon(icon, null, Modifier.offset(y = 1.dp).size(size * .56f), tint = Color.Black.copy(alpha = .45f))
        Icon(icon, null, Modifier.size(size * .56f), tint = accent)
        if (label != null) Box(Modifier.matchParentSize().then(Modifier.semantics { contentDescription = label }))
    }
}
