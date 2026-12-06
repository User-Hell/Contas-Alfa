package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.contasalfa.app.readableOn

@Composable
internal fun FilterChipRow(
    labels: List<String>,
    selected: Set<Int>,
    modifier: Modifier = Modifier,
    multiple: Boolean = false,
    enabled: Boolean = true,
    leadingColors: List<Color> = emptyList(),
    onSelect: (Int) -> Unit,
) {
    val state = rememberScrollState()
    val sizes = remember(labels) { mutableStateMapOf<Int, Int>() }
    val colors = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    val target = selected.minOrNull()?.takeIf { it in labels.indices }
    val measuredTarget = target?.let { index ->
        if ((0..index).all { sizes.containsKey(it) })
            (0 until index).sumOf { sizes.getValue(it) + gap } to sizes.getValue(index)
        else null
    }
    val viewport = state.viewportSize
    val maxScroll = state.maxValue
    LaunchedEffect(measuredTarget, viewport, maxScroll) {
        if (measuredTarget != null && viewport > 0 && maxScroll != Int.MAX_VALUE) {
            val (start, width) = measuredTarget
            val end = start + width
            val position = when {
                width > viewport || start < state.value -> start
                end > state.value + viewport -> end - viewport
                else -> state.value
            }
            state.animateScrollTo(position.coerceIn(0, maxScroll))
        }
    }
    Row(
        modifier.fillMaxWidth().then(if (multiple) Modifier else Modifier.selectableGroup())
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (size.width <= 0f) return@drawWithContent
                val hasBefore = state.value > 0
                val hasAfter = state.value < state.maxValue && state.maxValue != Int.MAX_VALUE
                val left = if (rtl) hasAfter else hasBefore
                val right = if (rtl) hasBefore else hasAfter
                if (left || right) {
                    val fade = (16.dp.toPx() / size.width).coerceAtMost(.25f)
                    drawRect(Brush.horizontalGradient(
                        0f to if (left) Color.Transparent else Color.Black,
                        fade to Color.Black, 1f - fade to Color.Black,
                        1f to if (right) Color.Transparent else Color.Black,
                    ), blendMode = BlendMode.DstIn)
                }
            }
            .horizontalScroll(state).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            val active = index in selected
            val shape = RoundedCornerShape(18.dp)
            val fill = if (active) colors.primary else colors.surfaceContainer
            val foreground = if (active) readableOn(fill) else colors.onSurfaceVariant
            Box(Modifier.onSizeChanged { if (sizes[index] != it.width) sizes[index] = it.width }
                .heightIn(min = 48.dp).selectable(active, enabled = enabled,
                    role = if (multiple) Role.Checkbox else Role.RadioButton, onClick = { onSelect(index) }),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.widthIn(min = 76.dp).heightIn(min = 36.dp)
                        .background(fill, shape)
                        .then(if (active) Modifier else Modifier.border(.5.dp, colors.outlineVariant, shape))
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        leadingColors.getOrNull(index)?.let { swatch ->
                            val dot = RoundedCornerShape(2.dp)
                            Box(Modifier.size(8.dp).background(swatch, dot).border(.5.dp, foreground, dot))
                        }
                        Text(label, color = foreground.copy(alpha = if (enabled) 1f else .55f),
                            fontSize = 12.sp, lineHeight = 16.sp,
                            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
