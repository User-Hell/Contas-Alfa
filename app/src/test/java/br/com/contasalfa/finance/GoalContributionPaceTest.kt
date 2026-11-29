package br.com.contasalfa.finance

import org.junit.Assert.assertEquals
import org.junit.Test

class GoalContributionPaceTest {
    @Test fun classifiesBothInclusiveTenPercentBoundariesAndInsufficientHistory() {
        assertEquals(GoalContributionPace.ON_PLAN, goalContributionPace(100, listOf(90, 90)))
        assertEquals(GoalContributionPace.ON_PLAN, goalContributionPace(100, listOf(110, 110)))
        assertEquals(GoalContributionPace.BELOW, goalContributionPace(100, listOf(90, 89)))
        assertEquals(GoalContributionPace.ABOVE, goalContributionPace(100, listOf(110, 111)))
        assertEquals(GoalContributionPace.INSUFFICIENT_HISTORY, goalContributionPace(100, listOf(100)))
        assertEquals(GoalContributionPace.NO_PLAN, goalContributionPace(0, emptyList()))
    }
}
