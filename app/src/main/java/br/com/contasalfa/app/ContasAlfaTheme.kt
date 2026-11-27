package br.com.contasalfa.app

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
    val ScreenPadding = 18.dp
    val Gap = 8.dp
    val Card = RoundedCornerShape(22.dp)
    val Sheet = RoundedCornerShape(30.dp)
    val Pill = CircleShape
    private val Display = FontFamily(Font(R.font.barlow_extra_bold, FontWeight.ExtraBold))
    val Number = TextStyle(fontSize = 56.sp, lineHeight = 62.sp, fontWeight = FontWeight.ExtraBold,
        fontFamily = Display, fontFeatureSettings = "tnum")
    val Title = TextStyle(fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-.6).sp,
        fontWeight = FontWeight.ExtraBold, fontFamily = Display)
}

internal const val DefaultAccent: Int = -6588432

internal fun readableOn(color: Color): Color {
    val luminance = color.luminance()
    return if (luminance >= .179f) Color.Black else Color.White
}

internal fun appColorScheme(seed: Int, dark: Boolean): ColorScheme {
    val scheme = SchemeTonalSpot(Hct.fromInt(seed), dark, 0.0)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val primary = Color(scheme.primaryPalette.tone(if (dark) 80 else 40))
    fun secondary(light: Int, night: Int) = Color(scheme.secondaryPalette.tone(if (dark) night else light))
    fun neutral(light: Int, night: Int) = Color(scheme.neutralPalette.tone(if (dark) night else light))
    fun variant(light: Int, night: Int) = Color(scheme.neutralVariantPalette.tone(if (dark) night else light))
    return base.copy(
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
        background = neutral(98, 6), onBackground = neutral(10, 90),
        surface = neutral(98, 10), onSurface = neutral(10, 90),
        surfaceVariant = variant(90, 30), onSurfaceVariant = variant(30, 80),
        surfaceTint = primary,
        surfaceDim = neutral(87, 6), surfaceBright = neutral(98, 24),
        surfaceContainerLowest = neutral(100, 4), surfaceContainerLow = neutral(96, 10),
        surfaceContainer = neutral(94, 12), surfaceContainerHigh = neutral(92, 17),
        surfaceContainerHighest = neutral(90, 22),
        inverseSurface = neutral(20, 90), inverseOnSurface = neutral(95, 20),
        outline = variant(50, 60), outlineVariant = variant(80, 30),
        error = if (dark) Color(0xFFFFAABD) else Color(0xFFA42D4B),
        onError = if (dark) Color(0xFF531126) else Color.White,
        errorContainer = if (dark) Color(0xFF482338) else Color(0xFFFFDCE6),
        onErrorContainer = if (dark) Color(0xFFFFDCE6) else Color(0xFF531126),
    )
}

internal val LocalBottomBarClearance = staticCompositionLocalOf { 0.dp }

internal val LocalAlfaDark = staticCompositionLocalOf { true }

@Composable
internal fun incomeAccent(): Color = if (LocalAlfaDark.current) Color(0xFF78D9B0) else Color(0xFF17694C)

@Composable
fun ContasAlfaTheme(dark: Boolean = true, seed: Int = DefaultAccent, content: @Composable () -> Unit) {
    val scheme = remember(seed, dark) { appColorScheme(seed, dark) }
    CompositionLocalProvider(LocalAlfaDark provides dark) {
        MaterialTheme(
            colorScheme = scheme,
            shapes = Shapes(extraSmall = AlfaTokens.Pill, small = AlfaTokens.Pill,
                medium = AlfaTokens.Card, large = AlfaTokens.Card, extraLarge = AlfaTokens.Sheet),
            content = content,
        )
    }
}
