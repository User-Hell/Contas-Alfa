package br.com.contasalfa.backup

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.AtomicFile
import androidx.room.withTransaction
import br.com.contasalfa.data.ContasAlfaDatabase
import br.com.contasalfa.data.PreferencesRepository
import br.com.contasalfa.mascot.MascotExpression
import br.com.contasalfa.mascot.mascotMedia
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val MAX_MANIFEST = 24 * 1024 * 1024
private const val MAX_IMAGE = 12 * 1024 * 1024
private const val MAX_ARCHIVE = 90 * 1024 * 1024

internal class BackupRepository(
    private val context: Context,
    private val database: ContasAlfaDatabase,
    private val settings: PreferencesRepository,
    private val preparePlanning: suspend () -> Unit,
) {
    private val mutex = Mutex()
    private val preferences = context.getSharedPreferences("backup_schedule", Context.MODE_PRIVATE)
    private val files = MascotExpression.entries.associate { expression ->
        val file = mascotMedia(context, expression)
        "mascot/${file.name}" to file
    }
    private val last = MutableStateFlow(preferences.getLong("last", 0))
    val lastBackup = last.asStateFlow()
    private val folder = MutableStateFlow(preferences.getString("folder", null))
    val backupFolder = folder.asStateFlow()
    val initializedAt: Long = preferences.getLong("first_run", 0).takeIf { it > 0 }
        ?: System.currentTimeMillis().also { preferences.edit().putLong("first_run", it).apply() }

    suspend fun export(uri: Uri) {
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri, "wt").use { output ->
                writeBackup(checkNotNull(output))
            }
        }
        registerBackup()
    }

    internal suspend fun writeBackup(output: OutputStream) = withContext(Dispatchers.IO) {
        mutex.withLock {
            preparePlanning()
            val media = files.filterValues(File::isFile).mapValues { (_, file) ->
                AtomicFile(file).openRead().use { it.readLimited(MAX_IMAGE) }
            }
            val manifest = database.withTransaction {
                database.openHelper.readableDatabase.backupManifest(settings.backupPreferences(), media)
            }.put("createdAt", Instant.now().toString())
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
        context.contentResolver.openInputStream(uri).use { input -> readBackup(checkNotNull(input)) }
    }

    internal suspend fun readBackup(input: InputStream): ValidatedBackup = withContext(Dispatchers.IO) {
        val temporary = File.createTempFile("arcanum-backup-", ".zip", context.cacheDir)
        try {
            temporary.outputStream().use { output -> input.copyLimited(output, MAX_ARCHIVE) }
            val (manifest, media) = ZipFile(temporary).use { zip ->
                val entries = zip.entries().toList()
                require(entries.size in 1..files.size + 1)
                require(entries.map { it.name }.toSet().size == entries.size)
                require(entries.all { !it.isDirectory && (it.name == MANIFEST_ENTRY || it.name in files) })
                val images = entries.filterNot { it.name == MANIFEST_ENTRY }.associate { entry ->
                    val bytes = zip.checkedEntry(entry, MAX_IMAGE)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    require(bounds.outWidth in 1..4096 && bounds.outHeight in 1..4096)
                    entry.name to bytes
                }
                val json = zip.checkedEntry(checkNotNull(zip.getEntry(MANIFEST_ENTRY)), MAX_MANIFEST)
                JSONObject(json.toString(Charsets.UTF_8)) to images
            }
            database.withTransaction { validateManifest(database.openHelper.readableDatabase, manifest, media) }
        } finally {
            temporary.delete()
        }
    }

    suspend fun restore(backup: ValidatedBackup, replace: Boolean) = withContext(Dispatchers.IO) {
        mutex.withLock {
            withContext(NonCancellable) {
                preparePlanning()
                val previousPreferences = settings.backupPreferences()
                val previousMedia = files.mapValues { (_, file) ->
                    if (file.exists()) AtomicFile(file).openRead().use { it.readLimited(MAX_IMAGE) } else null
                }
                try {
                    database.withTransaction {
                        restoreTables(database.openHelper.writableDatabase, backup, replace)
                        settings.restorePreferences(backup.preferences, replace)
                        files.forEach { (key, file) ->
                            val incoming = backup.media[key]
                            if (replace || incoming != null && !file.exists()) writeImage(file, incoming)
                        }
                    }
                } catch (error: Exception) {
                    try { settings.restorePreferences(previousPreferences, replace = true) }
                    catch (failure: Exception) { error.addSuppressed(failure) }
                    files.forEach { (key, file) ->
                        try { writeImage(file, previousMedia[key]) }
                        catch (failure: Exception) { error.addSuppressed(failure) }
                    }
                    throw error
                }
            }
        }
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
