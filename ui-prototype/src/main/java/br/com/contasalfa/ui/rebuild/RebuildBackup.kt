package br.com.contasalfa.ui.rebuild

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun DemoBackup(data: Boolean, back: () -> Unit, open: (String) -> Unit) {
    var copies by remember { mutableStateOf(listOf("Hoje, 09:12 · manual" to "2,4 MB", "01 dez, 03:00 · automático" to "2,3 MB")) }
    var automatic by remember { mutableStateOf(true) }
    var frequency by remember { mutableIntStateOf(1) }
    var retention by remember { mutableIntStateOf(5) }
    var cache by remember { mutableStateOf(300L) }
    var dialog by remember { mutableStateOf("") }
    var restore by remember { mutableStateOf(false) }
    var safety by remember { mutableStateOf(true) }
    var issue by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    val contents = listOf("Finanças e lançamentos", "Compras e coleções", "Metas e reserva",
        "Cenários do simulador", "Preferências e layouts", "Mídias e frases do Kyu")
    RebuildScroll {
        RebuildTitle(if (data) "Dados e aplicativo" else "Backup e restauração", back)
        if (note.isNotEmpty()) Plate { Text(note) }
        if (!data) {
            Plate(Color(0xFF1D302C)) {
                Text("Último backup", color = Income)
                Text(copies.first().first.substringBefore(" ·"), color = Ink, style = MaterialTheme.typography.titleLarge)
                Text(copies.first().second, color = Muted)
                Text("Finanças, compras, metas, cenários e preferências.", color = Ink)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).clickable {
                    copies = listOf("Agora · manual" to "2,4 MB") + copies; note = "Backup demonstrativo criado."
                }) { Plate { Text("↓", color = Accent); Text("Criar backup"); Text("Arquivo ZIP", color = Muted) } }
                Box(Modifier.weight(1f).clickable { restore = true }) {
                    Plate { Text("↑", color = Accent); Text("Restaurar"); Text("De um ZIP", color = Muted) }
                }
            }
            Plate { Text("O que entra no backup", style = MaterialTheme.typography.titleMedium)
                contents.forEach { LineItem(it, "✓", Income) } }
            Plate {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Backup automático", Modifier.weight(1f)); Switch(automatic, { automatic = it })
                }
                if (automatic) {
                    RebuildPills(listOf("Diário", "Semanal", "Mensal"), frequency) { frequency = it }
                    RouteRow("Pasta Documentos/Arcanum") { issue = !issue }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Manter $retention cópias", Modifier.weight(1f))
                        TextButton(onClick = { retention = (retention - 1).coerceAtLeast(1) }) { Text("−") }
                        TextButton(onClick = { retention = (retention + 1).coerceAtMost(12) }) { Text("+") }
                    }
                    Text("O Android decide o horário exato.", color = Muted)
                }
            }
            if (issue) Plate { Text("Acesso à pasta revogado", color = Warning); Text("O último backup automático falhou.")
                RouteRow("Escolher a pasta novamente") { issue = false; note = "Pasta restaurada na demonstração." } }
            Plate { Text("Histórico", style = MaterialTheme.typography.titleMedium)
                copies.take(retention).forEach { (time, size) -> LineItem(time, size) } }
            RouteRow("Dados e aplicativo") { open("Dados e aplicativo") }
        } else {
            Plate {
                Text("Armazenamento", style = MaterialTheme.typography.titleMedium)
                Text(if (cache > 0) "3,1 MB" else "2,8 MB", style = MaterialTheme.typography.headlineMedium)
                Segments(listOf(1400, 900, 500, cache), listOf(Accent, Expense, Income, Warning))
                LineItem("Dados", "1,4 MB"); LineItem("Mídias", "0,9 MB"); LineItem("Backups", "0,5 MB")
                LineItem("Cache", if (cache > 0) "0,3 MB" else "0 MB")
            }
            Plate { Text("Exportar"); RouteRow("Exportar CSV") { note = "Exportação CSV demonstrativa." }
                RouteRow("Exportar PDF") { note = "Exportação PDF demonstrativa." }; Text("Exportações não substituem o backup.", color = Muted) }
            Plate {
                Text("Gerenciar dados")
                RouteRow("Limpar cache") { cache = 0; note = "Cache demonstrativo limpo." }
                RouteRow("Redefinir preferências") { dialog = "Redefinir preferências" }
                RouteRow("Apagar dados financeiros") { dialog = "Apagar dados financeiros" }
            }
            Plate {
                Text("Diagnóstico técnico")
                listOf("Verificar integridade", "Relatório sem dados pessoais", "Informações do sistema", "Novidades", "Licenças").forEach {
                    RouteRow(it) { note = "$it · protótipo local" }
                }
            }
        }
    }
    if (restore) ModalBottomSheet(onDismissRequest = { restore = false }) {
        Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Restaurar backup", style = MaterialTheme.typography.titleLarge)
            Plate { Text("Arquivo válido", color = Income); Text("Integridade, versão e referências conferidas") }
            Plate { Text("Resumo do arquivo"); LineItem("Criado em", "01 dez 2026"); LineItem("Lançamentos", "412")
                LineItem("Metas e reserva", "4"); LineItem("Cenários", "2"); LineItem("Mídias", "12 arquivos") }
            Text("A restauração substitui a demonstração atual.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(safety, { safety = it }); Text("Fazer backup dos dados atuais antes")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { restore = false }, modifier = Modifier.weight(1f)) { Text("Cancelar") }
                Button(onClick = { restore = false; note = "Restauração demonstrativa concluída." }, modifier = Modifier.weight(1f)) { Text("Restaurar") }
            }
        }
    }
    if (dialog.isNotEmpty()) AlertDialog(
        onDismissRequest = { dialog = "" },
        title = { Text(dialog) },
        text = { Column {
            Text(if (dialog.startsWith("Apagar")) "Lançamentos, compras, metas, reserva e cenários da demonstração serão removidos."
                else "As preferências da demonstração voltarão aos padrões.")
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(safety, { safety = it }); Text("Fazer backup antes") }
        } },
        confirmButton = { TextButton(onClick = { note = "Operação demonstrativa confirmada."; dialog = "" }) { Text("Confirmar", color = Expense) } },
        dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancelar") } })
}
