package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class GoalOverviewTest {
    @Test fun summaryUsesTheWeightedTargetAndRetainsSurplus() {
        val totals = goalOverview(listOf(75_000L to 250_000L, 45_000L to 320_000L, 60_000L to 150_000L))
        assertEquals(GoalOverview(180_000, 720_000, 540_000, 25), totals)
        assertEquals(GoalOverview(600, 500, 0, 120), goalOverview(listOf(600L to 500L)))
    }

    @Test fun planAndForecastUseDifferentContributionsAndKeepZeroMovementPeriods() {
        val entries = listOf(LocalDate.of(2026, 1, 20) to 800L, LocalDate.of(2026, 4, 19) to -200L,
            LocalDate.of(2026, 4, 20) to 4000L)
        val net = completeGoalPeriods(entries, YearMonth.of(2026, 4), 20)
        assertEquals(listOf(-200L, 0L), net)
        assertEquals(GoalSchedule(3L, null, GoalContributionPace.BELOW), goalSchedule(2_100, 600, 500, net))
        assertEquals(GoalSchedule(3L, 2L, GoalContributionPace.ABOVE), goalSchedule(2_100, 600, 500, listOf(1000, 500)))
    }
}
