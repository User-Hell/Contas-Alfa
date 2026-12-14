package br.com.contasalfa.backup

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import java.nio.ByteBuffer
import android.net.Uri
import android.util.AtomicFile
import androidx.room.withTransaction
import br.com.contasalfa.data.ContasAlfaDatabase
import br.com.contasalfa.data.CALENDAR_PREFERENCES_KEY
import br.com.contasalfa.data.INSIGHT_HISTORY_KEY
import br.com.contasalfa.data.CalendarPreferences
import br.com.contasalfa.data.decodeCalendarPreferences
import br.com.contasalfa.mascot.MascotExpression
import br.com.contasalfa.mascot.mediaKey
import java.nio.file.Files
import br.com.contasalfa.data.PreferencesRepository
import br.com.contasalfa.data.ScenarioStore
import br.com.contasalfa.data.decodeScenarioBackup
import br.com.contasalfa.data.scenarioWriteMutex
import br.com.contasalfa.mascot.KYU_MEDIA_BYTES
import br.com.contasalfa.mascot.mascotMediaFiles
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import br.com.contasalfa.mascot.mascotMediaMutex
import br.com.contasalfa.mascot.recoverMascotDraftLocked
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val MAX_MANIFEST = 24 * 1024 * 1024
private const val MAX_IMAGE = 12 * 1024 * 1024
private const val MAX_ARCHIVE = 90 * 1024 * 1024
private val previewCacheLock = Mutex()
private val previewArchiveName = Regex("arcanum-backup-[-0-9]+\\.zip")

internal class BackupRepository(
    private val context: Context,
    private val database: ContasAlfaDatabase,
    private val settings: PreferencesRepository,
    private val scenarioStore: ScenarioStore,
    private val preparePlanning: suspend () -> Unit,
) {
    constructor(
        context: Context,
        database: ContasAlfaDatabase,
        settings: PreferencesRepository,
        preparePlanning: suspend () -> Unit,
    ) : this(context, database, settings, ScenarioStore(context), preparePlanning)

    internal val automatic = AutomaticBackupSettings(context)
    private val toolSettings = BackupToolSettings(context)
    private val recoveryFile = AtomicFile(File(context.filesDir, "restore-recovery.zip"))

    internal fun hasInterruptedRestore() = recoveryFile.baseFile.exists()

    internal suspend fun recoverInterruptedRestore() = withContext(Dispatchers.IO) {
        mascotMediaMutex.withLock { scenarioWriteMutex.withLock { recoverRestore() } }
    }

    private suspend fun recoverRestore() {
        if (!hasInterruptedRestore()) return
        val db = database.openHelper.writableDatabase
        db.execSQL("CREATE TABLE IF NOT EXISTS restore_commit_marker (id INTEGER PRIMARY KEY)")
        val committed = db.query("SELECT id FROM restore_commit_marker WHERE id = 1").use { it.moveToFirst() }
        if (!committed) {
            ZipFile(recoveryFile.baseFile).use { zip ->
                val metadata = JSONObject(zip.checkedEntry(checkNotNull(zip.getEntry(MANIFEST_ENTRY)), MAX_MANIFEST)
                    .toString(Charsets.UTF_8))
                fun values(name: String): Map<String, Any> {
                    val data = metadata.getJSONObject(name)
                    return data.keys().asSequence().associateWith(data::get)
                }
                settings.restorePreferences(values("preferences"), replace = true)
                toolSettings.restore(values("tools"), replace = true)
                metadata.optJSONObject("scenarios")?.let { scenarioStore.restoreBackupLocked(decodeScenarioBackup(it), replace = true) }
                files.forEach { (key, file) ->
                    writeImage(file, zip.getEntry(key)?.let { zip.checkedEntry(it, MAX_IMAGE) })
                }
            }
        }
        toolSettings.refresh()
        recoveryFile.delete()
    }

    private fun saveRecovery(preferences: Map<String, Any>, tools: Map<String, Any>, scenarios: JSONObject) {
        val output = recoveryFile.startWrite()
        try {
            ZipOutputStream(object : java.io.FilterOutputStream(output) {
                override fun close() = flush()
            }).use { zip ->
                with(zip) {
                    putNextEntry(ZipEntry(MANIFEST_ENTRY))
                    write(JSONObject().put("preferences", JSONObject(preferences))
                        .put("tools", JSONObject(tools)).put("scenarios", scenarios).toString().toByteArray(Charsets.UTF_8))
                    closeEntry()
                    files.filterValues(File::isFile).forEach { (key, file) ->
                        putNextEntry(ZipEntry(key))
                        write(AtomicFile(file).openRead().use { it.readLimited(MAX_IMAGE) })
                        closeEntry()
                    }
                }
            }
            recoveryFile.finishWrite(output)
        } catch (error: Exception) {
            recoveryFile.failWrite(output)
            throw error
        }
    }
    private val preferences = context.getSharedPreferences("backup_schedule", Context.MODE_PRIVATE)
    private val files = mascotMediaFiles(context)
    private val last = MutableStateFlow(preferences.getLong("last", 0))
    val lastBackup = last.asStateFlow()
    private val folder = MutableStateFlow(preferences.getString("folder", null))
    val backupFolder = folder.asStateFlow()
    val initializedAt: Long = preferences.getLong("first_run", 0).takeIf { it > 0 }
        ?: System.currentTimeMillis().also { preferences.edit().putLong("first_run", it).apply() }

    suspend fun export(uri: Uri) {
        check(!br.com.contasalfa.DemoEnvironment.active)
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri, "wt").use { output ->
                writeBackup(checkNotNull(output))
            }
        }
        registerBackup()
        automatic.record(BackupHistoryKind.MANUAL)
    }

    internal suspend fun storageUsage(): AppStorageUsage = withContext(Dispatchers.IO) {
        fun File.bytes() = walkTopDown().onEnter { !Files.isSymbolicLink(it.toPath()) }
            .filter { it.isFile && !Files.isSymbolicLink(it.toPath()) }.sumOf(File::length)
        val main = database.openHelper.databaseName?.let(context::getDatabasePath)
        val dbBytes = main?.let { it.length() + File(it.path + "-wal").length() + File(it.path + "-shm").length() } ?: 0L
        AppStorageUsage(dbBytes, context.filesDir.bytes(), context.cacheDir.bytes())
    }

    internal suspend fun clearRecreatableCache(now: Instant = Instant.now()): Int = withContext(Dispatchers.IO) {
        previewCacheLock.withLock {
            val cutoff = now.minusSeconds(86_400).toEpochMilli()
            context.cacheDir.walkTopDown().onEnter { !Files.isSymbolicLink(it.toPath()) }.count {
                it.isFile && !Files.isSymbolicLink(it.toPath()) && it.lastModified() in 1..cutoff && it.delete()
            }
        }
    }

    internal suspend fun storageIntegrity(): Boolean = withContext(Dispatchers.IO) {
        database.withTransaction {
            database.openHelper.readableDatabase.query("PRAGMA quick_check(1)").use {
                it.moveToFirst() && it.getString(0) == "ok"
            }
        }
    }

    internal suspend fun writeBackup(output: OutputStream) = withContext(Dispatchers.IO) {
        mascotMediaMutex.withLock {
            recoverMascotDraftLocked(context) { settings.committedKyuMedia() }
            preparePlanning()
            val media = files.filterValues(File::isFile).mapValues { (_, file) ->
                AtomicFile(file).openRead().use { it.readLimited(MAX_IMAGE) }
            }
            require(media.values.sumOf { it.size.toLong() } <= KYU_MEDIA_BYTES) { "Limite de tamanho das mídias excedido." }
            val manifest = database.withTransaction {
                database.openHelper.readableDatabase.backupManifest(settings.backupPreferences(), media, toolSettings.snapshot())
            }.put("createdAt", Instant.now().toString()).put("scenarios", scenarioStore.backupSnapshot())
            val json = manifest.toString().toByteArray(Charsets.UTF_8)
            require(json.size <= MAX_MANIFEST) { "Arquivo de dados muito grande." }
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                zip.write(json)
                zip.closeEntry()
                media.forEach { (name, bytes) ->
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(bytes)
                    zip.closeEntry()
                }
            }
        }
    }

    suspend fun preview(uri: Uri): ValidatedBackup = withContext(Dispatchers.IO) {
        check(!br.com.contasalfa.DemoEnvironment.active)
        context.contentResolver.openInputStream(uri).use { input -> readBackup(checkNotNull(input)) }
    }

    internal suspend fun clearStaleBackupCache(now: Instant = Instant.now()): Int = withContext(Dispatchers.IO) {
        previewCacheLock.withLock {
            val cutoff = now.minusSeconds(86_400).toEpochMilli()
            context.cacheDir.listFiles().orEmpty().count { candidate ->
                candidate.isFile && previewArchiveName.matches(candidate.name) &&
                    candidate.lastModified() in 1..cutoff && candidate.delete()
            }
        }
    }

    internal suspend fun readBackup(input: InputStream): ValidatedBackup = withContext(Dispatchers.IO) {
        previewCacheLock.withLock { readPreviewArchive(input) }
    }

    private suspend fun readPreviewArchive(input: InputStream): ValidatedBackup {
        val temporary = File.createTempFile("arcanum-backup-", ".zip", context.cacheDir)
        try {
            temporary.outputStream().use { output -> input.copyLimited(output, MAX_ARCHIVE) }
            val (manifest, media) = ZipFile(temporary).use { zip ->
                val entries = zip.entries().toList()
                require(entries.size in 1..files.size + 1)
                require(entries.map { it.name }.toSet().size == entries.size)
                require(entries.all { !it.isDirectory && (it.name == MANIFEST_ENTRY || it.name in files) })
                var imageBytes = 0
                val images = entries.filterNot { it.name == MANIFEST_ENTRY }.associate { entry ->
                    val bytes = zip.checkedEntry(entry, MAX_IMAGE)
                    imageBytes += bytes.size
                    require(imageBytes <= KYU_MEDIA_BYTES)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    require(bounds.outWidth in 1..4096 && bounds.outHeight in 1..4096)
                    if (bounds.outMimeType == "image/gif") validateGifBlocks(bytes)
                    if (Build.VERSION.SDK_INT >= 28) {
                        ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, _, _ ->
                            decoder.setOnPartialImageListener { false }
                        }
                    } else {
                        requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)).recycle()
                    }
                    entry.name to bytes
                }
                val json = zip.checkedEntry(checkNotNull(zip.getEntry(MANIFEST_ENTRY)), MAX_MANIFEST)
                JSONObject(json.toString(Charsets.UTF_8)) to images
            }
            return database.withTransaction { validateManifest(database.openHelper.readableDatabase, manifest, media) }
        } finally {
            temporary.delete()
        }
    }

    private val restoreRunning = MutableStateFlow(false)
    internal val restoring = restoreRunning.asStateFlow()

    suspend fun restore(backup: ValidatedBackup, replace: Boolean) = guardedChange {
        check(!br.com.contasalfa.DemoEnvironment.active)
        val mergedMediaBytes = files.entries.sumOf { (key, file) ->
            if (!replace && file.isFile) file.length() else backup.media[key]?.size?.toLong() ?: 0L
        }
        require(mergedMediaBytes <= KYU_MEDIA_BYTES) { "As mídias combinadas excedem o limite de 60 MB." }
        changeRecoverably { db ->
            restoreTables(db, backup, replace)
            settings.restorePreferences(backup.preferences, replace)
            backup.toolPreferences?.let { toolSettings.restore(it, replace) }
            backup.scenarios?.let { scenarioStore.restoreBackupLocked(it, replace) }
            files.forEach { (key, file) ->
                val incoming = backup.media[key]
                if (replace || incoming != null && !file.exists()) writeImage(file, incoming)
            }
        }
    }

    internal suspend fun resetData(scope: DataResetScope) = guardedChange {
        changeRecoverably { db ->
            val previous = settings.backupPreferences()
            val calendarKey = CALENDAR_PREFERENCES_KEY
            val calendar = (previous[calendarKey] as? String)?.let(::decodeCalendarPreferences)
            val retained = when (scope) {
                DataResetScope.PREFERENCES -> previous.filterKeys { key ->
                    key == INSIGHT_HISTORY_KEY || key == br.com.contasalfa.data.REGISTRATION_RULES_KEY || MascotExpression.entries.any { it.mediaKey == key }
                } + (calendar?.openings?.takeIf { it.isNotEmpty() }
                    ?.let { mapOf(calendarKey to CalendarPreferences(openings = it).encode()) }.orEmpty())
                DataResetScope.FINANCE -> previous - INSIGHT_HISTORY_KEY - calendarKey - br.com.contasalfa.data.REGISTRATION_RULES_KEY +
                    (calendar?.copy(openings = emptyMap())?.takeUnless { it == CalendarPreferences() }
                        ?.let { mapOf(calendarKey to it.encode()) }.orEmpty())
                DataResetScope.ALL_LOCAL -> emptyMap()
            }
            if (scope != DataResetScope.PREFERENCES) {
                clearBackupTables(db, keepCatalog = scope == DataResetScope.FINANCE)
                scenarioStore.restoreBackupLocked(emptyList(), replace = true)
            }
            settings.restorePreferences(retained, replace = true)
            if (scope != DataResetScope.FINANCE) toolSettings.restore(emptyMap(), replace = true)
            if (scope == DataResetScope.ALL_LOCAL) files.values.forEach { writeImage(it, null) }
        }
        if (scope == DataResetScope.ALL_LOCAL && backupFolder.value != null) {
            withContext(NonCancellable) { setAutomaticBackupFolder(context, this@BackupRepository, null) }
        }
    }

    private suspend fun guardedChange(block: suspend () -> Unit) = withContext(Dispatchers.IO) {
        mascotMediaMutex.withLock {
            recoverMascotDraftLocked(context) { settings.committedKyuMedia() }
            scenarioWriteMutex.withLock {
                restoreRunning.value = true
                try {
                    preparePlanning()
                    recoverRestore()
                    block()
                } finally {
                    restoreRunning.value = false
                }
            }
        }
    }

    private suspend fun changeRecoverably(change: suspend (androidx.sqlite.db.SupportSQLiteDatabase) -> Unit) = withContext(NonCancellable) {
        val db = database.openHelper.writableDatabase
        db.execSQL("CREATE TABLE IF NOT EXISTS restore_commit_marker (id INTEGER PRIMARY KEY)")
        db.execSQL("DELETE FROM restore_commit_marker")
        saveRecovery(settings.backupPreferences(), toolSettings.snapshot(), scenarioStore.backupSnapshot())
        try {
            database.withTransaction {
                change(db)
                db.execSQL("INSERT INTO restore_commit_marker VALUES (1)")
            }
        } catch (error: Exception) {
            try { recoverRestore() }
            catch (failure: Exception) { error.addSuppressed(failure) }
            throw error
        }
        recoverRestore()
    }

    private fun writeImage(file: File, bytes: ByteArray?) {
        val atomic = AtomicFile(file)
        if (bytes == null) {
            atomic.delete()
        } else {
            val output = atomic.startWrite()
            try {
                output.write(bytes)
                atomic.finishWrite(output)
            } catch (exception: Exception) {
                atomic.failWrite(output)
                throw exception
            }
        }
    }

    fun setFolder(uri: Uri?) {
        folder.value = uri?.toString()
        preferences.edit().putString("folder", folder.value).apply()
    }

    fun registerBackup() {
        val timestamp = System.currentTimeMillis()
        preferences.edit().putLong("last", timestamp).apply()
        last.value = timestamp
    }
}

private fun ZipFile.checkedEntry(entry: ZipEntry, limit: Int): ByteArray {
    val data = getInputStream(entry).use { it.readLimited(limit) }
    require(entry.size == data.size.toLong() && entry.crc == CRC32().apply { update(data) }.value)
    return data
}

private fun InputStream.readLimited(limit: Int): ByteArray = ByteArrayOutputStream().use { output ->
    copyLimited(output, limit)
    output.toByteArray()
}

private fun InputStream.copyLimited(output: OutputStream, limit: Int) {
    val buffer = ByteArray(8192)
    var total = 0
    while (true) {
        val length = read(buffer)
        if (length < 0) break
        total += length
        require(total <= limit) { "Limite de tamanho do backup excedido." }
        output.write(buffer, 0, length)
    }
}
