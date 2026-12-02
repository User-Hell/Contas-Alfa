package br.com.contasalfa.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp

enum class ColorRole(val label: String) {
    ACCENT("Destaque"), INCOME("Receitas"), EXPENSE("Despesas"), WARNING("Alertas"),
    GOAL("Metas"), ARC("Arco"), BACKGROUND("Fundo"), SURFACE("Superfícies"),
}

data class SemanticColors(val light: Map<ColorRole, Int> = emptyMap(), val dark: Map<ColorRole, Int> = emptyMap())

internal fun Map<ColorRole, Int>.encodeRoles(): String =
    ColorRole.entries.mapNotNull { role -> get(role)?.let { "${role.name}=$it" } }.joinToString(",")

internal fun decodeRoles(encoded: String): Map<ColorRole, Int>? {
    if (encoded.isEmpty()) return emptyMap()
    val result = mutableMapOf<ColorRole, Int>()
    for (entry in encoded.split(',')) {
        val fields = entry.split('=')
        if (fields.size != 2) return null
        val role = ColorRole.entries.firstOrNull { it.name == fields[0] } ?: return null
        val color = fields[1].toIntOrNull()?.takeIf { it ushr 24 == 255 } ?: return null
        if (result.put(role, color) != null) return null
    }
    return result
}

internal val LocalRoleColors = staticCompositionLocalOf<Map<ColorRole, Color>> { emptyMap() }

@Composable
internal fun roleColor(role: ColorRole, fallback: Color): Color = LocalRoleColors.current[role] ?: fallback

internal fun readableRoleColor(color: Color, backdrop: Color): Color {
    val surface = backdrop.luminance()
    fun contrast(candidate: Color): Float {
        val luma = candidate.luminance()
        return (maxOf(luma, surface) + .05f) / (minOf(luma, surface) + .05f)
    }
    if (contrast(color) >= 4.5f) return color
    val target = readableOn(backdrop)
    var low = 0f
    var high = 1f
    repeat(12) {
        val fraction = (low + high) / 2f
        if (contrast(lerp(color, target, fraction)) < 4.5f) low = fraction else high = fraction
    }
    return lerp(color, target, high)
}
