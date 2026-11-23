package br.com.contasalfa.feature

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import br.com.contasalfa.finance.ReceiptDraft
import br.com.contasalfa.finance.receiptDraft
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val scanLock = Mutex()
private const val maxImageSize = 2200

internal suspend fun readReceipt(context: Context, uri: Uri): ReceiptDraft = withContext(Dispatchers.IO) {
    val bitmap = decodeReceipt(context, uri)
    try {
        recognizeReceipt(context, bitmap)
    } finally {
        bitmap.recycle()
    }
}

internal suspend fun recognizeReceipt(context: Context, bitmap: Bitmap): ReceiptDraft = withContext(Dispatchers.IO) {
    scanLock.withLock {
        val root = File(context.noBackupFilesDir, "receipt-ocr-v1")
        val data = File(root, "tessdata").apply { mkdirs() }
        val model = File(data, "Latin.traineddata")
        if (!model.isFile) {
            val pending = File(data, "Latin.pending")
            context.assets.open(model.name).use { asset -> pending.outputStream().use { asset.copyTo(it) } }
            check(pending.renameTo(model))
        }
        val engine = TessBaseAPI()
        try {
            check(engine.init(root.absolutePath, "Latin"))
            engine.setImage(bitmap)
            receiptDraft(engine.getUTF8Text().orEmpty())
        } finally {
            engine.recycle()
        }
    }
}

private fun decodeReceipt(context: Context, uri: Uri): Bitmap {
    val resolver = context.contentResolver
    if (Build.VERSION.SDK_INT >= 28) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longestSide = maxOf(info.size.width, info.size.height)
            if (longestSide > maxImageSize) {
                val scale = maxImageSize.toDouble() / longestSide
                decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1))
            }
        }
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
    val longestSide = maxOf(bounds.outWidth, bounds.outHeight)
    check(longestSide > 0)
    var sample = 1
    while (longestSide / sample > maxImageSize) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return checkNotNull(resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) })
}
