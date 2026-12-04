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

    @Test fun officialAdjustmentPausesOnChangeAndResumesOnRestoredRevision() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = ScenarioStore(context)
        val month = YearMonth.of(2027, 1)
        val expense = br.com.contasalfa.finance.ScenarioOfficialSource("fixo:1", "Internet",
            br.com.contasalfa.finance.ScenarioSourceType.FIXED, month, month.atDay(15), 1_000)
        val reference = ScenarioReference(20_000, mapOf(month to 9_000L), 1, officialSources = listOf(expense))
        val hypothesis = ScenarioChange(month, "Internet", 0, officialChange =
            br.com.contasalfa.finance.ScenarioOfficialChange(expense, 1_200))
        val initial = FinancialScenario(UUID.randomUUID().toString(), "Plano", reference, listOf(hypothesis, hypothesis))
        try {
            store.save(initial)
            assertEquals(listOf(8_800L), initial.months().map { it.simulatedCents })
            val updated = reference.copy(capturedEpochDay = 20_010, officialSources = listOf(expense.copy(cents = 1_200)))
            store.reviseReference(initial.id, updated)
            store.reviseReference(initial.id, updated)
            val archived = decodeScenarioBackup(store.backupSnapshot()).single { it.id == initial.id }
            assertEquals(2, archived.referenceVersion)
            assertEquals(listOf(reference), archived.previousReferences)
            assertEquals(listOf(9_000L), archived.months().map { it.simulatedCents })
            store.reviseReference(initial.id, archived.previousReferences.single())
            val restored = ScenarioStore(context).scenarios.first().single { it.id == initial.id }
            assertEquals(3, restored.referenceVersion)
            assertEquals(listOf(8_800L), restored.months().map { it.simulatedCents })
        } finally {
            store.delete(initial.id)
        }
    }

    @Test fun officialDurationKeepsCapturedOccurrencesAndNeverFillsAGap() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = ScenarioStore(context)
        val first = YearMonth.of(2026, 12)
        val gap = first.plusMonths(1)
        val last = gap.plusMonths(1)
        val salary = br.com.contasalfa.finance.ScenarioOfficialSource("income-dec", "Receita",
            br.com.contasalfa.finance.ScenarioSourceType.INCOME, first, first.atDay(26), 1_000, "salary")
        val later = salary.copy(id = "income-feb", month = last, due = last.atDay(26), cents = 1_200)
        val ref = ScenarioReference(20_000, mapOf(first to 10_000L, gap to 9_000L, last to 8_000L), 26,
            officialSources = listOf(salary, later))
        val duration = br.com.contasalfa.finance.ScenarioOfficialChange(salary, 0L, listOf(later))
        val overlap = br.com.contasalfa.finance.ScenarioOfficialChange(later, 100L)
        val scenario = FinancialScenario(UUID.randomUUID().toString(), "Vigência", ref, listOf(
            ScenarioChange(first, "Perda de receita", 0, lastMonth = null, officialChange = duration),
            ScenarioChange(last, "Ocorrência sobreposta", 0, officialChange = overlap),
        ))
        try {
            store.save(scenario)
            val persisted = decodeScenarioBackup(store.backupSnapshot()).single { it.id == scenario.id }
            assertEquals(scenario, persisted)
            assertEquals(listOf(9_000L, 9_000L, 6_800L), persisted.months().map { it.simulatedCents })
            store.reviseReference(scenario.id, ref.copy(officialSources = listOf(salary, later.copy(cents = 1_300))))
            val revised = store.scenarios.first().single { it.id == scenario.id }
            assertEquals(listOf(10_000L, 9_000L, 8_000L), revised.months().map { it.simulatedCents })
        } finally {
            store.delete(scenario.id)
        }
    }

    @Test fun duplicateEditRefreshAndDeleteKeepTheOriginalScenarioIndependent() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = ScenarioStore(context)
        val december = YearMonth.of(2026, 12)
        val january = december.plusMonths(1)
        val february = december.plusMonths(2)
        val march = december.plusMonths(3)
        val reference = ScenarioReference(20_000, mapOf(
            december to 10_000L, january to 12_000L, february to 0L, march to null,
        ))
        val original = FinancialScenario(UUID.randomUUID().toString(), "Original", reference, listOf(
            ScenarioChange(december, "Despesa temporária", -3_000, lastMonth = january),
            ScenarioChange(january, "Renda adicional", 2_000, lastMonth = null),
            ScenarioChange(january, "Hipótese arquivada", -8_000, enabled = false),
        ))
        val copy = original.copy(id = UUID.randomUUID().toString(), name = "Cópia")
        try {
            store.save(original)
            store.save(copy)
            val refreshed = reference.copy(capturedEpochDay = 20_031,
                margins = reference.margins + (january to 15_000L))
            val edited = copy.copy(name = "Cópia revisada", reference = refreshed,
                changes = copy.changes.mapIndexed { index, change ->
                    if (index == 0) change.copy(enabled = false) else change
                })
            store.save(edited)
            val reopened = ScenarioStore(context).scenarios.first().associateBy { it.id }
            val reopenedOriginal = checkNotNull(reopened[original.id])
            val reopenedCopy = checkNotNull(reopened[copy.id])
            assertEquals(original, reopenedOriginal)
            assertEquals(edited, reopenedCopy)
            assertEquals(listOf(7_000L, 11_000L, 2_000L, null), reopenedOriginal.months().map { it.simulatedCents })
            assertEquals(listOf(10_000L, 17_000L, 2_000L, null), reopenedCopy.months().map { it.simulatedCents })
            store.delete(copy.id)
            assertEquals(listOf(original), ScenarioStore(context).scenarios.first()
                .filter { it.id == original.id || it.id == copy.id })
        } finally {
            store.delete(copy.id)
            store.delete(original.id)
        }
    }
}
