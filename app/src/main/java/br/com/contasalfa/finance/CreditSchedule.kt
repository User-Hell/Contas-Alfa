package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.YearMonth

internal fun creditSchedule(amount: Long, firstDue: LocalDate, count: Int): List<Pair<LocalDate, Long>> {
    return installmentAmounts(amount, count).mapIndexed { index, cents ->
        val month = YearMonth.from(firstDue).plusMonths(index.toLong())
        val date = month.atDay(firstDue.dayOfMonth.coerceAtMost(month.lengthOfMonth()))
        date to cents
    }
}

internal fun installmentAmounts(total: Long, count: Int): List<Long> {
    require(count in 1..60 && total >= count)
    val base = total / count
    val extra = total % count
    return List(count) { index -> base + if (index < extra) 1L else 0L }
}

internal fun financingTotal(inputCents: Long, installmentCount: Int, inputIsInstallment: Boolean): Long? {
    if (installmentCount !in 1..60 || inputCents !in 1..MAX_AMOUNT_CENTS) return null
    val count = if (inputIsInstallment) installmentCount else 1
    return (inputCents * count).takeIf { it <= MAX_AMOUNT_CENTS }
}
