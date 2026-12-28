package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

@Composable
internal fun ArcanumPanel(
    accent: Color,
    modifier: Modifier = Modifier,
    alignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val design=br.com.contasalfa.app.LocalR2.current
    val shape = design?.shape ?: RoundedCornerShape(28.dp)
    Box(
        modifier.fillMaxWidth()
            .clip(shape)
            .background(
                design?.fill() ?: Brush.linearGradient(
                    listOf(lerp(colors.surface, accent, .16f), colors.surface, colors.surfaceContainer),
                ),
            )
            .border(1.dp, lerp(colors.outlineVariant, accent, .23f), shape),
    ) {
        if(design==null) Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width * .91f, size.height * .13f)
            drawCircle(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = .18f), Color.Transparent), center, size.width * .53f,
                ),
                size.width * .53f, center,
            )
            for (radius in listOf(.28f, .35f, .42f)) {
                drawCircle(accent.copy(alpha = .10f), size.width * radius, center, style = Stroke(1.dp.toPx()))
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = alignment,
            content = content,
        )
    }
}
