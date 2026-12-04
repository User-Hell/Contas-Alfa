package br.com.contasalfa.data

import br.com.contasalfa.finance.EssentialFixedSource
import br.com.contasalfa.finance.FinancialMonth
import br.com.contasalfa.finance.MAX_AMOUNT_CENTS
import br.com.contasalfa.finance.financialCompetence
import java.time.LocalDate
import java.time.YearMonth

internal fun essentialInstallmentSources(
    period: FinancialMonth,
    obligations: ObligationSnapshot,
    invoices: List<CardInvoice>,
): List<EssentialFixedSource> {
    val sources = buildList {
        obligations.fixed.filter { !it.income && it.firstInstallment != null }.forEach { item ->
            val end = item.endsBefore?.let(YearMonth::parse) ?: return@forEach
            val first = maxOf(YearMonth.parse(item.starts), YearMonth.from(period.start))
            val parts = generateSequence(first) { it.plusMonths(1) }.takeWhile { it < end }.mapNotNull {
                obligations.fixedAt(ObligationKey(it, item.id))
            }.filter { it.remaining > 0L }.map { it.dueOrEnd to it.remaining }.toList()
            source("installment:fixed:${item.id}", item.name, parts, period)?.let(::add)
        }

        val openLegacyParts = obligations.parts.map { it.key.month }.distinct().flatMap { month ->
            obligations.statement(month).partBalances().filter { (_, open) -> open > 0 }
        }
        openLegacyParts.filter { (part, _) -> part.count > 1 }.groupBy { (part, _) -> part.entry.creditGroup }
            .forEach { (group, parts) ->
                group?.let {
                    source("installment:legacy:$it", parts.first().first.name, parts.map { (part, open) -> part.due to open }, period)
                        ?.let(::add)
                }
            }

        invoices.filter { it.remainingCents > 0L }.flatMap { invoice ->
            invoice.parts.filter { it.purchase.count > 1 }.map { part -> part to invoice.due }
        }.groupBy { (part, _) -> part.purchase.id }.forEach { (id, parts) ->
            source("installment:card:$id", parts.first().first.purchase.name,
                parts.map { (part, due) -> due to part.cents }, period)?.let(::add)
        }
    }
    return sources.sortedWith(compareBy({ it.name.lowercase() }, { it.id }))
}

private fun source(
    id: String,
    name: String,
    parts: List<Pair<LocalDate, Long>>,
    period: FinancialMonth,
): EssentialFixedSource? {
    val eligible = parts.filter { (due, cents) -> due >= period.start && cents > 0L }
    val first = eligible.minOfOrNull { it.first } ?: return null
    val startDay = period.startDay
    val next = financialCompetence(first, startDay)
    val estimate = eligible.filter { financialCompetence(it.first, startDay) == next }.sumOf { it.second }
    if (estimate !in 1..MAX_AMOUNT_CENTS) return null
    return EssentialFixedSource(id, name, estimate, 1, lastDue = eligible.maxOf { it.first })
}
