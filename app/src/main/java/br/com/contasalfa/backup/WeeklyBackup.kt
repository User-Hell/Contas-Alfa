package br.com.contasalfa.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import br.com.contasalfa.ContasAlfaApplication
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

private const val WORK_NAME = "arcanum-weekly-backup"
private const val GRANT = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
private val fileDate = DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss").withZone(ZoneOffset.UTC)

internal fun scheduleAutomaticBackup(context: Context, enabled: Boolean) {
    val manager = WorkManager.getInstance(context)
    if (!enabled) manager.cancelUniqueWork(WORK_NAME)
    else manager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE,
        PeriodicWorkRequestBuilder<WeeklyBackupWorker>(1, TimeUnit.DAYS).build())
}

internal fun Context.hasBackupFolderAccess(uri: Uri): Boolean =
    contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission && it.isWritePermission }

internal fun setAutomaticBackupFolder(context: Context, backups: BackupRepository, picked: Uri?) {
    val resolver = context.contentResolver
    val previous = backups.backupFolder.value?.let(Uri::parse)
    if (picked != null) {
        resolver.takePersistableUriPermission(picked, GRANT)
        if (previous != picked) backups.automatic.start()
    }
    backups.setFolder(picked)
    scheduleAutomaticBackup(context, picked != null)
    if (previous != null && previous != picked) {
        runCatching { resolver.releasePersistableUriPermission(previous, GRANT) }
    }
}

// Keep the worker class and work key stable for already scheduled installations.
class WeeklyBackupWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val backups = (applicationContext as ContasAlfaApplication).backups
        val selected = backups.backupFolder.value?.let(Uri::parse) ?: return@withContext Result.success()
        val today = br.com.contasalfa.DemoEnvironment.today()
        val automatic = backups.automatic
        if (today < automatic.options.value.due) return@withContext Result.success()
        val directory = DocumentFile.fromTreeUri(applicationContext, selected)
        if (directory == null || !applicationContext.hasBackupFolderAccess(selected) || !directory.canWrite()) {
            automatic.record(BackupHistoryKind.FOLDER_UNAVAILABLE)
            return@withContext Result.failure()
        }
        var created: DocumentFile? = null
        try {
            val name = "Arcanum-auto-${fileDate.format(Instant.now())}-${UUID.randomUUID().toString().take(8)}"
            val destination = checkNotNull(directory.createFile("application/zip", name))
            created = destination
            applicationContext.contentResolver.openOutputStream(destination.uri, "wt").use { output ->
                backups.writeBackup(checkNotNull(output))
            }
            backups.preview(destination.uri)
            check(backups.backupFolder.value == selected.toString())
            automatic.complete(selected, destination.uri, checkNotNull(destination.name), today)
            backups.registerBackup()
            created = null
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) { runCatching { created?.delete() } }
            throw cancelled
        } catch (_: Exception) {
            runCatching { created?.delete() }
            if (runAttemptCount < 3) return@withContext Result.retry()
            automatic.record(BackupHistoryKind.FAILED)
            return@withContext Result.failure()
        }
        val cleanup = runCatching {
            val owned = automatic.ownedDocuments(selected)
            val files = directory.listFiles().filter { owned[it.uri.toString()] == it.name && it.name != null }
                .sortedByDescending { it.name }
            files.drop(automatic.options.value.retention).map { file ->
                if (file.delete()) {
                    automatic.forget(file.uri)
                    true
                } else false
            }.all { it }
        }
        if (cleanup.getOrDefault(false).not()) automatic.record(BackupHistoryKind.RETENTION_FAILED)
        Result.success()
    }
}
