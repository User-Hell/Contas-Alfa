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
private val autoName = Regex("""Arcanum-auto-(\d{8}-\d{6})-[a-f0-9]{8}(?:\.zip)?""")
private val fileDate = DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss").withZone(ZoneOffset.UTC)

internal fun setWeeklyBackup(context: Context, backups: BackupRepository, picked: Uri?) {
    val resolver = context.contentResolver
    val previous = backups.backupFolder.value?.let(Uri::parse)
    if (picked != null) {
        resolver.takePersistableUriPermission(picked, GRANT)
        val request = PeriodicWorkRequestBuilder<WeeklyBackupWorker>(7, TimeUnit.DAYS)
            .setInitialDelay(7, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request,
        )
    } else {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
    backups.setFolder(picked)
    if (previous != null && previous != picked) {
        runCatching { resolver.releasePersistableUriPermission(previous, GRANT) }
    }
}

class WeeklyBackupWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val backups = (applicationContext as ContasAlfaApplication).backups
        val selected = backups.backupFolder.value?.let(Uri::parse) ?: return@withContext Result.success()
        val directory = DocumentFile.fromTreeUri(applicationContext, selected) ?: return@withContext Result.failure()
        var created: DocumentFile? = null
        try {
            check(directory.canWrite())
            val name = "Arcanum-auto-${fileDate.format(Instant.now())}-${UUID.randomUUID().toString().take(8)}.zip"
            val destination = checkNotNull(directory.createFile("application/zip", name.removeSuffix(".zip")))
            created = destination
            backups.export(destination.uri)
            created = null
            directory.listFiles()
                .mapNotNull { file -> file.name?.takeIf(autoName::matches)?.let { it to file } }
                .sortedByDescending { it.first }
                .drop(5)
                .forEach { (_, file) -> file.delete() }
            Result.success()
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) { created?.delete() }
            throw cancelled
        } catch (_: Exception) {
            runCatching { created?.delete() }
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
