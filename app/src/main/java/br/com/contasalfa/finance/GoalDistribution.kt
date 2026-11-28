package br.com.contasalfa.finance

import java.math.BigInteger

internal enum class GoalDistributionMode { EQUAL, PLANNED, PRIORITY }
internal enum class GoalPriority(val weight: Long) { LOW(1), MEDIUM(2), HIGH(3) }
internal enum class GoalStatus { ACTIVE, PAUSED, COMPLETED, ARCHIVED }

internal data class GoalDistributionTarget(
    val id: String,
    val targetCents: Long,
    val savedCents: Long,
    val plannedMonthlyCents: Long,
    val priority: GoalPriority,
    val status: GoalStatus,
) {
    init {
        require(id.isNotBlank() && targetCents > 0 && savedCents >= 0 && plannedMonthlyCents >= 0)
    }
    val capacityCents: Long get() = (targetCents - savedCents).coerceAtLeast(0)
}

internal data class GoalDistribution(val amounts: Map<String, Long>, val unallocatedCents: Long)

private data class GoalShare(val id: String, var capacity: Long, val weight: BigInteger)
private data class GoalQuota(val share: GoalShare, val cents: Long, val remainder: BigInteger)

internal fun suggestGoalDistribution(
    requestedCents: Long,
    freeCents: Long,
    targets: List<GoalDistributionTarget>,
    mode: GoalDistributionMode,
): GoalDistribution {
    require(requestedCents >= 0 && freeCents >= 0)
    require(targets.map { it.id }.toSet().size == targets.size)
    var remaining = minOf(requestedCents, freeCents)
    val goals = targets.sortedBy { it.id }.mapNotNull { goal ->
        val weight = when (mode) {
            GoalDistributionMode.EQUAL -> 1L
            GoalDistributionMode.PLANNED -> goal.plannedMonthlyCents
            GoalDistributionMode.PRIORITY -> goal.priority.weight
        }
        if (goal.status == GoalStatus.ACTIVE && goal.capacityCents > 0 && weight > 0) {
            GoalShare(goal.id, goal.capacityCents, BigInteger.valueOf(weight))
        } else null
    }
    val amounts = mutableMapOf<String, Long>()
    fun assign(goal: GoalShare, cents: Long) {
        if (cents == 0L) return
        amounts[goal.id] = amounts.getOrDefault(goal.id, 0) + cents
        remaining -= cents
        goal.capacity -= cents
    }

    while (remaining > 0) {
        val eligible = goals.filter { it.capacity > 0 }
        if (eligible.isEmpty()) break
        val weightSum = eligible.fold(BigInteger.ZERO) { sum, goal -> sum + goal.weight }
        val total = BigInteger.valueOf(remaining)
        val quotas = eligible.map { goal ->
            val (whole, remainder) = (total * goal.weight).divideAndRemainder(weightSum)
            GoalQuota(goal, whole.toLong(), remainder)
        }
        val capped = quotas.filter { it.cents >= it.share.capacity }
        if (capped.isNotEmpty()) {
            capped.forEach { assign(it.share, it.share.capacity) }
            continue
        }
        quotas.forEach { assign(it.share, it.cents) }
        quotas.sortedWith(compareByDescending<GoalQuota> { it.remainder }.thenBy { it.share.id })
            .take(remaining.toInt()).forEach { assign(it.share, 1) }
    }
    return GoalDistribution(amounts.toSortedMap(), requestedCents - amounts.values.sum())
}
