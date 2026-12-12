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
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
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
            var page by rememberSaveable { mutableIntStateOf(0) }
            BackHandler(page != 0) { page = if (page >= 3) 2 else 0 }
            PrototypeTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                        Box(Modifier.weight(1f)) {
                            when (page) {
                                1 -> WalletComposition { page = 0 }
                                2 -> PlanComposition({ page = 0 }, { page = 3 }, { page = if (it) 5 else 4 })
                                3 -> LimitsComposition { page = 2 }
                                4 -> GoalsComposition { page = 2 }
                                5 -> ReserveComposition { page = 2 }
                                else -> LedgerComposition()
                            }
                        }
                        HorizontalDivider(Modifier.padding(horizontal = 22.dp), color = Input)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            listOf(0 to "Extrato", 1 to "Cartões", 2 to "Planejar").forEach { (id, title) ->
                                TextButton(onClick = { page = id }, modifier = Modifier.weight(1f)) {
                                    Text(title, color = if (page == id || page >= 3 && id == 2) Accent else Muted)
                                }
                            }
                        }
                    }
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
