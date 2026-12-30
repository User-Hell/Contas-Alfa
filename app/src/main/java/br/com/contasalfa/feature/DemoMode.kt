package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.contasalfa.DemoEnvironment

internal val LocalDemoExit = staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
internal fun DemoBanner(onExit: () -> Unit, statusInset: Boolean = true) {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer) {
        Row(Modifier.fillMaxWidth().then(if (statusInset) Modifier.statusBarsPadding() else Modifier).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("Modo demonstração", Modifier.weight(1f))
            ContextAction(onClick = onExit) { Text("Sair e apagar") }
        }
    }
}

@Composable
internal fun DemoModeSwitch(onStart: () -> Unit, onExit: () -> Unit) {
    FinanceCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Modo demonstração", style = MaterialTheme.typography.titleMedium)
                Text("Explore três meses com dados fictícios.", style = MaterialTheme.typography.bodyMedium)
            }
            Switch(checked = DemoEnvironment.active,
                onCheckedChange = { enabled -> if (enabled) onStart() else onExit() })
        }
    }
}

@Composable
internal fun DemoDataUnavailable() {
    Text("Backup, restauração e exportações estão indisponíveis na demonstração.",
        style = MaterialTheme.typography.bodyMedium)
}
