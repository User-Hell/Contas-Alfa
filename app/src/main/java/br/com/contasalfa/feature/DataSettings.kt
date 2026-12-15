package br.com.contasalfa.feature

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.lerp
import br.com.contasalfa.app.incomeAccent
import br.com.contasalfa.app.readableOn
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
internal fun DataSettings(backups: BackupRepository, storageScreen: Boolean = false, onOpenExports: (() -> Unit)? = null) =
    ReferenceTheme(if (storageScreen) ReferencePalette.VIOLET else null) {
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
    var confirmFinancialReset by rememberSaveable { mutableStateOf(false) }
    var usage by remember { mutableStateOf<AppStorageUsage?>(null) }
    LaunchedEffect(backups, busy) {
        if (storageScreen && !busy) usage = try { backups.storageUsage() } catch (_: java.io.IOException) { null }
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
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotBlank()) Text(message, color = if (failed) colors.error else colors.onSurface)
        if (!storageScreen) {
            val verified = incomeAccent()
            val verifiedBackground = lerp(colors.surface, verified, 0.17f)
            val verifiedText = readableOn(verifiedBackground)
            val last = if (lastBackup == 0L) "Nenhum backup" else Instant.ofEpochMilli(lastBackup)
                .atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                color = verifiedBackground, contentColor = verifiedText) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Último backup", style = MaterialTheme.typography.titleMedium)
                            Text(last, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (lastBackup != 0L) Icon(Icons.Default.Check, contentDescription = null, tint = verified)
                    }
                    Text("Arquivo ZIP com finanças, compras, metas, cenários e personalizações.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BackupAction("Criar backup", "Arquivo ZIP", Icons.Default.KeyboardArrowUp, !busy,
                    Modifier.weight(1f)) { export.launch("Arcanum-${br.com.contasalfa.DemoEnvironment.today()}.zip") }
                BackupAction("Restaurar", "De um ZIP", Icons.Default.KeyboardArrowDown, !busy,
                    Modifier.weight(1f)) { import.launch(arrayOf("*/*")) }
            }
            DataPanel("Backup automático") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (folder == null) "Desativado" else "Ativado", style = MaterialTheme.typography.titleSmall)
                        Text(if (folder == null) "Escolha uma pasta para agendar cópias."
                            else automatic.frequency.label,
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    Switch(checked = folder != null, enabled = !busy, onCheckedChange = { enabled ->
                        if (enabled) chooseFolder.launch(folder?.let(Uri::parse))
                        else run("Não foi possível desativar o agendamento.") { setAutomaticBackupFolder(context, backups, null) }
                    })
                }
                if (folder != null) {
                    if (folder?.let { context.hasBackupFolderAccess(Uri.parse(it)) } == false) {
                        Surface(color = colors.errorContainer, contentColor = colors.onErrorContainer,
                            shape = MaterialTheme.shapes.medium) {
                            Text("Acesso à pasta revogado. Escolha a pasta novamente.", Modifier.padding(12.dp))
                        }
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
            DataPanel("O que entra no backup") {
                val sections = listOf("Finanças e lançamentos", "Compras e coleções", "Metas e reserva",
                    "Cenários do simulador", "Preferências e layouts", "Mídias e frases do Kyu")
                sections.forEachIndexed { index, label ->
                    if (index != 0) HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f))
                        Icon(Icons.Default.Check, contentDescription = null, tint = verified)
                    }
                }
            }
            DataPanel("Histórico") {
                val dates = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault())
                if (history.isEmpty()) Text("Nenhuma operação registrada.")
                history.take(3).forEach { entry ->
                    HorizontalDivider()
                    BackupHistoryRow(entry.kind.label, dates.format(Instant.ofEpochMilli(entry.dateMillis)))
                }
                if (history.size > 3) TextButton(onClick = { showHistory = true }) { Text("Histórico de backup") }
            }
        } else {
            DataPanel("Armazenamento") {
                if (usage == null) Text("Armazenamento indisponível.")
                usage?.let { storage ->
                    val colors = MaterialTheme.colorScheme
                    val entries = listOf(Triple("Banco local", storage.database, colors.primary),
                        Triple("Arquivos do aplicativo", storage.files, colors.tertiary),
                        Triple("Cache", storage.cache, colors.secondary))
                    val total = entries.sumOf { it.second }
                    Text(android.text.format.Formatter.formatShortFileSize(context, total),
                        style = MaterialTheme.typography.headlineSmall)
                    if (total > 0) Row(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape)) {
                        entries.forEach { (_, bytes, color) ->
                            if (bytes > 0) Box(Modifier.weight((bytes.toDouble() / total).toFloat()).fillMaxHeight().background(color))
                        }
                    }
                    entries.forEach { (label, bytes, color) ->
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                            Text(label, Modifier.weight(1f))
                            Text(android.text.format.Formatter.formatShortFileSize(context, bytes))
                        }
                    }
                }
            }
            if (onOpenExports != null) DataPanel("Exportar") {
                DataAction("Exportações CSV e PDF no Extrato", !busy, onClick = onOpenExports)
            }
            DataPanel("Gerenciar dados") {
                DataAction("Limpar cache", !busy) { confirmCacheCleanup = true }
                DataResetScope.entries.forEach { choice ->
                    DataAction(choice.label, !busy, destructive = true) {
                        confirmFinancialReset = false
                        resetName = choice.name
                    }
                }
            }
            DataPanel("Diagnóstico técnico") {
                DataAction("Diagnóstico local", !busy) {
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
                }
            }
        }
    }

    if (showHistory) ArcanumSheet(onDismissRequest = { showHistory = false },
        title = { Text("Histórico de backup") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                if (history.isEmpty()) Text("Nenhuma operação registrada.")
                val dates = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault())
                history.forEach { entry ->
                    BackupHistoryRow(entry.kind.label, dates.format(Instant.ofEpochMilli(entry.dateMillis)))
                }
            }
        }, confirmButton = { SheetButton(onClick = { showHistory = false }) { Text("Fechar") } })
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
        val financial = reset != DataResetScope.PREFERENCES
        val finalStep = !financial || confirmFinancialReset
        val closeReset = { resetName = null; confirmFinancialReset = false }
        AlertDialog(
            onDismissRequest = { if (!busy) closeReset() },
            title = { Text(if (financial && finalStep) "Confirmar exclusão dos dados?" else reset.label) },
            text = {
                Column {
                    Text(reset.details)
                    if (financial && finalStep) Text("Confirmação final. Para recuperar os dados depois, será necessário restaurar um backup.")
                    TextButton(enabled = !busy, onClick = { export.launch("Arcanum-${br.com.contasalfa.DemoEnvironment.today()}.zip") }) {
                        Text("Criar backup antes")
                    }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (message.isNotBlank()) Text(message, color = if (failed) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface)
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    if (!finalStep) confirmFinancialReset = true
                    else run("Não foi possível concluir a redefinição.") {
                        backups.resetData(reset)
                        closeReset()
                        message = "Redefinição concluída."
                    }
                }) { Text(when {
                    !finalStep -> "Continuar"
                    financial -> "Apagar dados"
                    else -> "Confirmar redefinição"
                }, color = if (finalStep) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = closeReset) { Text("Cancelar") } },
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
            title = { Text("Restaurar backup") },
            text = {
                val summary = file.summary
                val validTone = lerp(MaterialTheme.colorScheme.surface, incomeAccent(), 0.17f)
                Surface(Modifier.fillMaxWidth(), color = validTone, contentColor = readableOn(validTone),
                    shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Arquivo válido", style = MaterialTheme.typography.titleMedium)
                        Text("Integridade e versão conferidas.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text("Resumo do arquivo", style = MaterialTheme.typography.titleMedium)
                DataPanel("Conteúdo validado") {
                    listOf(
                        "Lançamentos" to summary.transactions,
                        "Fixos" to summary.fixed,
                        "Cartões" to summary.cards,
                        "Itens de lista" to summary.shopping,
                        "Imagens do Kyu" to summary.images,
                    ).forEach { (label, count) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                            Text(count.toString(), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Text("Esquema ${summary.schema}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AlfaSegments(listOf("Mesclar", "Substituir tudo"), if (replace) 1 else 0, !busy) { replace = it == 1 }
                Text(
                    if (replace) "Substitui os dados e as imagens atuais pelo conteúdo do ZIP."
                    else "Mantém os dados locais quando houver conflito e acrescenta os registros do backup.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                TextButton(enabled = !busy, onClick = { export.launch("Arcanum-${br.com.contasalfa.DemoEnvironment.today()}.zip") }) {
                    Text("Criar backup antes")
                }
                if (message.isNotBlank()) Text(message, color = if (failed) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface)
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

@Composable
private fun BackupAction(
    title: String, supporting: String, icon: ImageVector, enabled: Boolean, modifier: Modifier,
    onClick: () -> Unit,
) {
    Surface(onClick = onClick, enabled = enabled, modifier = modifier,
        shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp),
                        tint = MaterialTheme.colorScheme.primary)
                }
            }
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(supporting, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DataPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun BackupHistoryRow(action: String, date: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(action, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Text(date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


@Composable
private fun DataAction(label: String, enabled: Boolean, destructive: Boolean = false, onClick: () -> Unit) {
    androidx.compose.material3.Surface(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            androidx.compose.material3.Icon(br.com.contasalfa.app.ArcanumLineIcons.Settings, null,
                Modifier.padding(end = 10.dp).size(20.dp), tint = tint)
            Text(label, Modifier.weight(1f), color = tint)
            Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
