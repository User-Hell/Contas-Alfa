package br.com.contasalfa.ui.rebuild

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

internal val Night = Color(0xFF0B0D10)
internal val Panel = Color(0xFF191C22)
internal val Input = Color(0xFF242830)
internal val Ink = Color(0xFFF5F6F8)
internal val Muted = Color(0xFFA0A6B2)
internal val Accent = Color(0xFFAABEFF)
internal val Income = Color(0xFF79C9AD)
internal val Expense = Color(0xFFE7B0D5)
internal val Warning = Color(0xFFE9C77D)

class PrototypeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            var wallet by rememberSaveable { mutableStateOf(false) }
            BackHandler(wallet) { wallet = false }
            PrototypeTheme {
                Surface(Modifier.fillMaxSize()) {
                    if (wallet) WalletComposition { wallet = false }
                    else LedgerComposition { wallet = true }
                }
            }
        }
    }
}

@Composable
private fun PrototypeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(primary = Accent, onPrimary = Night, background = Night,
            surface = Night, onSurface = Ink, onSurfaceVariant = Muted, surfaceContainer = Panel,
            surfaceContainerHigh = Input, outline = Muted, outlineVariant = Input, error = Expense,
            onError = Night),
        content = content,
    )
}
