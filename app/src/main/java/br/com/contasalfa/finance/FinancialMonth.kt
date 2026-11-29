package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth

internal data class FinancialMonth(val competence: YearMonth, val startDay: Int = 1) {
    init { require(startDay in 1..31) }

    val start: LocalDate = competence.atDay(startDay.coerceAtMost(competence.lengthOfMonth()))
    val endExclusive: LocalDate = competence.plusMonths(1).let { next ->
        next.atDay(startDay.coerceAtMost(next.lengthOfMonth()))
    }

    operator fun contains(date: LocalDate): Boolean = date >= start && date < endExclusive
}

internal fun financialCompetence(date: LocalDate, startDay: Int): YearMonth {
    val civilMonth = YearMonth.from(date)
    return if (date in FinancialMonth(civilMonth, startDay)) civilMonth else civilMonth.minusMonths(1)
}
