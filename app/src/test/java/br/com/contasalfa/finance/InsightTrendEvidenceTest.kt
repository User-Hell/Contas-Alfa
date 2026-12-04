package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightTrendEvidenceTest {
    @Test fun configuresDeficitAndMarginIndependentlyAndReadsLegacyPreferences() {
        val rule = InsightSensitivity(minimumDeficitCents = 60, deficitMonths = 3, minimumMarginDropBasisPoints = 2_000)
        assertEquals(rule, InsightSensitivity.decode(rule.encode()))
        assertEquals(InsightSensitivity(100, 200, 4), InsightSensitivity.decode("100|200|4"))
        val modest = listOf(sample(-2, 100, 150), sample(-1, 100, 160), sample(0, 100, 170))
        assertTrue(insightTrendEvidence(march, 1, april, modest, rule).none { it.signal == InsightSignal.REPEATED_DEFICIT })
        val severe = listOf(sample(-2, 100, 160), sample(-1, 100, 170), sample(0, 100, 180))
        assertEquals(3, insightTrendEvidence(march, 1, april, severe, rule)
            .single { it.signal == InsightSignal.REPEATED_DEFICIT }.months.size)
        val margin = listOf(sample(-2, 100, 10), sample(-1, 100, 20), sample(0, 100, 30))
        assertTrue(insightTrendEvidence(march, 1, april, margin, rule).none { it.signal == InsightSignal.MARGIN_EROSION })
    }

    @Test fun detectsPositiveMarginErosionUsingTheIncomeOfEachClosedPeriod() {
        val month = YearMonth.of(2026, 3)
        val values = listOf(
            RealizedMonth(month.minusMonths(2), 1000, 200, 800),
            RealizedMonth(month.minusMonths(1), 2000, 600, 1400),
            RealizedMonth(month, 4000, 1600, 2400),
        )
        assertEquals(listOf(8000L, 7000L, 6000L), values.map { it.realizedMarginBasisPoints() })
        val signals = insightTrendEvidence(month, 1, month.plusMonths(1).atDay(1), values).map { it.signal }
        assertTrue(InsightSignal.MARGIN_EROSION in signals)
        val unknown = values.dropLast(1) + RealizedMonth(month, 0, 0, 0)
        assertTrue(InsightSignal.MARGIN_EROSION !in insightTrendEvidence(month, 1, month.plusMonths(1).atDay(1), unknown).map { it.signal })
    }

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
        fun triggersGrowth(data: List<RealizedMonth>, sensitivity: InsightSensitivity) =
            insightTrendEvidence(march, 1, april, data, sensitivity).any { it.signal == InsightSignal.SPENDING_GROWTH }
        assertTrue(triggersGrowth(trend, rule))
        assertTrue(!triggersGrowth(trend.drop(1), rule))
        assertTrue(!triggersGrowth(trend, rule.copy(minimumGrowthCents = 11)))
        assertTrue(!triggersGrowth(trend, rule.copy(minimumGrowthBasisPoints = 1001)))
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
