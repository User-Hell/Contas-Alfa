package br.com.contasalfa.data

import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.ContasAlfaApplication
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class BackupDeviceScenario {
    @Test fun upgradeAndRestore() = runBlocking {
        val phase = InstrumentationRegistry.getArguments().getString("arcanum_restore_phase")
        if (phase == null) return@runBlocking
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as ContasAlfaApplication
        val finance = app.financeRepository
        val month = YearMonth.now()
        val description = "Sobrevive à atualização"
        suspend fun preserved() = finance.observeTransactions(month).first().single { it.description == description }
        when (phase) {
            "seed" -> {
                finance.saveTransaction(TransactionEntity(13244L, description, TransactionType.INCOME,
                    LocalDate.now().toEpochDay(), "Teste"), null, 1)
                app.preferencesRepository.setLightTheme(true)
                assertEquals(13244L, preserved().amountCents)
            }
            "verify", "export" -> {
                assertEquals(13244L, preserved().amountCents)
                assertTrue(app.preferencesRepository.lightTheme.first())
                if (phase == "export") {
                    File(app.filesDir, "arcanum-ci.zip").outputStream().use { app.backups.writeBackup(it) }
                }
            }
            "restore" -> {
                assertTrue(finance.observeTransactions(month).first().isEmpty())
                assertFalse(app.preferencesRepository.lightTheme.first())
                val data = File(app.filesDir, "arcanum-ci.zip").inputStream().use { app.backups.readBackup(it) }
                app.backups.restore(data, replace = true)
                assertEquals(13244L, preserved().amountCents)
                assertTrue(app.preferencesRepository.lightTheme.first())
            }
            else -> error("Unknown phase")
        }
    }
}
