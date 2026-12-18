package br.com.contasalfa.app

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.remember
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.SchemeTonalSpot
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import br.com.contasalfa.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object AlfaTokens {
    val Income = Color(0xFF2FB36D)
    val ScreenPadding = 20.dp
    val Gap = 8.dp
    val Card = RoundedCornerShape(18.dp)
    val Sheet = RoundedCornerShape(26.dp)
    val Pill = CircleShape
    private val Display = FontFamily(Font(R.font.barlow_extra_bold, FontWeight.ExtraBold))
    val Number = TextStyle(fontSize = 56.sp, lineHeight = 62.sp, fontWeight = FontWeight.ExtraBold,
        fontFamily = Display, fontFeatureSettings = "tnum")
    val Title = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-.35).sp,
        fontWeight = FontWeight.SemiBold)
    val ResultAmount = TextStyle(fontSize = 32.sp, lineHeight = 38.sp,
        fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
}

internal const val OriginalAccent: Int = -6588432
internal const val DefaultAccent: Int = -14527671

private data class LinhaColors(val canvas: Color, val panel: Color, val raised: Color, val ink: Color, val muted: Color, val accent: Color)
private fun linha(dark: Boolean) = if (dark) LinhaColors(
    Color(0xFF23251E), Color(0xFF30322B), Color(0xFF41433B), Color(0xFFF5F1E8), Color(0xFFBDBFB3), Color(0xFFEBAA82),
) else LinhaColors(
    Color(0xFFD9E1DE), Color(0xFFF0F2E9), Color(0xFFBACDC3), Color(0xFF172326), Color(0xFF4C605B), Color(0xFF225349),
)

internal val LocalLinha = staticCompositionLocalOf { false }


internal fun readableOn(color: Color): Color {
    val luminance = color.luminance()
    return if (luminance >= .179f) Color.Black else Color.White
}

internal fun appColorScheme(seed: Int, dark: Boolean): ColorScheme {
    val scheme = SchemeTonalSpot(Hct.fromInt(seed), dark, 0.0)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val referenceDark = dark && seed == OriginalAccent
    val approved = linha(dark).takeIf { seed == DefaultAccent }
    val primary = if (referenceDark) Color(0xFFAABEFF) else Color(scheme.primaryPalette.tone(if (dark) 80 else 40))
    fun secondary(light: Int, night: Int) = Color(scheme.secondaryPalette.tone(if (dark) night else light))
    fun neutral(light: Int, night: Int) = Color(scheme.neutralPalette.tone(if (dark) night else light))
    fun variant(light: Int, night: Int) = Color(scheme.neutralVariantPalette.tone(if (dark) night else light))
    val computed = base.copy(
        primary = primary, onPrimary = readableOn(primary),
        primaryContainer = Color(scheme.primaryPalette.tone(if (dark) 30 else 90)),
        onPrimaryContainer = Color(scheme.primaryPalette.tone(if (dark) 90 else 10)),
        inversePrimary = Color(scheme.primaryPalette.tone(if (dark) 40 else 80)),
        secondary = secondary(40, 80), onSecondary = secondary(100, 20),
        secondaryContainer = secondary(90, 30), onSecondaryContainer = secondary(10, 90),
        tertiary = Color(scheme.tertiaryPalette.tone(if (dark) 80 else 40)),
        onTertiary = Color(scheme.tertiaryPalette.tone(if (dark) 20 else 100)),
        tertiaryContainer = Color(scheme.tertiaryPalette.tone(if (dark) 30 else 90)),
        onTertiaryContainer = Color(scheme.tertiaryPalette.tone(if (dark) 90 else 10)),
        background = if (referenceDark) Color(0xFF0B0D10) else neutral(98, 6),
        onBackground = if (referenceDark) Color(0xFFF5F6F8) else neutral(10, 90),
        surface = if (referenceDark) Color(0xFF191C22) else neutral(98, 10),
        onSurface = if (referenceDark) Color(0xFFF5F6F8) else neutral(10, 90),
        surfaceVariant = if (referenceDark) Color(0xFF242830) else variant(90, 30),
        onSurfaceVariant = if (referenceDark) Color(0xFFA0A6B2) else variant(30, 80),
        surfaceTint = primary,
        surfaceDim = neutral(87, 6), surfaceBright = neutral(98, 24),
        surfaceContainerLowest = neutral(100, 4), surfaceContainerLow = neutral(96, 10),
        surfaceContainer = if (referenceDark) Color(0xFF191C22) else neutral(94, 12),
        surfaceContainerHigh = if (referenceDark) Color(0xFF242830) else neutral(92, 17),
        surfaceContainerHighest = neutral(90, 22),
        inverseSurface = neutral(20, 90), inverseOnSurface = neutral(95, 20),
        outline = variant(50, 60), outlineVariant = variant(80, 30),
        error = when { referenceDark -> Color(0xFFE7B0D5); dark -> Color(0xFFFFAABD); else -> Color(0xFFA42D4B) },
        onError = if (dark) Color(0xFF531126) else Color.White,
        errorContainer = if (dark) Color(0xFF482338) else Color(0xFFFFDCE6),
        onErrorContainer = if (dark) Color(0xFFFFDCE6) else Color(0xFF531126),
    )
    return approved?.let { p ->
        computed.copy(
            primary = p.accent, onPrimary = readableOn(p.accent),
            primaryContainer = p.raised, onPrimaryContainer = p.ink,
            background = p.canvas, onBackground = p.ink,
            surface = p.panel, onSurface = p.ink, onSurfaceVariant = p.muted,
            surfaceVariant = p.raised, surfaceTint = p.accent,
            surfaceContainerLowest = p.canvas, surfaceContainerLow = p.panel, surfaceContainer = p.panel,
            surfaceContainerHigh = p.raised, surfaceContainerHighest = p.raised,
            surfaceDim = p.canvas, surfaceBright = p.panel,
            outline = p.muted.copy(alpha = if (dark) .49f else .62f),
            outlineVariant = p.ink.copy(alpha = if (dark) .15f else .23f),
        )
    } ?: computed
}

internal val LocalBottomBarClearance = staticCompositionLocalOf { 0.dp }

internal val LocalReferenceTheme = staticCompositionLocalOf { false }

internal val LocalAlfaDark = staticCompositionLocalOf { true }

@Composable
internal fun incomeAccent(): Color = roleColor(ColorRole.INCOME, if (LocalAlfaDark.current) Color(0xFF79C9AD) else Color(0xFF17694C))

@Composable
fun ContasAlfaTheme(dark: Boolean = true, seed: Int = DefaultAccent,
    overrides: Map<ColorRole, Int> = emptyMap(), content: @Composable () -> Unit) {
    val base = remember(seed, dark) { appColorScheme(seed, dark) }
    val colors = remember(overrides) { overrides.mapValues { Color(it.value) } }
    val scheme = remember(base, colors) { applySemanticColors(base, colors) }
    val roleColors = remember(scheme, colors) {
        colors.mapValues { (role, color) ->
            if (role in listOf(ColorRole.INCOME, ColorRole.WARNING, ColorRole.GOAL))
                readableRoleColor(color, scheme.surface) else color
        }
    }
    val baseTypography = Typography()
    val typography = baseTypography.copy(
        headlineLarge = baseTypography.headlineLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-.65).sp),
        headlineMedium = baseTypography.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-.5).sp),
        titleLarge = baseTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-.35).sp),
        titleMedium = baseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-.2).sp),
    )
    CompositionLocalProvider(LocalAlfaDark provides dark, LocalRoleColors provides roleColors,
        LocalReferenceTheme provides (dark && seed == OriginalAccent && overrides.isEmpty()),
        LocalLinha provides (seed == DefaultAccent)) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = Shapes(extraSmall = RoundedCornerShape(12.dp), small = AlfaTokens.Pill,
                medium = AlfaTokens.Card, large = AlfaTokens.Card, extraLarge = AlfaTokens.Sheet),
            content = content,
        )
    }
}

internal fun applySemanticColors(base: ColorScheme, colors: Map<ColorRole, Color>): ColorScheme {
    val background = colors[ColorRole.BACKGROUND] ?: base.background
    val customSurface = colors[ColorRole.SURFACE]
    val surface = customSurface ?: base.surface
    val fg = readableOn(surface)
    val accent = colors[ColorRole.ACCENT]
    val expense = colors[ColorRole.EXPENSE]
    return base.copy(
        background = background,
        onBackground = if (ColorRole.BACKGROUND in colors) readableOn(background) else base.onBackground,
        surface = surface,
        onSurface = if (customSurface != null) fg else base.onSurface,
        onSurfaceVariant = if (customSurface != null) fg else base.onSurfaceVariant,
        surfaceContainerLowest = customSurface ?: base.surfaceContainerLowest,
        surfaceContainerLow = customSurface?.let { lerp(it, fg, .02f) } ?: base.surfaceContainerLow,
        surfaceContainer = customSurface?.let { lerp(it, fg, .04f) } ?: base.surfaceContainer,
        surfaceContainerHigh = customSurface?.let { lerp(it, fg, .07f) } ?: base.surfaceContainerHigh,
        surfaceContainerHighest = customSurface?.let { lerp(it, fg, .10f) } ?: base.surfaceContainerHighest,
        surfaceVariant = customSurface?.let { lerp(it, fg, .08f) } ?: base.surfaceVariant,
        primary = accent?.let { readableRoleColor(it, surface) } ?: base.primary,
        onPrimary = accent?.let { readableOn(readableRoleColor(it, surface)) } ?: base.onPrimary,
        surfaceTint = accent ?: base.surfaceTint,
        error = expense?.let { readableRoleColor(it, surface) } ?: base.error,
        onError = expense?.let { readableOn(readableRoleColor(it, surface)) } ?: base.onError,
    )
}
