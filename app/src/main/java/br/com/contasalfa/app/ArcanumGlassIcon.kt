package br.com.contasalfa.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ImageCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

internal enum class ArcanumIconStyle(val label: String) {
    LINE("Linha"), GLASS("Vidro"), CRYSTAL("Cristal"), GEL("Gel"), CLAY("Argila"),
    RIM("Aro"), DOUBLE("Duplo"), PIXEL("Pixel"), PIXEL_GLASS("Pixel em vidro"),
    HANKO("Hanko"), SUMI_E("Sumi-e"), SEIGAIHA("Seigaiha"), URUSHI("Urushi"), KAMON("Kamon");

    companion object {
        fun fromName(name: String) = entries.firstOrNull { it.name == name } ?: LINE
    }
}

internal val LocalArcanumIconStyle = staticCompositionLocalOf { ArcanumIconStyle.LINE }
internal val LocalGlassIcons = staticCompositionLocalOf { false }

@Composable
internal fun ArcanumGlassIcon(
    icon: ImageVector,
    size: Dp,
    label: String? = null,
    accent: Color = Color.Unspecified,
) {
    val style = LocalArcanumIconStyle.current.let {
        if (it == ArcanumIconStyle.LINE && LocalGlassIcons.current) ArcanumIconStyle.GLASS else it
    }
    val tint = if (accent == Color.Unspecified) LocalContentColor.current else accent
    if (style == ArcanumIconStyle.LINE) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(icon, label, Modifier.size(size * .68f), tint = tint)
        }
        return
    }
    val cream = Color(0xFFF4E9CC)
    val ink = Color(0xFF252329)
    val red = Color(0xFFA62530)
    val gold = Color(0xFFE4BD70)
    val (top, bottom, glyph) = when (style) {
        ArcanumIconStyle.CRYSTAL -> Triple(tint.copy(alpha = .53f), tint.copy(alpha = .15f), tint)
        ArcanumIconStyle.GEL -> Triple(tint, Color(0xFF3C215A), Color.White)
        ArcanumIconStyle.CLAY -> Triple(cream, Color(0xFFCBB5DF), ink)
        ArcanumIconStyle.RIM -> Triple(Color(0xFF272332), Color(0xFF141219), tint)
        ArcanumIconStyle.HANKO -> Triple(red, red, cream)
        ArcanumIconStyle.SUMI_E -> Triple(cream, Color(0xFFE5D6B7), ink)
        ArcanumIconStyle.SEIGAIHA -> Triple(Color(0xFF435A86), Color(0xFF192D51), gold)
        ArcanumIconStyle.URUSHI -> Triple(Color(0xFF241618), Color(0xFF7D211F), gold)
        ArcanumIconStyle.KAMON -> Triple(cream, cream, ink)
        else -> Triple(Color(0xFF7A7C85), Color(0xFF2B2D32), tint)
    }
    val shape = when (style) {
        ArcanumIconStyle.KAMON -> CircleShape
        ArcanumIconStyle.HANKO -> RoundedCornerShape(size * .08f)
        else -> RoundedCornerShape(size * .29f)
    }
    val outline = when (style) {
        ArcanumIconStyle.RIM, ArcanumIconStyle.CRYSTAL -> tint
        ArcanumIconStyle.SEIGAIHA, ArcanumIconStyle.URUSHI -> gold
        ArcanumIconStyle.KAMON -> ink
        else -> Color.White.copy(alpha = .24f)
    }
    val accessibility = if (label == null) Modifier else Modifier.semantics { contentDescription = label }
    Box(Modifier.size(size).then(accessibility), contentAlignment = Alignment.Center) {
        if (style == ArcanumIconStyle.DOUBLE) {
            Box(Modifier.offset(x = 2.dp, y = 2.dp).size(size * .88f).background(bottom, shape).border(1.dp, outline, shape))
        }
        val plate = if (style == ArcanumIconStyle.PIXEL) Modifier else Modifier
            .rotate(if (style == ArcanumIconStyle.HANKO) -5f else 0f)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .border(1.dp, outline, shape)
        Box(Modifier.size(if (style == ArcanumIconStyle.DOUBLE) size * .88f else size).then(plate),
            contentAlignment = Alignment.Center) {
            if (style == ArcanumIconStyle.KAMON) {
                Box(Modifier.size(size * .80f).border(1.dp, ink, CircleShape))
            }
            if (style == ArcanumIconStyle.SEIGAIHA) {
                Canvas(Modifier.matchParentSize()) {
                    val step = this.size.width / 3f
                    repeat(12) { index ->
                        val center = androidx.compose.ui.geometry.Offset((index % 4) * step, (index / 4 + 1) * step)
                        repeat(3) { ring ->
                            drawCircle(gold.copy(alpha = .24f), step * (.2f + .15f * ring), center,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
                        }
                    }
                }
            }
            if (style == ArcanumIconStyle.SUMI_E) {
                Box(Modifier.align(Alignment.BottomEnd).offset(x = (-5).dp, y = (-5).dp)
                    .size(size * .12f).background(red))
            }
            if (style == ArcanumIconStyle.PIXEL || style == ArcanumIconStyle.PIXEL_GLASS) {
                PixelGlyph(icon, size * .66f, glyph)
            } else {
                if (style == ArcanumIconStyle.GLASS || style == ArcanumIconStyle.DOUBLE) {
                    Icon(icon, null, Modifier.offset(y = 1.dp).size(size * .56f), tint = Color.Black.copy(alpha = .45f))
                }
                Icon(icon, null, Modifier.size(size * .56f), tint = glyph)
            }
        }
    }
}

@Composable
private fun PixelGlyph(icon: ImageVector, size: Dp, tint: Color) {
    val painter = rememberVectorPainter(icon)
    val pixels = 16
    val scope = remember { CanvasDrawScope() }
    Box(Modifier.size(size).drawWithCache {
        val bitmap = ImageBitmap(pixels, pixels)
        scope.draw(this, layoutDirection, ImageCanvas(bitmap), Size(pixels.toFloat(), pixels.toFloat())) {
            with(painter) { draw(Size(pixels.toFloat(), pixels.toFloat()), colorFilter = ColorFilter.tint(tint)) }
        }
        onDrawBehind {
            drawImage(bitmap, dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()),
                filterQuality = FilterQuality.None)
        }
    })
}
