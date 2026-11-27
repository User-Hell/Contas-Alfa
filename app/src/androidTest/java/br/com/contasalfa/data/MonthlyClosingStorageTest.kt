package br.com.contasalfa.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.finance.MonthlyPlan
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MonthlyClosingStorageTest {
    @Test
    fun revisedSavingsDoNotReplaceTheFirstCapturedPlan() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, ContasAlfaDatabase::class.java).build()
        try {
            val finance = FinanceRepository(db)
            val month = YearMonth.of(2025, 12)
            finance.setSavings(month, target = 20_000, saved = 0)
            assertNull(finance.observeMonthlyClosing(month).first().original)

            assertTrue(finance.captureOriginalPlan(month))
            finance.setSavings(month, target = 25_000, saved = 17_000)
            assertFalse(finance.captureOriginalPlan(month))

            val closing = finance.observeMonthlyClosing(month).first()
            assertEquals(MonthlyPlan(0, 0, 20_000), closing.original)
            assertEquals(MonthlyPlan(0, 0, 25_000), closing.updated)
            assertEquals(MonthlyPlan(0, 0, 17_000), closing.realized)
        } finally {
            db.close()
        }
    }
}
