package br.com.contasalfa.finance

import java.math.BigInteger
import java.time.LocalDate
import java.time.YearMonth

internal data class GoalOverview(val saved: Long, val target: Long, val remaining: Long, val percent: Long)

internal fun goalOverview(balances: List<Pair<Long, Long>>): GoalOverview {
    val saved = balances.fold(0L) { sum, pair -> Math.addExact(sum, pair.first) }
    val target = balances.fold(0L) { sum, pair -> Math.addExact(sum, pair.second) }
    val usage = target.takeIf { it > 0 }?.let { categoryLimitUsage(saved, it) }
    return GoalOverview(saved, target, (target - saved).coerceAtLeast(0L), usage?.percent ?: 0L)
}

internal fun completeGoalPeriods(
    movements: List<Pair<LocalDate, Long>>, selected: YearMonth, startDay: Int,
): List<Long> {
    val first = movements.minOfOrNull { it.first } ?: return emptyList()
    return (1L..3L).map { FinancialMonth(selected.minusMonths(it), startDay) }
        .filter { first < it.start }
        .map { period -> reserveMonthlyTotals(movements.filter { it.first in period }.map { it.second }).net }
}

internal data class GoalSchedule(
    val planMonths: Long?,
    val actualMonths: Long?,
    val pace: GoalContributionPace,
)

internal fun goalSchedule(target: Long, balance: Long, planned: Long, actual: List<Long>): GoalSchedule {
    val projection = ReserveReplenishment(target)
    val average = if (actual.size < 2) 0L else actual.fold(BigInteger.ZERO) { sum, cents -> sum + BigInteger.valueOf(cents) }
        .divide(BigInteger.valueOf(actual.size.toLong())).toLong().coerceAtLeast(0)
    return GoalSchedule(projection.estimatedMonths(balance, planned), projection.estimatedMonths(balance, average),
        goalContributionPace(planned, actual))
}
