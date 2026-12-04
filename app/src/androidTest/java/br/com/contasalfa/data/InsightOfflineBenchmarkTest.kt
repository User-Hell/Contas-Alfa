package br.com.contasalfa.data

import android.os.Bundle
import android.os.SystemClock
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.finance.FinancialMonth
import br.com.contasalfa.finance.monthlyInsights
import java.time.YearMonth
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Test

class InsightOfflineBenchmarkTest {
    @Test fun indexedReadAndAggregationAcrossRepresentativeSizes() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val period = FinancialMonth(YearMonth.of(2026, 12), 25)
        val first = period.start.toEpochDay()
        val length = (period.endExclusive.toEpochDay() - first).toInt()
        for (size in intArrayOf(1_000, 10_000, 100_000)) {
            val db = Room.inMemoryDatabaseBuilder(instrumentation.targetContext, ContasAlfaDatabase::class.java).build()
            try {
                db.withTransaction {
                    db.openHelper.writableDatabase.compileStatement(
                        "INSERT INTO transactions(amountCents, description, type, dateEpochDay, category) VALUES (?, 'Fixture', 'EXPENSE', ?, ?)"
                    ).use { statement ->
                        repeat(size) { index ->
                            statement.bindLong(1, 100L + index % 100)
                            statement.bindLong(2, first + index % length)
                            statement.bindString(3, "Categoria ${index % 32}")
                            statement.executeInsert()
                        }
                    }
                }
                val finance = FinanceRepository(db)
                val times = ArrayList<Pair<Long, Long>>(5)
                val expected = (0 until size).sumOf { 100L + it % 100 }
                repeat(5) {
                    val started = SystemClock.elapsedRealtimeNanos()
                    val ledger = finance.observeLedger(period.competence, period.startDay)
                        .let { it.first() }
                    val loaded = SystemClock.elapsedRealtimeNanos()
                    val result = monthlyInsights(ledger.summary, ledger.transactions, null)
                    val complete = SystemClock.elapsedRealtimeNanos()
                    assertEquals(size, result.recordedExpenses)
                    assertEquals(expected, result.categories.sumOf { c -> c.cents })
                    assertEquals(expected, result.dailySpending.sumOf { d -> d.cents })
                    times += (loaded - started) / 1_000_000 to (complete - loaded) / 1_000_000
                }
                val runtime = Runtime.getRuntime()
                val heapMiB = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
                instrumentation.sendStatus(0, Bundle().apply {
                    putString("stream", "\nD09 BENCH size=$size ledger_ms=${times.map { it.first }} analysis_ms=${times.map { it.second }} process_used_heap_mib=$heapMiB\n")
                })
            } finally {
                db.close()
            }
        }
    }
}
