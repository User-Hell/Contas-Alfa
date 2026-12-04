package br.com.contasalfa.feature

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.FinancialMonth
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionPdfTest {
    @Test fun writesAReadableMultipageReportForTheSelectedCompetence() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val period = FinancialMonth(YearMonth.of(2026, 12), 26)
        val entries = List(90) { index ->
            TransactionEntity(id = index + 1L, amountCents = 199L, description = "Almoço ${index + 1}",
                type = TransactionType.EXPENSE, dateEpochDay = period.start.toEpochDay(), category = "Lazer")
        }
        val file = File.createTempFile("extrato", ".pdf", context.cacheDir)
        try {
            file.outputStream().use { writeTransactionPdf(it, period, listOf("Lazer"), entries, LocalDate.of(2026, 12, 30)) }
            PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
                assertTrue(renderer.pageCount >= 2)
                renderer.openPage(renderer.pageCount - 1).use { page -> assertTrue(page.width > 0 && page.height > 0) }
            }
        } finally {
            file.delete()
        }
    }
}
