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
            synchronized(mediaLock) {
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

private val mediaLock = Any()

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

internal suspend fun applyMascotDraft(context: Context, draft: Context, expression: MascotExpression,
    removed: Set<Int>, saveSettings: suspend () -> Unit) = withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
    val files = (0 until KYU_MEDIA_SLOTS).mapNotNull { slot ->
        val staged = mascotMedia(draft, expression, slot)
        if (slot in removed || staged.isFile)
            mascotMedia(context, expression, slot) to staged.takeUnless { slot in removed }
        else null
    }
    val affected = files.map { it.first }.toSet()
    require(mascotMediaFiles(context).values.filterNot { it in affected }.sumOf { it.length() } +
        files.sumOf { it.second?.length() ?: 0L } <= KYU_MEDIA_BYTES)
    val rollback = File(draft.filesDir, "rollback").apply { mkdirs() }
    files.forEach { (target, _) ->
        if (target.isFile) target.copyTo(File(rollback, target.name), overwrite = true)
    }
    try {
        files.forEach { (target, source) -> installMascotDraftFile(target, source) }
        saveSettings()
    } catch (failure: Exception) {
        files.forEach { (target, _) ->
            runCatching {
                installMascotDraftFile(target, File(rollback, target.name).takeIf { it.isFile })
            }.exceptionOrNull()?.let(failure::addSuppressed)
        }
        throw failure
    } finally {
        rollback.deleteRecursively()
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
