package br.com.contasalfa.feature

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import android.net.Uri
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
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
import br.com.contasalfa.app.ArcanumLineIcons
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.backup.BackupRepository
import br.com.contasalfa.backup.BackupHistoryKind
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
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var showRetention by rememberSaveable { mutableStateOf(false) }
    var copies by rememberSaveable { mutableStateOf("") }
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
            val verifiedBackground = if (lastBackup == 0L) colors.surfaceContainerHigh else lerp(colors.surface, verified, 0.17f)
            val verifiedText = readableOn(verifiedBackground)
            val last = if (lastBackup == 0L) "Nenhum backup" else Instant.ofEpochMilli(lastBackup)
                .atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                color = verifiedBackground, contentColor = verifiedText) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Último backup", style = MaterialTheme.typography.labelMedium, color = verifiedText)
                            Text(last, style = MaterialTheme.typography.titleMedium)
                        }
                        if (lastBackup != 0L) Icon(Icons.Default.Check, contentDescription = null, tint = verified)
                    }
                    Text("Inclui finanças, compras, metas, reserva, cenários e mídias Kyu.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BackupAction("Criar backup", "Exportar para um arquivo ZIP", Icons.Default.KeyboardArrowUp, !busy,
                    Modifier.fillMaxWidth()) { export.launch("Arcanum-${br.com.contasalfa.DemoEnvironment.today()}.zip") }
                BackupAction("Restaurar", "Revisar um ZIP antes de importar", Icons.Default.KeyboardArrowDown, !busy,
                    Modifier.fillMaxWidth()) { import.launch(arrayOf("*/*")) }
            }
            DataPanel("Backup automático") {
                val revoked = folder?.let { !context.hasBackupFolderAccess(Uri.parse(it)) } == true
                val status = when {
                    folder == null -> "Desativado"
                    revoked -> "Pasta sem acesso"
                    else -> "Ativado"
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(status, style = MaterialTheme.typography.titleSmall,
                            color = if (revoked) colors.error else colors.onSurface)
                        Text(if (folder == null) "Escolha uma pasta para agendar cópias."
                            else automatic.frequency.label,
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    Switch(checked = folder != null, modifier = Modifier.semantics {
                        contentDescription = "Agendamento de backup"
                        stateDescription = status
                    }, enabled = !busy, onCheckedChange = { enabled ->
                        if (enabled) chooseFolder.launch(folder?.let(Uri::parse))
                        else run("Não foi possível desativar o agendamento.") { setAutomaticBackupFolder(context, backups, null) }
                    })
                }
                if (folder != null) {
                    if (revoked) {
                        ReadingNote("Escolha a pasta novamente para permitir a gravação das cópias.", warning = true)
                        SheetButton(onClick = { chooseFolder.launch(folder?.let(Uri::parse)) }, enabled = !busy) {
                            Text("Escolher pasta novamente")
                        }
                    }
                    HorizontalDivider()
                    FormLabel("Frequência", ArcanumLineIcons.Calendar)
                    AlfaSegments(AutomaticFrequency.entries.map { it.label }, automatic.frequency.ordinal, !busy) {
                        val frequency = AutomaticFrequency.entries[it]
                        run("Não foi possível salvar a frequência.") { backups.automatic.setOptions(frequency, automatic.retention) }
                    }
                    AmountLine("Próxima data elegível", automatic.due.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                        if (revoked) "Depende de acesso à pasta" else automatic.frequency.label)
                    if (!revoked) ContextAction(modifier = Modifier.fillMaxWidth(), onClick = { chooseFolder.launch(folder?.let(Uri::parse)) }, enabled = !busy) {
                        Text("Trocar pasta")
                    }
                    ContextAction(modifier = Modifier.fillMaxWidth(), onClick = { copies = automatic.retention.toString(); showRetention = true }, enabled = !busy) {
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
                    BackupHistoryRow(entry.kind, dates.format(Instant.ofEpochMilli(entry.dateMillis)))
                }
                if (history.size > 3) ContextAction(modifier = Modifier.fillMaxWidth(), onClick = { showHistory = true }) { Text("Histórico de backup") }
            }
        } else {
            DataPanel("Armazenamento") {
                if (usage == null) Text("Armazenamento indisponível.")
                usage?.let { storage ->
                    val colors = MaterialTheme.colorScheme
                    val entries = listOf(Triple("Banco local", storage.database, colors.primary),
                        Triple("Arquivos do aplicativo", storage.files, androidx.compose.ui.graphics.Color(0xFF8463E6)),
                        Triple("Cache", storage.cache, androidx.compose.ui.graphics.Color(0xFFD49429)))
                    val total = entries.sumOf { it.second }
                    Text(android.text.format.Formatter.formatShortFileSize(context, total),
                        style = MaterialTheme.typography.headlineSmall)
                    if (total > 0) Row(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape)) {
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
            DataPanel("Gerenciar dados") {
                if (onOpenExports != null) {
                    DataAction("Exportações CSV e PDF no Extrato", !busy, onClick = onOpenExports)
                    HorizontalDivider()
                }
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
                HorizontalDivider()
                DataAction("Limpar cache", !busy) { confirmCacheCleanup = true }
            }
            DataPanel("Redefinição") {
                ReadingNote("Revise o que será removido antes de confirmar.", warning = true)
                DataResetScope.entries.forEach { choice ->
                    HorizontalDivider()
                    DataAction(choice.label, !busy, destructive = true) {
                        confirmFinancialReset = false
                        resetName = choice.name
                    }
                }

            }
        }
    }

    if (showHistory) ArcanumSheet(onDismissRequest = { showHistory = false },
        title = { Text("Histórico de backup") },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (history.isEmpty()) Text("Nenhuma operação registrada.")
                val dates = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault())
                var onlyIssues by rememberSaveable { mutableStateOf(false) }
                val issues = history.filter { it.kind.requiresAttention }
                AlfaSegments(listOf("Tudo (${history.size})", "Alertas (${issues.size})"), if (onlyIssues) 1 else 0) {
                    onlyIssues = it == 1
                }
                if (onlyIssues && issues.isEmpty()) ReadingNote("Nenhum alerta no histórico.")
                (if (onlyIssues) issues else history).forEach { entry ->
                    BackupHistoryRow(entry.kind, dates.format(Instant.ofEpochMilli(entry.dateMillis)))
                }
            }
        }, confirmButton = { SheetButton(onClick = { showHistory = false }) { Text("Fechar") } })
    if (showRetention) ArcanumSheet(onDismissRequest = { if (!busy) showRetention = false },
        title = { Text("Retenção automática") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormLabel("Cópias na pasta · 1 a 30", ArcanumLineIcons.Calendar)
                val quantity = copies.toIntOrNull()
                val valid = quantity != null && quantity in 1..30
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalIconButton(enabled = !busy && valid && quantity != 1,
                        onClick = { copies = (checkNotNull(quantity) - 1).toString() }) {
                        Icon(ArcanumLineIcons.Minus, "Manter uma cópia a menos")
                    }
                    OutlinedTextField(copies, { copies = it.filter(Char::isDigit) },
                        label = { Text("Cópias") }, modifier = Modifier.weight(1f), singleLine = true,
                        enabled = !busy, isError = !valid, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                    FilledTonalIconButton(enabled = !busy && valid && quantity != 30,
                        onClick = { copies = (checkNotNull(quantity) + 1).toString() }) {
                        Icon(ArcanumLineIcons.Plus, "Manter uma cópia a mais")
                    }
                }
                if (!valid) ReadingNote("Escolha entre 1 e 30 cópias.", warning = true)
                if (quantity != automatic.retention) ContextAction(modifier = Modifier.fillMaxWidth(),
                    enabled = !busy, onClick = { copies = automatic.retention.toString() }) {
                    Text("Manter configuração atual (${automatic.retention})")
                }
                ReadingNote("A limpeza considera as cópias gerenciadas nessa pasta. Exporte um ZIP manual para guardar uma cópia avulsa.")
            }
        },
        confirmButton = {
            val retention = copies.toIntOrNull()?.takeIf { it in 1..30 }
            SheetButton(enabled = !busy && retention != null, onClick = {
                run("Não foi possível salvar a retenção.") {
                    backups.automatic.setOptions(automatic.frequency, checkNotNull(retention))
                    showRetention = false
                }
            }) { Text("Salvar") }
        },
        dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = { showRetention = false }) { Text("Cancelar") } })
    if (confirmCacheCleanup) ArcanumSheet(onDismissRequest = { confirmCacheCleanup = false },
        title = { Text("Limpar cache?") },
        text = {
            FormLabel("Arquivos temporários", ArcanumLineIcons.Trash)
            ReadingNote("Remove arquivos do cache com mais de 24 horas.")
            usage?.let { ReadingNote("Cache total · ${android.text.format.Formatter.formatShortFileSize(context, it.cache)}. A limpeza pode liberar apenas parte desse espaço.") }
        },
        confirmButton = {
            SheetButton(enabled = !busy, destructive = true, onClick = {
                confirmCacheCleanup = false
                run("Não foi possível limpar o cache de importação.") {
                    val removed = backups.clearRecreatableCache()
                    message = if (removed == 0) "Nenhum arquivo temporário antigo." else "Arquivos temporários removidos: $removed."
                }
            }) { Text("Limpar") }
        },
        dismissButton = { ContextAction(onClick = { confirmCacheCleanup = false }) { Text("Cancelar") } })

    resetName?.let { name ->
        val reset = DataResetScope.valueOf(name)
        val financial = reset != DataResetScope.PREFERENCES
        val finalStep = !financial || confirmFinancialReset
        val closeReset = { resetName = null; confirmFinancialReset = false }
        ArcanumSheet(
            onDismissRequest = { if (!busy) closeReset() },
            title = { Text(if (financial && finalStep) "Confirmar exclusão dos dados?" else reset.label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FormLabel(if (financial) (if (finalStep) "2 de 2 · ${reset.label}" else "1 de 2 · Revisar alcance")
                        else "Configurações do aplicativo", ArcanumLineIcons.Sliders)
                    ReadingNote(reset.details, warning = financial)
                    if (financial && finalStep) ReadingNote("Confirmação final. Para recuperar os dados depois, será necessário restaurar um backup.",warning=true)
                    ContextAction(enabled = !busy, onClick = { export.launch("Arcanum-${br.com.contasalfa.DemoEnvironment.today()}.zip") }) {
                        Text("Criar backup antes")
                    }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (message.isNotBlank()) Text(message, color = if (failed) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface)
                }
            },
            confirmButton = {
                SheetButton(enabled = !busy, destructive = finalStep, onClick = {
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
                }) }
            },
            dismissButton = { ContextAction(enabled = !busy, onClick = closeReset) { Text("Cancelar") } },
        )
    }

    diagnostic?.let { results ->
        ArcanumSheet(onDismissRequest = { diagnostic = null }, title = { Text("Diagnóstico local") },
            text = {
                val labels = listOf("Esquema", "Integridade", "Restauração", "Pasta automática")
                results.forEachIndexed { index, value ->
                    if (index != 0) HorizontalDivider()
                    Text(labels.getOrElse(index) { "Verificação" }, style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                SheetButton(enabled = !busy, onClick = { exportDiagnostic.launch("arcanum-diagnostico.txt") }) { Text("Exportar diagnóstico") }
            },
            dismissButton = { ContextAction(enabled = !busy, onClick = { diagnostic = null }) { Text("Fechar") } })
    }

    preview?.let { file ->
        RestoreReview(file, replace, busy, message, failed, { replace = it }, { preview = null },
            { export.launch("Arcanum-${br.com.contasalfa.DemoEnvironment.today()}.zip") }) {
            val replaceAll = replace
            run("A restauração falhou. Seus dados foram mantidos.") {
                backups.restore(file, replaceAll)
                message = "Backup restaurado."
                preview = null
            }
        }
    }
}

@Composable
internal fun RestoreReview(file: ValidatedBackup, replace: Boolean, busy: Boolean, message: String, failed: Boolean,
    chooseReplace: (Boolean) -> Unit, dismiss: () -> Unit, exportFirst: () -> Unit, restore: () -> Unit) {
        ArcanumSheet(
            onDismissRequest = { if (!busy) dismiss() },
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
                DataPanel("Resumo do arquivo") {
                    listOf(
                        "Lançamentos" to summary.transactions,
                        "Fixos" to summary.fixed,
                        "Cartões" to summary.cards,
                        "Itens de lista" to summary.shopping,
                        "Imagens do Kyu" to summary.images,
                    ).forEach { (label, count) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text(count.toString(), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Text("Esquema ${summary.schema}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FormLabel("Como restaurar", ArcanumLineIcons.Swap)
                listOf(false, true).forEach { destructive ->
                    val active = replace == destructive
                    val colors = MaterialTheme.colorScheme
                    Surface(onClick = { chooseReplace(destructive) }, enabled = !busy,
                        modifier = Modifier.fillMaxWidth().semantics { selected = active },
                        shape = MaterialTheme.shapes.medium,
                        color = when {
                            !active -> colors.surfaceContainerHigh
                            destructive -> colors.errorContainer
                            else -> colors.primaryContainer
                        }) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(if (destructive) ArcanumLineIcons.Erase else ArcanumLineIcons.Plus, null)
                            Text(if (destructive) "Substituir tudo" else "Mesclar", Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall)
                            if (active) Icon(ArcanumLineIcons.Check, null)
                        }
                    }
                }
                ReadingNote(
                    if (replace) "Substitui os dados e as imagens atuais pelo conteúdo do ZIP."
                    else "Mantém os dados locais quando houver conflito e acrescenta os registros do backup.",
                    warning = replace,
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = exportFirst) {
                    Text("Criar backup antes")
                }
                if (message.isNotBlank()) Text(message, color = if (failed) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface)
            },
            confirmButton = {
                SheetButton(enabled = !busy, destructive = replace, onClick = restore) { Text(if (replace) "Substituir e restaurar" else "Mesclar e restaurar") }
            },
            dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth(), onClick = dismiss, enabled = !busy) { Text("Cancelar") } },
        )
}

@Composable
private fun BackupAction(
    title: String, supporting: String, icon: ImageVector, enabled: Boolean, modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val primary = icon == Icons.Default.KeyboardArrowUp
    Surface(onClick = onClick, enabled = enabled, modifier = modifier,
        shape = MaterialTheme.shapes.large, color = if (primary) colors.primary else colors.surfaceContainerHigh,
        contentColor = if (primary) colors.onPrimary else colors.onSurface) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(supporting, style = MaterialTheme.typography.bodySmall)
            }
            Icon(ArcanumLineIcons.ChevronRight, null, modifier = Modifier.size(18.dp))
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

private val BackupHistoryKind.requiresAttention: Boolean
    get() = this != BackupHistoryKind.MANUAL && this != BackupHistoryKind.AUTOMATIC

@Composable
private fun BackupHistoryRow(kind: BackupHistoryKind, date: String) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = CircleShape, color = if (kind.requiresAttention) colors.errorContainer else colors.primaryContainer) {
            Icon(if (kind.requiresAttention) ArcanumLineIcons.Diagnostic else ArcanumLineIcons.Check,
                null, Modifier.padding(8.dp).size(18.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(kind.label, style = MaterialTheme.typography.titleSmall)
            Text(date, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}


@Composable
private fun DataAction(label: String, enabled: Boolean, destructive: Boolean = false, onClick: () -> Unit) {
    androidx.compose.material3.Surface(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            Text(label, Modifier.weight(1f), color = tint, style = MaterialTheme.typography.bodyMedium)
            androidx.compose.material3.Icon(if(destructive)br.com.contasalfa.app.ArcanumLineIcons.Trash else br.com.contasalfa.app.ArcanumLineIcons.ChevronRight,null,tint=tint)
        }
    }
}
