package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth

internal fun creditSchedule(amount: Long, firstDue: LocalDate, count: Int): List<Pair<LocalDate, Long>> {
    require(count in 1..60 && amount >= count)
    return List(count) { index ->
        val month = YearMonth.from(firstDue).plusMonths(index.toLong())
        val date = month.atDay(firstDue.dayOfMonth.coerceAtMost(month.lengthOfMonth()))
        date to (amount / count + if (index < amount % count) 1L else 0L)
    }
}
