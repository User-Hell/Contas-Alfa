package br.com.contasalfa.data

import java.time.LocalDate
import java.time.YearMonth

private const val PREFIX = "fixed-day:"

internal data class DatedFixedOccurrence(val seriesId: String, val due: LocalDate) {
    val key get() = ObligationKey(YearMonth.from(due), "$PREFIX$seriesId:${due.toEpochDay()}")
}

internal fun isDatedFixedOccurrenceId(id: String) = id.startsWith(PREFIX)

internal fun decodeDatedFixedOccurrence(id: String): DatedFixedOccurrence? {
    if (!isDatedFixedOccurrenceId(id)) return null
    val parts = id.removePrefix(PREFIX).split(':')
    if (parts.size != 2 || parts[0].isBlank()) return null
    return runCatching { DatedFixedOccurrence(parts[0], LocalDate.ofEpochDay(parts[1].toLong())) }.getOrNull()
}

internal fun FixedItem.datesIn(month: YearMonth): Sequence<LocalDate> {
    val anchor = firstDueEpochDay ?: return emptySequence()
    val step = intervalDays?.takeIf { it == 7 || it == 14 }?.toLong() ?: return emptySequence()
    val start = month.atDay(1).toEpochDay()
    val last = month.atEndOfMonth().toEpochDay()
    val since = (start - anchor).coerceAtLeast(0)
    val first = anchor + (since + step - 1) / step * step
    return generateSequence(first) { it + step }.takeWhile { it <= last }.map(LocalDate::ofEpochDay)
}
