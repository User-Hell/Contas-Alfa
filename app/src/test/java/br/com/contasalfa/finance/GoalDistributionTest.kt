package br.com.contasalfa.finance

import org.junit.Assert.assertEquals
import org.junit.Test

class GoalDistributionTest {
    private fun goal(id: String, capacity: Long, planned: Long = 0,
        priority: GoalPriority = GoalPriority.LOW, status: GoalStatus = GoalStatus.ACTIVE) =
        GoalDistributionTarget(id, 100_000, 100_000 - capacity, planned, priority, status)

    @Test fun priorityUsesApprovedWeightsAndStableCentRounding() {
        val goals = listOf(goal("c", 30_000), goal("b", 30_000, priority = GoalPriority.MEDIUM),
            goal("a", 40_000, priority = GoalPriority.HIGH))
        assertEquals(mapOf("a" to 30_001L, "b" to 20_000L, "c" to 10_000L),
            suggestGoalDistribution(60_001, 65_000, goals, GoalDistributionMode.PRIORITY).amounts)
    }

    @Test fun planningRedistributesCappedSharesToOtherEligibleGoals() {
        val goals = listOf(goal("a", 5, 9), goal("b", 90, 1), goal("c", 100, 0))
        assertEquals(GoalDistribution(mapOf("a" to 5L, "b" to 55L), 0),
            suggestGoalDistribution(60, 60, goals, GoalDistributionMode.PLANNED))
    }

    @Test fun availableCashAndEligibleCapacityCapSuggestions() {
        val goals = listOf(goal("a", 3), goal("b", 2), goal("c", 100, status = GoalStatus.PAUSED),
            goal("d", 100, status = GoalStatus.ARCHIVED), goal("e", 100, status = GoalStatus.COMPLETED))
        assertEquals(GoalDistribution(mapOf("a" to 2L, "b" to 1L), 7),
            suggestGoalDistribution(10, 3, goals, GoalDistributionMode.EQUAL))
        assertEquals(GoalDistribution(mapOf("a" to 3L, "b" to 2L), 5),
            suggestGoalDistribution(10, 10, goals, GoalDistributionMode.EQUAL))
        assertEquals(GoalDistribution(emptyMap(), 10),
            suggestGoalDistribution(10, 10, goals, GoalDistributionMode.PLANNED))
    }
}
