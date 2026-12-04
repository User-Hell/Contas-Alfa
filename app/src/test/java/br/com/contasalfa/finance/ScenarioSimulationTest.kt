package br.com.contasalfa.finance

import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScenarioSimulationTest {
    @Test fun individualFundingAndExplicitReserveUseShareFrozenCaps() {
        val first = YearMonth.of(2027, 1)
        val next = first.plusMonths(1)
        val margins = mapOf(first to -900L, next to 300L)
        val goal = ScenarioOfficialSource("goal:a:$first", "Meta A", ScenarioSourceType.GOAL_CONTRIBUTION,
            first, null, 0, "goal:a", maximumCents = 300)
        val reserveFirst = ScenarioOfficialSource("reserve:draw:$first", "Reserva", ScenarioSourceType.RESERVE_DRAW,
            first, null, 0, "reserve:draw", maximumCents = 500)
        val reserveNext = reserveFirst.copy(id = "reserve:draw:$next", month = next)
        val reference = ScenarioReference(first.atDay(1).toEpochDay(), margins, 26,
            officialSources = listOf(goal, reserveFirst, reserveNext))
        fun change(source: ScenarioOfficialSource, cents: Long) = ScenarioChange(source.month, source.title, 0,
            officialChange = ScenarioOfficialChange(source, cents))
        val base = FinancialScenario("base", "Base", reference)
        assertEquals(listOf(-900L, 300L), base.months().map { it.simulatedCents })
        val scenario = base.copy(changes = listOf(
            change(goal, 150), change(reserveFirst, 400), change(reserveNext, 200), change(goal, 200),
            ScenarioChange(next.plusMonths(5), "Fora do horizonte", -100),
        ))
        assertEquals(listOf(-650L, 300L), scenario.months().map { it.simulatedCents })
        assertEquals(listOf(ScenarioChangeStatus.ACTIVE, ScenarioChangeStatus.ACTIVE, ScenarioChangeStatus.OUTSIDE_CAPACITY,
            ScenarioChangeStatus.CONFLICT, ScenarioChangeStatus.NO_EFFECT), scenario.changeStatuses())
        assertEquals(listOf(-150L, 400L), scenario.contributions(listOf(first)).map { it.cents })
        assertEquals(margins, scenario.reference.margins)
        assertEquals(listOf(-900L, 300L), base.months().map { it.simulatedCents })
    }

    @Test fun installmentAdvancesReconcileAndCannotStackWithTheirWholeInvoice() {
        val first = YearMonth.of(2027, 1)
        val origin = first.plusMonths(1)
        val bill = ScenarioBill("card:2", "Fatura", origin.atDay(26), 600,
            listOf(ScenarioBillPart("buy:2", "Compra A", 200), ScenarioBillPart("other:3", "Compra B", 300)))
        val reference = ScenarioReference(0, mapOf(first to 1_000L, origin to 1_000L), 25, listOf(bill))
        fun change(id: String?) = ScenarioChange(first, "Antecipar", 0, advance = ScenarioAdvance(bill, first.atDay(28), id))
        val scenario = FinancialScenario("test", "Teste", reference,
            listOf(change("buy:2"), change(null), change("buy:2"), change("other:3")))
        assertEquals(listOf(500L, 1_500L), scenario.months().map { it.simulatedCents })
        assertEquals(listOf(-200L, -300L), scenario.contributions(listOf(first)).map { it.cents })
        val updated = reference.copy(cardBills = listOf(bill.copy(parts = emptyList())))
        assertEquals(listOf(1_000L, 1_000L), scenario.copy(reference = updated).months().map { it.simulatedCents })
    }

    @Test fun advanceMovesOutstandingAmountOnceAndStopsApplyingWhenBillChanges() {
        val december = YearMonth.of(2026, 12)
        val january = december.plusMonths(1)
        val bill = ScenarioBill("a:2027-01", "Fatura A", january.atDay(26), 300)
        val reference = ScenarioReference(0, mapOf(december to 500L, january to 100L), 25, listOf(bill))
        val advance = ScenarioAdvance(bill, january.atDay(5))
        val change = ScenarioChange(december, "Antecipação", 0, advance = advance)
        val scenario = FinancialScenario("s", "Teste", reference, listOf(change, change))
        assertEquals(listOf(200L, 400L), scenario.months().map { it.simulatedCents })
        assertEquals(-300L, scenario.contributions(listOf(december)).single().cents)
        assertEquals(emptyList<ScenarioContribution>(), scenario.contributions(listOf(december, january)))
        val refreshed = scenario.copy(reference = reference.copy(cardBills = listOf(bill.copy(cents = 200))))
        assertEquals(listOf(500L, 100L), refreshed.months().map { it.simulatedCents })
        assertNull(scenario.compareWith(refreshed))
    }

    @Test fun financialCompetenceUsesActualCashDatesAndKeepsLegacyScenariosStable() {
        val december = YearMonth.of(2026, 12)
        val january = december.plusMonths(1)
        val february = january.plusMonths(1)
        val purchase = ScenarioPurchase(january.atDay(4), 1_100, 100, listOf(
            ScenarioCardPayment("a", "A", 10, 3, 2, java.math.BigDecimal.ZERO, null, null),
        ))
        val margins = mapOf(december to 1_000L, january to 750L, february to 750L)
        val change = ScenarioChange(december, "Compra", 0, purchase = purchase)
        val scenario = FinancialScenario("s", "Teste", ScenarioReference(0, margins, 25), listOf(change))
        assertEquals(mapOf(december to 100L, january to 500L, february to 500L), purchase.monthlyCosts(25))
        assertEquals(mapOf(january to 600L, february to 500L), purchase.monthlyCosts())
        assertEquals(listOf(900L, 250L, 250L), scenario.months().map { it.simulatedCents })
        assertEquals(250L, scenario.copy(changes = emptyList()).comparePurchaseDates(purchase, listOf(purchase.date)).single().lowestMargin)
        assertEquals(-100L, scenario.contributions(listOf(december)).single().cents)
        assertNull(scenario.compareWith(scenario.copy(reference = scenario.reference.copy(startDay = null))))
    }

    @Test fun mixedPurchaseUsesFrozenTermsAndChecksEveryMonthOfPayment() {
        val jan = YearMonth.of(2027, 1)
        val feb = jan.plusMonths(1)
        val mar = feb.plusMonths(1)
        val purchase = ScenarioPurchase(jan.atEndOfMonth(), 1_000, 100, listOf(
            ScenarioCardPayment("a", "A", 15, 5, 2, java.math.BigDecimal("10"), 400, 439),
            ScenarioCardPayment("b", "B", 31, 15, 1, java.math.BigDecimal.ZERO, null, 500),
        ))
        val base = FinancialScenario("s", "Teste", ScenarioReference(0, mapOf(jan to 1_000L, feb to 500L, mar to 200L)))
        val alternatives = base.comparePurchaseDates(purchase, listOf(purchase.date, purchase.date.plusMonths(1)))
        assertEquals(mapOf(jan to 600L, feb to 220L, mar to 220L), purchase.monthlyCosts())
        assertEquals(listOf("A"), purchase.creditWarnings())
        assertEquals(mar.atDay(5), purchase.schedule().first { it.cardName == "A" }.due)
        assertEquals(-20L, alternatives.first().lowestMargin)
        assertNull(alternatives.last().lowestMargin)
        assertEquals(listOf(mar.plusMonths(1)), alternatives.last().uncovered)
        val scenario = base.copy(changes = listOf(ScenarioChange(jan, "Compra", 0, purchase = purchase)))
        assertEquals(listOf(400L, 280L, -20L), scenario.months().map { it.simulatedCents })
        assertEquals(-1_040L, scenario.contributions(listOf(jan, feb, mar)).single().cents)
        assertEquals(base.months(), scenario.copy(changes = scenario.changes.map { it.copy(enabled = false) }).months())
    }

    @Test fun pressureAndContributionsReconcileAcrossSelectedMonths() {
        val first = YearMonth.of(2026, 12)
        val next = first.plusMonths(1)
        val unknown = next.plusMonths(1)
        val scenario = FinancialScenario("s", "Teste", ScenarioReference(0, mapOf(first to 500L, next to 100L, unknown to null)),
            listOf(ScenarioChange(first, "Despesa mensal", -200L, lastMonth = null),
                ScenarioChange(next, "Entrada pontual", 50L),
                ScenarioChange(first, "Desativada", 999L, enabled = false)))
        val months = scenario.months()
        val pressure = months.scenarioPressure()
        assertEquals(1, pressure.deficitMonths)
        assertEquals(1, pressure.missingMonths)
        assertEquals(next, pressure.lowest?.month)
        assertEquals(-50L, pressure.lowest?.simulatedCents)
        val interval = listOf(first, next)
        assertEquals(listOf(-400L, 50L), scenario.contributions(interval).map { it.cents })
        assertEquals(scenario.contributions(interval).sumOf { it.cents }, months.accumulatedScenarioMargins()[1].impactCents())
        assertEquals(null, months.last().impactCents())
    }

    @Test fun cumulativeImpactRetainsSignsAndStopsAtMissingReference() {
        val first = YearMonth.of(2026, 12)
        val months = listOf(
            ScenarioMonth(first, 500L, 300L),
            ScenarioMonth(first.plusMonths(1), -700L, -500L),
            ScenarioMonth(first.plusMonths(2), null, null),
            ScenarioMonth(first.plusMonths(3), 1_000L, 500L),
        )
        assertEquals(listOf(500L, -200L, null, null), months.accumulatedScenarioMargins().map { it.originalCents })
        assertEquals(listOf(300L, -200L, null, null), months.accumulatedScenarioMargins().map { it.simulatedCents })
    }

    @Test fun comparesOnlyScenariosWithEquivalentReferenceAndKeepsUnknownMargins() {
        val first = YearMonth.of(2026, 12)
        val next = first.plusMonths(1)
        val reference = ScenarioReference(20_000, mapOf(first to 5_000L, next to null))
        val original = FinancialScenario("1", "Original", reference,
            listOf(ScenarioChange(first, "Despesa", -1_000, lastMonth = null)))
        val other = FinancialScenario("2", "Outra hipótese", reference.copy(capturedEpochDay = 20_001),
            listOf(ScenarioChange(first, "Entrada", 2_000)))

        assertEquals(listOf(
            ScenarioComparisonMonth(first, 5_000, 4_000, 7_000),
            ScenarioComparisonMonth(next, null, null, null),
        ), original.compareWith(other))
        assertNull(original.compareWith(other.copy(reference = reference.copy(margins = mapOf(first to 5_000L)))))
        assertNull(original.compareWith(other.copy(reference = reference.copy(margins = mapOf(first to 5_100L, next to null)))))
    }
}
