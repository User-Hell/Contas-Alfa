package br.com.contasalfa.app

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val GraphiteColors = darkColorScheme(
    primary = Color(0xFFA8C7FF),
    onPrimary = Color(0xFF132747),
    primaryContainer = Color(0xFF263957),
    onPrimaryContainer = Color(0xFFD5E4FF),
    secondaryContainer = Color(0xFF262C38),
    onSecondaryContainer = Color(0xFFE4E9F4),
    background = Color(0xFF131519),
    onBackground = Color(0xFFF0F2F6),
    surface = Color(0xFF1A1D23),
    onSurface = Color(0xFFF0F2F6),
    surfaceVariant = Color(0xFF272B33),
    onSurfaceVariant = Color(0xFFB7BDC8),
    outline = Color(0xFF747D8D),
    outlineVariant = Color(0xFF343A46),
    surfaceContainer = Color(0xFF1D2128),
)

@Composable
fun ContasAlfaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GraphiteColors,
        shapes = Shapes(
            small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(12.dp),
            large = RoundedCornerShape(16.dp),
        ),
        content = content,
    )
}
