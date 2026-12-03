package br.com.contasalfa.mascot

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import android.net.Uri
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import kotlinx.coroutines.withContext

internal suspend fun importMascotMedia(context: Context, expression: MascotExpression, uri: Uri, slot: Int = 0) =
    withContext(Dispatchers.IO) {
        require(slot in 0 until KYU_MEDIA_SLOTS)
        val target = mascotMedia(context, expression, slot)
        val temporary = File.createTempFile("gojo-", ".image", context.filesDir)
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                temporary.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count == -1) break
                        total += count
                        require(total <= 12 * 1024 * 1024)
                        output.write(buffer, 0, count)
                    }
                }
            } ?: throw IOException("Arquivo indisponível")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temporary.path, bounds)
            require(bounds.outWidth in 1..4096 && bounds.outHeight in 1..4096)
            if (bounds.outMimeType == "image/gif") {
                br.com.contasalfa.backup.validateGifBlocks(temporary.readBytes())
            }
            if (Build.VERSION.SDK_INT >= 28) {
                ImageDecoder.decodeDrawable(ImageDecoder.createSource(temporary)) { decoder, _, _ ->
                    decoder.setOnPartialImageListener { false }
                }
            } else {
                requireNotNull(BitmapFactory.decodeFile(temporary.path)).recycle()
            }
            mascotMediaMutex.withLock {
                check(!hasMascotRecovery(context)) { "Recuperação de mídia pendente." }
                val bytes = mascotMediaFiles(context).values.filterNot { it == target }.sumOf { it.length() }
                require(bytes + temporary.length() <= KYU_MEDIA_BYTES)
                val atomic = AtomicFile(target)
                val output = atomic.startWrite()
                try {
                    temporary.inputStream().use { it.copyTo(output) }
                    atomic.finishWrite(output)
                } catch (e: Exception) {
                    atomic.failWrite(output)
                    throw e
                }
            }
        } finally {
            temporary.delete()
        }
    }


internal fun mascotMedia(context: Context, expression: MascotExpression, slot: Int = 0): File {
    val suffix = if (slot == 0) "" else "_$slot"
    return File(context.filesDir, expression.drawableName + suffix + ".image")
}

internal fun mascotMediaFiles(context: Context) = buildMap {
    MascotExpression.entries.forEach { expression ->
        for (slot in 0 until KYU_MEDIA_SLOTS) {
            val file = mascotMedia(context, expression, slot)
            put("mascot/${file.name}", file)
        }
    }
}

internal fun availableMascotSlots(context: Context, expression: MascotExpression): List<Int> =
    (0 until KYU_MEDIA_SLOTS).filter { mascotMedia(context, expression, it).isFile }

internal fun mascotLabel(expression: MascotExpression): String = when (expression) {
    MascotExpression.CONFIDENT -> "Confiante"
    MascotExpression.SERIOUS -> "Sério"
    MascotExpression.SIX_EYES -> "Seis Olhos"
    MascotExpression.DISAPPOINTED -> "Decepcionado"
    MascotExpression.HURT -> "Machucado"
}

internal val mascotMediaMutex = Mutex()

private fun recoveryDirectory(context: Context) = File(context.filesDir, "kyu-recovery")
private fun recoveryFile(directory: File) = AtomicFile(File(directory, "journal.json"))

internal fun hasMascotRecovery(context: Context): Boolean {
    val file = recoveryFile(recoveryDirectory(context)).baseFile
    return file.exists() || File(file.path + ".bak").exists()
}

internal suspend fun recoverMascotDraft(context: Context, committed: suspend () -> String?) =
    withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
        mascotMediaMutex.withLock { recoverMascotDraftLocked(context, committed) }
    }

internal suspend fun recoverMascotDraftLocked(context: Context, committed: suspend () -> String?) {
    if (!hasMascotRecovery(context)) return
    val directory = recoveryDirectory(context)
    val journal = recoveryFile(directory)
    val document = JSONObject(journal.readFully().toString(Charsets.UTF_8))
    if (committed() != document.getString("commit")) {
        val expression = MascotExpression.valueOf(document.getString("expression"))
        val slots = document.getJSONObject("slots")
        val files = slots.keys().asSequence().map { key ->
            val slot = key.toInt()
            require(slot in 0 until KYU_MEDIA_SLOTS)
            val target = mascotMedia(context, expression, slot)
            val backup = File(directory, target.name).takeIf { slots.getBoolean(key) }
            require(backup == null || backup.isFile) { "Arquivo de recuperação ausente." }
            target to backup
        }.toList()
        files.forEach { (target, backup) -> installMascotDraftFile(target, backup) }
    }
    journal.delete()
    check(!hasMascotRecovery(context))
    directory.deleteRecursively()
}

internal suspend fun applyMascotDraft(context: Context, draft: Context, expression: MascotExpression,
    removed: Set<Int>, committed: suspend () -> String?, saveSettings: suspend (String) -> Unit) =
    withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
        mascotMediaMutex.withLock {
            recoverMascotDraftLocked(context, committed)
            val files = (0 until KYU_MEDIA_SLOTS).filter { slot ->
                slot in removed || mascotMedia(draft, expression, slot).isFile
            }.associateWith { slot -> mascotMedia(draft, expression, slot).takeUnless { slot in removed } }
            val affected = files.keys.map { mascotMedia(context, expression, it) }.toSet()
            require(mascotMediaFiles(context).values.filterNot { it in affected }.sumOf { it.length() } +
                files.values.sumOf { it?.length() ?: 0L } <= KYU_MEDIA_BYTES)

            val token = java.util.UUID.randomUUID().toString()
            val directory = recoveryDirectory(context).apply { mkdirs() }
            val slots = JSONObject()
            files.keys.forEach { slot ->
                val target = mascotMedia(context, expression, slot)
                val existed = target.isFile
                slots.put(slot.toString(), existed)
                if (existed) File(directory, target.name).outputStream().use { output ->
                    target.inputStream().use { it.copyTo(output) }
                    output.fd.sync()
                }
            }
            val bytes = JSONObject().put("commit", token).put("expression", expression.name)
                .put("slots", slots).toString().toByteArray(Charsets.UTF_8)
            val journal = recoveryFile(directory)
            val output = journal.startWrite()
            try {
                output.write(bytes)
                journal.finishWrite(output)
            } catch (failure: Exception) {
                journal.failWrite(output)
                throw failure
            }
            try {
                files.forEach { (slot, source) -> installMascotDraftFile(mascotMedia(context, expression, slot), source) }
                saveSettings(token)
                check(committed() == token) { "O salvamento das preferências não foi confirmado." }
            } catch (failure: Exception) {
                runCatching { recoverMascotDraftLocked(context, committed) }
                    .exceptionOrNull()?.let(failure::addSuppressed)
                throw failure
            }
            recoverMascotDraftLocked(context, committed)
        }
    }

private fun installMascotDraftFile(target: File, source: File?) {
    val atomic = AtomicFile(target)
    if (source == null) {
        atomic.delete()
        check(!target.exists())
        return
    }
    val output = atomic.startWrite()
    try {
        source.inputStream().use { it.copyTo(output) }
        atomic.finishWrite(output)
    } catch (failure: Exception) {
        atomic.failWrite(output)
        throw failure
    }
}

internal suspend fun removeMascotMedia(context: Context, expression: MascotExpression): Boolean =
    withContext(Dispatchers.IO) {
        mascotMediaMutex.withLock {
            check(!hasMascotRecovery(context)) { "Recuperação de mídia pendente." }
            mascotMedia(context, expression).delete()
        }
    }
