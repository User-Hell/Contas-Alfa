package br.com.contasalfa.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.feature.recognizeReceipt
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReceiptScannerTest {
    @Test
    fun readsTotalFromAnImageUsingTheBundledModel() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bitmap = Bitmap.createBitmap(1000, 430, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 62f
            }
            canvas.drawText("MERCADO CENTRAL", 45f, 100f, paint)
            canvas.drawText("Subtotal 149,50", 45f, 205f, paint)
            canvas.drawText("TOTAL A PAGAR R$ 129,50", 45f, 320f, paint)
            assertEquals(12950L, recognizeReceipt(context, bitmap).amount)
        } finally {
            bitmap.recycle()
        }
    }
}
