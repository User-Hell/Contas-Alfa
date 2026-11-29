package br.com.contasalfa.data

import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.finance.FinancialScenario
import br.com.contasalfa.finance.ScenarioChange
import br.com.contasalfa.finance.ScenarioReference
import br.com.contasalfa.finance.months
import java.time.YearMonth
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScenarioStoreTest {
    @Test fun reopensSavedReferenceAndKeepsUnknownMonthsUnknown() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = ScenarioStore(context)
        val first = YearMonth.of(2026, 12)
        val second = first.plusMonths(1)
        val scenario = FinancialScenario(UUID.randomUUID().toString(), "Cenário",
            ScenarioReference(20_000, mapOf(first to 50_000L, second to null)),
            listOf(ScenarioChange(first, "Hipótese", -12_000), ScenarioChange(second, "Sem base", 1_000)))
        try {
            store.save(scenario)
            val reopened = ScenarioStore(context).scenarios.first().single { it.id == scenario.id }
            assertEquals(scenario, reopened)
            assertEquals(50_000L, reopened.months().first().originalCents)
            assertEquals(38_000L, reopened.months().first().simulatedCents)
            assertNull(reopened.months().last().simulatedCents)
        } finally {
            store.delete(scenario.id)
        }
    }
}
