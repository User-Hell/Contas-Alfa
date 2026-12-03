package br.com.contasalfa.finance

import br.com.contasalfa.data.FixedOccurrence
import java.time.LocalDate
import java.time.YearMonth

internal data class FixedRealization(val fixedId: String, val name: String, val income: Boolean, val date: LocalDate, val cents: Long)

internal fun fixedRealizations(occurrences: List<FixedOccurrence>, year: Int): List<FixedRealization> =
    occurrences.asSequence().filter { it.item.firstInstallment == null }.flatMap { occurrence ->
        occurrence.settlement.movements.asSequence()
            .filter { it.cents > 0L && it.date.year == year }
            .map { FixedRealization(occurrence.item.id, occurrence.item.name, occurrence.item.income, it.date, it.cents) }
    }.sortedWith(compareByDescending<FixedRealization> { it.date }.thenBy { it.name }.thenBy { it.fixedId }).toList()

internal data class FixedHistoryTotals(
    val byMonth: Map<YearMonth, List<FixedRealization>>,
) {
    val monthly = byMonth.mapValues { (_, rows) -> rows.sumOf { it.cents } }
    val total = monthly.values.sum()
    val average = total.takeIf { monthly.isNotEmpty() }?.div(monthly.size)
}

internal fun fixedHistoryTotals(rows: List<FixedRealization>, income: Boolean, fixedId: String?): FixedHistoryTotals =
    FixedHistoryTotals(rows.filter { it.income == income && (fixedId == null || it.fixedId == fixedId) }
        .groupBy { YearMonth.from(it.date) })
