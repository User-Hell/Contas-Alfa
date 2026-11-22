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
    val Accent = Color(0xFFFF4B1F)
    val Income = Color(0xFF2FB36D)
    val ScreenPadding = 20.dp
    val Gap = 8.dp
    val Card = RoundedCornerShape(24.dp)
    val Sheet = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val Pill = CircleShape
    private val Display = FontFamily(Font(R.font.barlow_extra_bold, FontWeight.ExtraBold))
    val Number = TextStyle(fontSize = 56.sp, lineHeight = 62.sp, fontWeight = FontWeight.ExtraBold,
        fontFamily = Display, fontFeatureSettings = "tnum")
    val Title = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Display)
}

private val darkColors = darkColorScheme(
    primary = AlfaTokens.Accent, onPrimary = Color(0xFF0E0E0E),
    primaryContainer = Color(0xFF422219), onPrimaryContainer = Color(0xFFFFC7B7),
    secondaryContainer = Color(0xFF26262A), onSecondaryContainer = Color(0xFFF2F0EA),
    background = Color(0xFF0B0B0C), surface = Color(0xFF151517), surfaceContainer = Color(0xFF151517),
    onBackground = Color(0xFFF2F0EA), onSurface = Color(0xFFF2F0EA),
    outlineVariant = Color(0xFF26262A), onSurfaceVariant = Color(0xFF85817A),
)

private val lightColors = lightColorScheme(
    primary = AlfaTokens.Accent, onPrimary = Color(0xFF0E0E0E),
    primaryContainer = Color(0xFFFFD9CE), onPrimaryContainer = Color(0xFF76250C),
    secondaryContainer = Color(0xFFE6E2D9), onSecondaryContainer = Color(0xFF0E0E0E),
    background = Color(0xFFF5F3EE), surface = Color.White, surfaceContainer = Color.White,
    onBackground = Color(0xFF0E0E0E), onSurface = Color(0xFF0E0E0E),
    outlineVariant = Color(0xFFE6E2D9), onSurfaceVariant = Color(0xFF8A867D),
)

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
