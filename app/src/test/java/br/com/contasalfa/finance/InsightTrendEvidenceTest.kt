package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightTrendEvidenceTest {
    private val march = YearMonth.of(2026, 3)
    private val april = LocalDate.of(2026, 4, 1)
    private fun sample(offset: Long, income: Long, expense: Long) =
        RealizedMonth(march.plusMonths(offset), income, expense, income - expense)

    @Test fun identifiesConsecutiveDeficitsAndGrowthWithExactEvidence() {
        val jan = sample(-2, 50, 80)
        val feb = sample(-1, 50, 90)
        val mar = sample(0, 50, 100)

        val evidence = insightTrendEvidence(march, 1, april, listOf(mar, jan, feb))

        assertEquals(
            listOf(
                InsightTrendEvidence(InsightSignal.REPEATED_DEFICIT, listOf(feb, mar)),
                InsightTrendEvidence(InsightSignal.SPENDING_GROWTH, listOf(jan, feb, mar)),
            ),
            evidence,
        )
    }

    @Test fun twoCoveredMonthsSufficeForConsecutiveDeficits() {
        val feb = sample(-1, 50, 90)
        val mar = sample(0, 50, 100)

        assertEquals(
            InsightTrendEvidence(InsightSignal.REPEATED_DEFICIT, listOf(feb, mar)),
            insightTrendEvidence(march, 1, april, listOf(feb, mar)).single(),
        )
    }

    @Test fun recoveryIncludesObservedBreakEvenAndCanCoexistWithSpendingGrowth() {
        val evidence = insightTrendEvidence(
            march, 1, april, listOf(sample(-2, 50, 80), sample(-1, 60, 90), sample(0, 100, 100)),
        )

        assertEquals(
            listOf(InsightSignal.SPENDING_GROWTH, InsightSignal.DEFICIT_RECOVERY),
            evidence.map { it.signal },
        )
    }

    @Test fun coverageGapsAndDuplicateMonthsDoNotFabricateRecovery() {
        val jan = sample(-2, 50, 80)
        val feb = sample(-1, 60, 90)
        val mar = sample(0, 100, 50)
        for (months in listOf(listOf(jan, mar), listOf(jan, feb, feb, mar), listOf(jan, feb, sample(0, 0, 0)))) {
            assertTrue(insightTrendEvidence(march, 1, april, months).isEmpty())
        }
    }

    @Test fun occurrenceHistoryKeepsChronologyAndDoesNotResolveMissingMonths() {
        val jan = sample(-2, 50, 80)
        val feb = sample(-1, 50, 90)
        val mar = sample(0, 100, 95)
        val may = sample(2, 100, 50)
        val history = insightEvidenceHistory(listOf(may, mar, jan, feb), 1, april)
        assertEquals(listOf(march, march, feb.month), history.map { it.months.last().month })
        assertEquals(listOf(InsightSignal.SPENDING_GROWTH, InsightSignal.DEFICIT_RECOVERY, InsightSignal.REPEATED_DEFICIT),
            history.map { it.signal })
        assertEquals(history, insightEvidenceHistory(listOf(jan, feb, mar, may), 1, LocalDate.of(2026, 6, 1)))
    }

    @Test fun sensitivityRequiresBothIncreasesAndConsecutiveCoveredCompetencies() {
        val trend = listOf(sample(-3, 150, 100), sample(-2, 150, 110), sample(-1, 150, 121), sample(0, 150, 134))
        val rule = InsightSensitivity(10, 1000, 4)
        assertEquals(rule, InsightSensitivity.decode(rule.encode()))
        assertEquals(listOf(InsightSignal.SPENDING_GROWTH), insightTrendEvidence(march, 1, april, trend, rule).map { it.signal })
        assertTrue(insightTrendEvidence(march, 1, april, trend.drop(1), rule).isEmpty())
        assertTrue(insightTrendEvidence(march, 1, april, trend, rule.copy(minimumGrowthCents = 11)).isEmpty())
        assertTrue(insightTrendEvidence(march, 1, april, trend, rule.copy(minimumGrowthBasisPoints = 1001)).isEmpty())
        assertTrue(!rule.matches(0, 1_000))
        assertTrue(InsightSensitivity().matches(0, 1_000))
    }

    @Test fun financialMonthMustBeClosedEvenAfterTheCivilMonthEnds() {
        val months = listOf(sample(-2, 50, 80), sample(-1, 60, 90), sample(0, 100, 50))

        assertTrue(insightTrendEvidence(march, 15, april, months).isEmpty())
        assertEquals(
            InsightSignal.DEFICIT_RECOVERY,
            insightTrendEvidence(march, 15, april.withDayOfMonth(15), months).single().signal,
        )
    }
}
