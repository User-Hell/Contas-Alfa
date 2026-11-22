package br.com.contasalfa.mascot

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun importMascotMedia(context: Context, expression: MascotExpression, uri: Uri) =
    withContext(Dispatchers.IO) {
        val target = mascotMedia(context, expression)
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
            val atomic = AtomicFile(target)
            val output = atomic.startWrite()
            try {
                temporary.inputStream().use { it.copyTo(output) }
                atomic.finishWrite(output)
            } catch (e: Exception) {
                atomic.failWrite(output)
                throw e
            }
        } finally {
            temporary.delete()
        }
    }

internal fun mascotMedia(context: Context, expression: MascotExpression) =
    File(context.filesDir, expression.drawableName + ".image")

internal fun mascotLabel(expression: MascotExpression): String = when (expression) {
    MascotExpression.CONFIDENT -> "Confiante"
    MascotExpression.SERIOUS -> "Sério"
    MascotExpression.SIX_EYES -> "Seis Olhos"
    MascotExpression.DISAPPOINTED -> "Decepcionado"
    MascotExpression.HURT -> "Machucado"
}
