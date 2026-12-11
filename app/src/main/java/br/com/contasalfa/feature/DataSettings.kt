package br.com.contasalfa.feature

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.backup.BackupRepository
import br.com.contasalfa.backup.DataResetScope
import br.com.contasalfa.backup.AppStorageUsage
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import br.com.contasalfa.backup.ValidatedBackup
import br.com.contasalfa.backup.AutomaticFrequency
import br.com.contasalfa.backup.hasBackupFolderAccess
import br.com.contasalfa.backup.setAutomaticBackupFolder
import br.com.contasalfa.data.DATABASE_SCHEMA
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@Composable
internal fun DataSettings(backups: BackupRepository, onOpenExports: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lastBackup by backups.lastBackup.collectAsStateWithLifecycle()
    val folder by backups.backupFolder.collectAsStateWithLifecycle()
    val automatic by backups.automatic.options.collectAsStateWithLifecycle()
    val history by backups.automatic.history.collectAsStateWithLifecycle()
    var showHistory by remember { mutableStateOf(false) }
    var showRetention by remember { mutableStateOf(false) }
    var copies by remember { mutableStateOf("") }
    var diagnostic by remember { mutableStateOf<List<String>?>(null) }
    var confirmCacheCleanup by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<ValidatedBackup?>(null) }
    var replace by remember { mutableStateOf(false) }
    var resetName by rememberSaveable { mutableStateOf<String?>(null) }
    var usage by remember { mutableStateOf<AppStorageUsage?>(null) }
    LaunchedEffect(backups, busy) {
        if (!busy) usage = try { backups.storageUsage() } catch (_: java.io.IOException) { null }
    }

    fun run(failure: String, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = ""
        failed = false
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failed = true
                message = failure
            } finally {
                busy = false
            }
        }
    }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) run("Não foi possível gravar o ZIP no destino escolhido.") {
            backups.export(uri)
            message = "Backup exportado."
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) run("Backup inválido, corrompido ou incompatível. Seus dados foram mantidos.") {
            replace = false
            preview = backups.preview(uri)
        }
    }
    val exportDiagnostic = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val report = diagnostic
        if (uri != null && report != null) run("Não foi possível exportar o diagnóstico.") {
            withContext(Dispatchers.IO) {
                checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).bufferedWriter(Charsets.UTF_8).use {
                    it.appendLine("Arcanum · Diagnóstico local")
                    it.appendLine("Android API ${android.os.Build.VERSION.SDK_INT}")
                    report.forEach { line -> it.appendLine(line) }
                }
            }
            diagnostic = null
            message = "Diagnóstico exportado."
        }
    }
    val chooseFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) run("A pasta não concedeu permissão permanente de gravação.") {
            setAutomaticBackupFolder(context, backups, uri)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val colors = MaterialTheme.colorScheme
        val last = if (lastBackup == 0L) "Nenhum backup" else Instant.ofEpochMilli(lastBackup)
            .atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = colors.tertiaryContainer,
            contentColor = colors.onTertiaryContainer,
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Último backup", style = MaterialTheme.typography.labelLarge)
                Text(last, style = MaterialTheme.typography.titleLarge)
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotBlank()) Text(message, color = if (failed) colors.error else colors.onSurface)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { export.launch("Arcanum-${LocalDate.now()}.zip") },
                enabled = !busy, modifier = Modifier.weight(1f)) { Text("Exportar ZIP") }
            OutlinedButton(onClick = { import.launch(arrayOf("*/*")) },
                enabled = !busy, modifier = Modifier.weight(1f)) { Text("Importar ZIP") }
        }
        FinanceCard {
            Text("O que entra no backup", style = MaterialTheme.typography.titleMedium)
            Text("Finanças e lançamentos, compras e coleções, cenários, preferências e mídias do Kyu.")
            Text("O ZIP contém seus dados financeiros. Escolha um destino privado.",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        FinanceCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Backup automático", Modifier.weight(1f))
                Switch(checked = folder != null, enabled = !busy, onCheckedChange = { enabled ->
                    if (enabled) chooseFolder.launch(folder?.let(Uri::parse))
                    else run("Não foi possível desativar o agendamento.") { setAutomaticBackupFolder(context, backups, null) }
                })
            }
            if (folder != null) {
                if (folder?.let { context.hasBackupFolderAccess(Uri.parse(it)) } == false) {
                    Text("A pasta perdeu a permissão. Selecione a pasta novamente.", color = MaterialTheme.colorScheme.error)
                }
                AlfaSegments(AutomaticFrequency.entries.map { it.label }, automatic.frequency.ordinal, !busy) {
                    val frequency = AutomaticFrequency.entries[it]
                    run("Não foi possível salvar a frequência.") { backups.automatic.setOptions(frequency, automatic.retention) }
                }
                Text("Próxima data elegível · ${automatic.due.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}")
                TextButton(onClick = { chooseFolder.launch(folder?.let(Uri::parse)) }, enabled = !busy) {
                    Text("Trocar pasta")
                }
                TextButton(onClick = { copies = automatic.retention.toString(); showRetention = true }, enabled = !busy) {
                    Text("Retenção · ${automatic.retention} cópias gerenciadas")
                }
            }
        }
        FinanceCard {
            Text("Histórico", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { showHistory = true }) { Text("Histórico de backup") }
        }
        if (onOpenExports != null) {
            TextButton(enabled = !busy, onClick = onOpenExports) { Text("Exportações CSV e PDF no Extrato") }
        }
        SectionCard {
            Text("Gerenciar dados", style = MaterialTheme.typography.titleMedium)
            usage?.let { storage ->
                val colors = MaterialTheme.colorScheme
                val entries = listOf(Triple("Banco local", storage.database, colors.primary),
                    Triple("Arquivos do aplicativo", storage.files, colors.tertiary),
                    Triple("Cache", storage.cache, colors.secondary))
                val total = entries.sumOf { it.second }
                if (total > 0) Row(Modifier.fillMaxWidth().height(10.dp)) {
                    entries.forEach { (_, bytes, color) ->
                        if (bytes > 0) Box(Modifier.weight((bytes.toDouble() / total).toFloat()).fillMaxHeight().background(color))
                    }
                }
                entries.forEach { (label, bytes, _) ->
                    OverviewLine(label, "", android.text.format.Formatter.formatShortFileSize(context, bytes))
                }
            }
            TextButton(enabled = !busy, onClick = { confirmCacheCleanup = true }) { Text("Limpar cache") }
            DataResetScope.entries.forEach { choice ->
                TextButton(enabled = !busy, onClick = { resetName = choice.name }) { Text(choice.label) }
            }
        }
        TextButton(enabled = !busy, onClick = {
            run("Não foi possível verificar a integridade local.") {
                val integrity = backups.storageIntegrity()
                diagnostic = listOf(
                    "Versão do banco: $DATABASE_SCHEMA",
                    if (integrity) "Integridade da base: verificação SQLite aprovada." else "Integridade da base: SQLite encontrou inconsistências.",
                    if (backups.hasInterruptedRestore()) "Recuperação de importação pendente." else "Nenhuma recuperação de importação pendente.",
                    when (val uri = folder) {
                        null -> "Cópia automática desativada."
                        else -> if (context.hasBackupFolderAccess(Uri.parse(uri))) "Pasta automática autorizada."
                            else "Pasta automática sem permissão."
                    },
                )
            }
        }) { Text("Diagnóstico local") }
    }

    if (showHistory) AlertDialog(onDismissRequest = { showHistory = false },
        title = { Text("Histórico de backup") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                if (history.isEmpty()) Text("Nenhuma operação registrada.")
                val dates = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault())
                history.forEach { entry ->
                    Text("${dates.format(Instant.ofEpochMilli(entry.dateMillis))} · ${entry.kind.label}")
                }
            }
        }, confirmButton = { TextButton(onClick = { showHistory = false }) { Text("Fechar") } })
    if (showRetention) AlertDialog(onDismissRequest = { if (!busy) showRetention = false },
        title = { Text("Retenção automática") },
        text = {
            Column {
                Text("A limpeza considera as cópias gerenciadas nessa pasta. Exporte um ZIP manual para guardar uma cópia avulsa.")
                OutlinedTextField(copies, { copies = it.filter(Char::isDigit).take(2) },
                    label = { Text("Quantidade de 1 a 30") }, singleLine = true)
            }
        },
        confirmButton = {
            val retention = copies.toIntOrNull()?.takeIf { it in 1..30 }
            TextButton(enabled = !busy && retention != null, onClick = {
                run("Não foi possível salvar a retenção.") {
                    backups.automatic.setOptions(automatic.frequency, checkNotNull(retention))
                    showRetention = false
                }
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = { showRetention = false }) { Text("Cancelar") } })
    if (confirmCacheCleanup) AlertDialog(onDismissRequest = { confirmCacheCleanup = false },
        title = { Text("Limpar cache?") },
        text = { Text("Remove arquivos do cache com mais de 24 horas.") },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                confirmCacheCleanup = false
                run("Não foi possível limpar o cache de importação.") {
                    val removed = backups.clearRecreatableCache()
                    message = if (removed == 0) "Nenhum arquivo temporário antigo." else "Arquivos temporários removidos: $removed."
                }
            }) { Text("Limpar") }
        },
        dismissButton = { TextButton(onClick = { confirmCacheCleanup = false }) { Text("Cancelar") } })

    resetName?.let { name ->
        val reset = DataResetScope.valueOf(name)
        AlertDialog(
            onDismissRequest = { if (!busy) resetName = null },
            title = { Text(reset.label) },
            text = {
                Column {
                    Text(reset.details)
                    TextButton(enabled = !busy, onClick = { export.launch("Arcanum-${LocalDate.now()}.zip") }) {
                        Text("Criar backup antes")
                    }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (message.isNotBlank()) Text(message, color = if (failed) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface)
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    run("Não foi possível concluir a redefinição.") {
                        backups.resetData(reset)
                        resetName = null
                        message = "Redefinição concluída."
                    }
                }) { Text("Confirmar redefinição", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { resetName = null }) { Text("Cancelar") } },
        )
    }

    diagnostic?.let { results ->
        AlertDialog(onDismissRequest = { diagnostic = null }, title = { Text("Diagnóstico local") },
            text = { Column { results.forEach { Text(it) } } },
            confirmButton = {
                TextButton(enabled = !busy, onClick = { exportDiagnostic.launch("arcanum-diagnostico.txt") }) { Text("Exportar diagnóstico") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { diagnostic = null }) { Text("Fechar") } })
    }

    preview?.let { file ->
        ArcanumSheet(
            onDismissRequest = { if (!busy) preview = null },
            title = { Text("Importar backup") },
            text = {
                val summary = file.summary
                Text("${summary.transactions} lançamentos · ${summary.fixed} fixos · ${summary.cards} cartões")
                Text("${summary.shopping} itens de lista · ${summary.images} imagens do Gojo · esquema ${summary.schema}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AlfaSegments(listOf("Mesclar", "Substituir tudo"), if (replace) 1 else 0, !busy) { replace = it == 1 }
                Text(
                    if (replace) "Substitui os dados e as imagens atuais pelo conteúdo do ZIP."
                    else "Mantém os dados locais quando houver conflito e acrescenta os registros do backup.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (failed) Text(message, color = MaterialTheme.colorScheme.error)
            },
            confirmButton = {
                SheetButton(enabled = !busy, destructive = replace, onClick = {
                    run("A restauração falhou. Seus dados foram mantidos.") {
                        backups.restore(file, replace)
                        message = "Backup restaurado."
                        preview = null
                    }
                }) { Text(if (replace) "Substituir e restaurar" else "Mesclar e restaurar") }
            },
            dismissButton = { TextButton(onClick = { preview = null }, enabled = !busy) { Text("Cancelar") } },
        )
    }
}
