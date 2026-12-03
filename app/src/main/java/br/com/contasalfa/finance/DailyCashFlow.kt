package br.com.contasalfa.finance

import java.time.LocalDate

internal data class CashFlowPoint(val date: LocalDate, val previousCents: Long, val netCents: Long) {
    val accumulatedCents: Long get() = previousCents + netCents
}

// The ledger calendar supplies consecutive days in chronological order.
internal fun dailyCashFlow(days: List<CalendarDay>, today: LocalDate): List<CashFlowPoint> {
    var accumulated = 0L
    return days.asSequence().filter { it.date <= today }.map { day ->
        CashFlowPoint(day.date, accumulated, day.incomeCents - day.expenseCents)
            .also { accumulated = it.accumulatedCents }
    }.toList()
}
