package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Use the active palette for the ink and its highlight. Text always sits on the dark end.
internal val DetailNumber = TextStyle(fontSize = 23.sp, lineHeight = 29.sp,
    fontWeight = FontWeight.Medium, letterSpacing = (-.45).sp, fontFeatureSettings = "tnum")
internal val DetailCaption = TextStyle(fontSize = 12.sp, lineHeight = 17.sp,
    fontWeight = FontWeight.Medium, letterSpacing = .35.sp)

internal fun Modifier.engraving(ink: Color) = drawBehind {
    val w = size.width
    val h = size.height
    repeat(18) { i ->
        val t = i / 17f
        val path = Path().apply {
            moveTo(w * (.32f + t * .44f), h * 1.12f)
            cubicTo(w * (.98f - t * .3f), h * .72f, w * (.48f + t * .57f), h * (.08f + t * .65f),
                w * 1.09f, h * (-.09f + t * .44f))
        }
        drawPath(path, ink.copy(alpha = .15f), style = Stroke(.9.dp.toPx()))
    }
}

@Composable
internal fun InkPanel(content: @Composable ColumnScope.(Color) -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val ink = lerp(Color(0xFF0A111C), primary, .16f)
    val light = lerp(primary, Color.White, .64f)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp, 24.dp, 10.dp, 10.dp))
        .background(Brush.linearGradient(listOf(ink, lerp(ink, primary, .14f))))
        .engraving(light).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides Color.White) { content(light) }
    }
}

@Composable
internal fun DetailLabel(icon: ImageVector, label: String, modifier: Modifier = Modifier,
    ink: Color = LocalContentColor.current) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Icon(icon, null, Modifier.size(17.dp), tint = ink)
        Text(label, style = DetailCaption, color = ink)
    }
}

@Composable
internal fun DetailTag(label: String, ink: Color) {
    Text(label, Modifier.background(ink.copy(alpha = .12f), CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
        style = DetailCaption, color = ink)
}

@Composable
internal fun GoalDial(progress: Float, label: String, accent: Color) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.sizeIn(minWidth = 84.dp, minHeight = 84.dp)) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = Stroke(6.dp.toPx(), cap = StrokeCap.Round)
            val inset = 7.dp.toPx()
            val area = androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset)
            drawArc(accent.copy(alpha = .16f), 125f, 290f, false, Offset(inset, inset), area, style = stroke)
            drawArc(accent, 125f, 290f * progress.coerceIn(0f, 1f), false, Offset(inset, inset), area, style = stroke)
        }
        Text(label, Modifier.padding(14.dp), style = MaterialTheme.typography.titleMedium, color = accent)
    }
}

@Composable
internal fun ReceiptRule() {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.fillMaxWidth().height(8.dp)) {
        drawLine(ink.copy(alpha = .42f), Offset(0f, center.y), Offset(size.width, center.y),
            1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
        drawCircle(ink, 2.dp.toPx(), Offset(2.dp.toPx(), center.y))
        drawCircle(ink, 2.dp.toPx(), Offset(size.width - 2.dp.toPx(), center.y))
    }
}

// Stack the two readings before large type forces money into narrow columns.
@Composable
internal fun ReadingPair(first: @Composable () -> Unit, second: @Composable () -> Unit) {
    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < (276 * scale).dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { first(); second() }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { first() }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) { second() }
            }
        }
    }
}

@Composable
internal fun Reading(icon: ImageVector, label: String, value: String, accent: Color = MaterialTheme.colorScheme.primary) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(36.dp).background(accent.copy(alpha = .11f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(20.dp), tint = accent)
        }
        Column {
            Text(label, style = DetailCaption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = DetailNumber, color = accent)
        }
    }
}

@Composable
internal fun AllocationStrip(fraction: Float, accent: Color) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = .12f)
    Canvas(Modifier.fillMaxWidth().height(14.dp)) {
        val pitch = size.width / 32
        repeat(32) { i ->
            val occupied = (fraction * 32 - i).coerceIn(0f, 1f)
            val start = Offset(i * pitch, 0f)
            val bar = androidx.compose.ui.geometry.Size(pitch * .72f, size.height)
            drawRect(track, start, bar)
            drawRect(accent, start, bar.copy(width = bar.width * occupied))
        }
    }
}

@Composable
internal fun PanelAction(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) {
    val palette = MaterialTheme.colorScheme
    FilledTonalButton(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = palette.primary.copy(alpha = .10f), contentColor = palette.onSurface),
        content = content)
}

/** Keeps the create action and the collection it belongs to on the same baseline. */
@Composable
internal fun CollectionHeading(icon: ImageVector, title: String, action: String, onCreate: () -> Unit,
    enabled: Boolean = true, secondary: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleSmall)
        }
        secondary()
        Button(onClick = onCreate, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp),
            shape = RoundedCornerShape(15.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
            DetailLabel(br.com.contasalfa.app.ArcanumLineIcons.Plus, action)
        }
    }
}
