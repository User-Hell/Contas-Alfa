package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth

internal data class ReserveBalancePoint(val month: YearMonth, val balance: Long, val net: Long)

internal fun reserveBalanceHistory(
    movements: List<Pair<LocalDate, Long>>,
    end: YearMonth,
    startDay: Int,
    months: Int?,
): List<ReserveBalancePoint> {
    require(months == null || months > 0)
    val changes = mutableMapOf<YearMonth, Long>()
    for ((date, cents) in movements) {
        val period = financialCompetence(date, startDay)
        if (period <= end) changes[period] = Math.addExact(changes[period] ?: 0L, cents)
    }
    val first = changes.keys.minOrNull() ?: return emptyList()
    val start = months?.let { maxOf(first, end.minusMonths(it.toLong() - 1)) } ?: first
    var balance = changes.entries.filter { it.key < start }.fold(0L) { sum, entry -> Math.addExact(sum, entry.value) }
    return buildList {
        var month = start
        while (month <= end) {
            val net = changes[month] ?: 0L
            balance = Math.addExact(balance, net)
            add(ReserveBalancePoint(month, balance, net))
            month = month.plusMonths(1)
        }
    }
}
