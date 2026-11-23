package br.com.contasalfa.app

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import br.com.contasalfa.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object AlfaTokens {
    val Accent = Color(0xFF9B77F0)
    val Ink = Color(0xFF211932)
    val Deficit = Color(0xFFBA3937)
    val Income = Color(0xFF2FB36D)
    val ScreenPadding = 20.dp
    val Gap = 8.dp
    val Card = RoundedCornerShape(24.dp)
    val Sheet = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val Pill = CircleShape
    private val Display = FontFamily(Font(R.font.barlow_extra_bold, FontWeight.ExtraBold))
    val Number = TextStyle(fontSize = 56.sp, lineHeight = 62.sp, fontWeight = FontWeight.ExtraBold,
        fontFamily = Display, fontFeatureSettings = "tnum")
    val Title = TextStyle(fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Display)
}

private val darkColors = darkColorScheme(
    primary = Color(0xFFD0B8FF), onPrimary = Color(0xFF30195C),
    primaryContainer = Color(0xFF3B2858), onPrimaryContainer = Color(0xFFF0E4FF),
    secondaryContainer = Color(0xFF2E2540), onSecondaryContainer = Color(0xFFF1E9FF),
    background = Color(0xFF111019), surface = Color(0xFF1C1927), surfaceContainer = Color(0xFF1C1927),
    onBackground = Color(0xFFF3EFFA), onSurface = Color(0xFFF3EFFA),
    outlineVariant = Color(0xFF383045), onSurfaceVariant = Color(0xFFB7AEC4),
)

private val lightColors = lightColorScheme(
    primary = Color(0xFF6346A9), onPrimary = Color.White,
    primaryContainer = Color(0xFFECDDFF), onPrimaryContainer = Color(0xFF362060),
    secondaryContainer = Color(0xFFECE5F8), onSecondaryContainer = Color(0xFF33234A),
    background = Color(0xFFF8F6FD), surface = Color(0xFFFEFCFF), surfaceContainer = Color(0xFFF1EDF8),
    onBackground = Color(0xFF21192D), onSurface = Color(0xFF21192D),
    outlineVariant = Color(0xFFDDD4E8), onSurfaceVariant = Color(0xFF5F556B),
)

internal val LocalBottomBarClearance = staticCompositionLocalOf { 0.dp }

internal val LocalAlfaDark = staticCompositionLocalOf { true }

@Composable
fun ContasAlfaTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAlfaDark provides dark) {
        MaterialTheme(
            colorScheme = if (dark) darkColors else lightColors,
            shapes = Shapes(extraSmall = AlfaTokens.Pill, small = AlfaTokens.Pill,
                medium = AlfaTokens.Card, large = AlfaTokens.Card, extraLarge = AlfaTokens.Sheet),
            content = content,
        )
    }
}
