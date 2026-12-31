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
    val Sheet = RoundedCornerShape(30.dp)
    val Pill = CircleShape
    private val Display = FontFamily(Font(R.font.barlow_extra_bold, FontWeight.ExtraBold))
    val Number = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold,
        fontFamily = Display, fontFeatureSettings = "tnum")
    val Title = TextStyle(fontSize = 19.sp, lineHeight = 24.sp, letterSpacing = (-.35).sp,
        fontWeight = FontWeight.SemiBold)
    val ResultAmount = TextStyle(fontSize = 23.sp, lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
}

internal const val CarbonAccent = 0xFF303541.toInt()
internal const val OriginalAccent: Int = -6588432
internal const val DefaultAccent: Int = -14527671

private data class LinhaColors(val canvas: Color, val panel: Color, val raised: Color, val ink: Color, val muted: Color, val accent: Color)
// Day surfaces from the 14 clearMaterials entries in Arcanum-93-conferencia-visual.
internal data class ReferenceSwatch(
    val name: String, val seed: Int,
    val paper: Color, val card: Color, val accent: Color,
    val night: Color, val nightCard: Color, val signal: Color,
    val rail: Color, val dayOnAccent: Color,
)
internal val referenceSwatches = listOf(
    ReferenceSwatch("Linha", DefaultAccent,
        Color(0xFFd9e1de), Color(0xFFf0f2e9), Color(0xFF225349), Color(0xFF242620), Color(0xFF33352f), Color(0xFFebaa82), Color(0xFFbacdc3), Color(0xFFf8f9ee)),
    ReferenceSwatch("Original", OriginalAccent,
        Color(0xFFdce2ea), Color(0xFFeff2f9), Color(0xFF354e87), Color(0xFF0b0d10), Color(0xFF191c22), Color(0xFFaabeff), Color(0xFFc1cce4), Color(0xFFffffff)),
    ReferenceSwatch("Carbon Gallery", CarbonAccent,
        Color(0xFFdadedf), Color(0xFFedf0ef), Color(0xFF344452), Color(0xFF0e0f11), Color(0xFF1f2022), Color(0xFFeceef2), Color(0xFFc6d0d4), Color(0xFFffffff)),
    ReferenceSwatch("Gel", 0xFF245848.toInt(),
        Color(0xFFd4e6df), Color(0xFFe5f2e7), Color(0xFF285947), Color(0xFF142e2b), Color(0xFF243d3a), Color(0xFF9bd9c3), Color(0xFFb4d4c5), Color(0xFFffffff)),
    ReferenceSwatch("Café", 0xFF62412e.toInt(),
        Color(0xFFe8dfcd), Color(0xFFf5eddc), Color(0xFF683f32), Color(0xFF28221e), Color(0xFF37312c), Color(0xFFd4b095), Color(0xFFd8c4a8), Color(0xFFfff9ed)),
    ReferenceSwatch("Aro", 0xFF3f5832.toInt(),
        Color(0xFFe4e8d5), Color(0xFFf2f3e8), Color(0xFF425b35), Color(0xFF25302b), Color(0xFF343f39), Color(0xFFb4ceb6), Color(0xFFccd8be), Color(0xFFffffff)),
    ReferenceSwatch("Ameixa", 0xFF644060.toInt(),
        Color(0xFFe9dce5), Color(0xFFf4e9f1), Color(0xFF723454), Color(0xFF2f2230), Color(0xFF3e313f), Color(0xFFd3a9c8), Color(0xFFd7bccf), Color(0xFFffffff)),
    ReferenceSwatch("Pixel", 0xFF45551f.toInt(),
        Color(0xFFdee4c8), Color(0xFFf1f3dd), Color(0xFF48571f), Color(0xFF252b21), Color(0xFF343a2f), Color(0xFFc5d68e), Color(0xFFc5d292), Color(0xFFffffff)),
    ReferenceSwatch("Petróleo", 0xFF285361.toInt(),
        Color(0xFFd2e4e8), Color(0xFFedf1f4), Color(0xFF1e5667), Color(0xFF152a32), Color(0xFF243940), Color(0xFF93c1cd), Color(0xFFafced6), Color(0xFFffffff)),
    ReferenceSwatch("Sumi-e", 0xFF454c42.toInt(),
        Color(0xFFe4e3d7), Color(0xFFf2efe5), Color(0xFF3e4b47), Color(0xFF222422), Color(0xFF323331), Color(0xFFbac6bc), Color(0xFFd3d4c8), Color(0xFFffffff)),
    ReferenceSwatch("Ícones japoneses", 0xFF743d47.toInt(),
        Color(0xFFe9dbd6), Color(0xFFf4ede7), Color(0xFF773c48), Color(0xFF2d2528), Color(0xFF3c3437), Color(0xFFdaa2a0), Color(0xFFdfc3b8), Color(0xFFffffff)),
    ReferenceSwatch("Aço", 0xFF3e527e.toInt(),
        Color(0xFFdce6f2), Color(0xFFedf3fb), Color(0xFF345483), Color(0xFF262d3a), Color(0xFF353c49), Color(0xFFa8bde6), Color(0xFFbed0e9), Color(0xFFffffff)),
    ReferenceSwatch("Cobre", 0xFF753c27.toInt(),
        Color(0xFFeaded3), Color(0xFFf6eee3), Color(0xFF883d2b), Color(0xFF342825), Color(0xFF423632), Color(0xFFd7a88d), Color(0xFFe3c7ae), Color(0xFFffffff)),
    ReferenceSwatch("Musgo", 0xFF495733.toInt(),
        Color(0xFFdbe5d5), Color(0xFFeff3e6), Color(0xFF3e5c37), Color(0xFF282e22), Color(0xFF373d30), Color(0xFFb1c49a), Color(0xFFbdd2b2), Color(0xFFffffff)),
)
private fun ReferenceSwatch.colors(dark: Boolean): LinhaColors {
    val background = if (dark) night else paper
    val surface = if (dark) nightCard else card
    val ink = when {
        !dark -> Color(0xFF14171F)
        seed == CarbonAccent -> Color(0xFFE9ECF3)
        else -> Color(0xFFF5F6F8)
    }
    return LinhaColors(background, surface, if (dark) androidx.compose.ui.graphics.lerp(surface, ink, .11f) else rail,
        ink, androidx.compose.ui.graphics.lerp(ink, surface, .21f), if (dark) signal else accent)
}
internal val LocalReferenceSwatch = staticCompositionLocalOf<ReferenceSwatch?> { null }
internal val LocalLinha = staticCompositionLocalOf { false }


internal fun readableOn(color: Color): Color {
    val luminance = color.luminance()
    return if (luminance >= .179f) Color.Black else Color.White
}

internal fun appColorScheme(seed: Int, dark: Boolean): ColorScheme {
    val scheme = SchemeTonalSpot(Hct.fromInt(seed), dark, 0.0)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val referenceDark = dark && seed == OriginalAccent
    val approved = referenceSwatches.firstOrNull { it.seed == seed }?.colors(dark)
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
            primary = p.accent, onPrimary = if (dark) readableOn(p.accent) else referenceSwatches.first { it.seed == seed }.dayOnAccent,
            secondaryContainer = p.raised, onSecondaryContainer = p.ink,
            primaryContainer = p.raised, onPrimaryContainer = p.ink,
            background = p.canvas, onBackground = p.ink,
            surface = p.panel, onSurface = p.ink, onSurfaceVariant = p.muted,
            surfaceVariant = p.raised, surfaceTint = p.accent,
            surfaceContainerLowest = p.canvas, surfaceContainerLow = p.panel, surfaceContainer = p.panel,
            surfaceContainerHigh = p.raised, surfaceContainerHighest = p.raised,
            surfaceDim = p.canvas, surfaceBright = p.panel,
            outline = p.muted.copy(alpha = if (dark) .49f else .62f),
            outlineVariant = p.ink.copy(alpha = if (dark) .15f else .10f),
        )
    } ?: computed
}

internal val LocalBottomBarClearance = staticCompositionLocalOf { 0.dp }

internal val LocalReferenceTheme = staticCompositionLocalOf { false }

internal val LocalShellDark = staticCompositionLocalOf { true }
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
        bodyLarge = baseTypography.bodyLarge.copy(fontSize=14.sp,lineHeight=20.sp,letterSpacing=.05.sp),
        headlineSmall = baseTypography.headlineSmall.copy(fontSize=19.sp,lineHeight=24.sp,fontWeight=FontWeight.SemiBold),
        headlineLarge = baseTypography.headlineLarge.copy(fontSize=24.sp,lineHeight=29.sp,fontWeight = FontWeight.SemiBold, letterSpacing = (-.65).sp),
        headlineMedium = baseTypography.headlineMedium.copy(fontSize=21.sp,lineHeight=26.sp,fontWeight = FontWeight.SemiBold, letterSpacing = (-.5).sp),
        titleLarge = baseTypography.titleLarge.copy(fontSize=18.sp,lineHeight=23.sp,fontWeight = FontWeight.SemiBold, letterSpacing = (-.35).sp),
        titleMedium = baseTypography.titleMedium.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.425).sp),
        titleSmall = baseTypography.titleSmall.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
        labelLarge = baseTypography.labelLarge.copy(fontSize = 13.5.sp, lineHeight = 17.sp, fontWeight = FontWeight(550)),
        labelMedium = baseTypography.labelMedium.copy(fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight(550)),
        labelSmall = baseTypography.labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = .05.sp, fontWeight = FontWeight.SemiBold),
        bodyMedium = baseTypography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
        bodySmall = baseTypography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
    )
    CompositionLocalProvider(LocalShellDark provides dark, LocalAlfaDark provides dark, LocalRoleColors provides roleColors,
        LocalReferenceTheme provides (dark && seed == OriginalAccent && overrides.isEmpty()),
        LocalReferenceSwatch provides referenceSwatches.firstOrNull { it.seed == seed && overrides.isEmpty() },
        LocalLinha provides (seed == DefaultAccent)) {
        MaterialTheme(
            colorScheme = scheme.copy(
                onSurface = androidx.compose.ui.graphics.lerp(scheme.onSurface,scheme.surface,.055f),
                onBackground = androidx.compose.ui.graphics.lerp(scheme.onBackground,scheme.background,.06f),
                onSurfaceVariant = if (dark && seed == CarbonAccent && overrides.isEmpty()) Color(0xFFAEB6C5)
                    else androidx.compose.ui.graphics.lerp(scheme.onSurface,scheme.surface,.27f)
            ),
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
