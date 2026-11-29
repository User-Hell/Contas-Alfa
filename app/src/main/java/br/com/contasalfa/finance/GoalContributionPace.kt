package br.com.contasalfa.finance

import java.math.BigInteger

internal enum class GoalContributionPace { ABOVE, ON_PLAN, BELOW, INSUFFICIENT_HISTORY, NO_PLAN }

internal fun goalContributionPace(plannedCents: Long, completeMonthlyNet: List<Long>): GoalContributionPace {
    require(plannedCents >= 0)
    if (plannedCents == 0L) return GoalContributionPace.NO_PLAN
    if (completeMonthlyNet.size < 2) return GoalContributionPace.INSUFFICIENT_HISTORY
    val actual = completeMonthlyNet.fold(BigInteger.ZERO) { sum, value -> sum + BigInteger.valueOf(value) }
        .multiply(BigInteger.TEN)
    val planned = BigInteger.valueOf(plannedCents).multiply(BigInteger.valueOf(completeMonthlyNet.size.toLong()))
    return when {
        actual < planned.multiply(BigInteger.valueOf(9)) -> GoalContributionPace.BELOW
        actual > planned.multiply(BigInteger.valueOf(11)) -> GoalContributionPace.ABOVE
        else -> GoalContributionPace.ON_PLAN
    }
}
