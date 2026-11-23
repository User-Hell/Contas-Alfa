package br.com.contasalfa.finance

import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import java.time.LocalDate
import java.time.YearMonth

internal data class CalendarDay(
    val date: LocalDate,
    val entries: List<TransactionEntity>,
    val incomeCents: Long,
    val expenseCents: Long,
)

internal fun ledgerCalendar(month: YearMonth, transactions: List<TransactionEntity>): List<List<CalendarDay?>> {
    val start = month.atDay(1)
    val first = start.toEpochDay()
    val count = month.lengthOfMonth()
    val byDay = transactions.groupBy { it.dateEpochDay }
    val padding = start.dayOfWeek.value - 1
    val gridSize = ((padding + count + 6) / 7) * 7
    return List(gridSize) { cell ->
        val index = cell - padding
        if (index !in 0 until count) null else {
            val entries = byDay[first + index].orEmpty()
            CalendarDay(
                month.atDay(index + 1), entries,
                entries.filter { it.type == TransactionType.INCOME }.sumOf { it.amountCents },
                entries.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountCents },
            )
        }
    }.chunked(7)
}
