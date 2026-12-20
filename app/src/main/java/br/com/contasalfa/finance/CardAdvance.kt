package br.com.contasalfa.finance

import br.com.contasalfa.data.BankCard
import br.com.contasalfa.data.CardPart
import br.com.contasalfa.data.CardPurchase
import br.com.contasalfa.data.CardSnapshot
import java.time.LocalDate
import java.time.YearMonth

internal data class CardAdvance(val index: Int, val destination: YearMonth, val discountCents: Long)

internal fun CardPurchase.advances(): List<CardAdvance> =
    decodeCardAdvances(advancedParts, start, count, totalCents)

internal fun encodeCardAdvances(values: List<CardAdvance>): String? =
    values.sortedBy { it.index }.takeIf { it.isNotEmpty() }?.joinToString(";") {
        "${it.index}:${it.destination}:${it.discountCents}"
    }

internal fun decodeCardAdvances(raw: String?, start: YearMonth, count: Int, total: Long): List<CardAdvance> {
    if (raw == null) return emptyList()
    val originals = installmentAmounts(total, count)
    val rows = raw.split(';')
    require(rows.size in 1..count && raw.length <= 1024)
    return rows.map { encoded ->
        val parts = encoded.split(':')
        require(parts.size == 3)
        val index = parts[0].toInt()
        val destination = YearMonth.parse(parts[1])
        val discount = parts[2].toLong()
        require(index in 2..count && destination >= start && destination < start.plusMonths(index.toLong() - 1))
        require(discount in 0 until originals[index - 1])
        CardAdvance(index, destination, discount)
    }.also { result -> require(result.map { it.index }.distinct().size == result.size) }
}

internal fun CardSnapshot.requireInvoicesEditable(
    card: BankCard,
    months: List<YearMonth>,
    message: String = "Reabra pagamentos e remova ajustes das faturas envolvidas.",
) {
    requireUnlocked(card.id, months)
    months.distinct().forEach { month ->
        val bill = invoice(card, month)
        require(bill.settlement.movements.isEmpty() && bill.saved?.expectedCents == null && bill.saved?.actualCents == null) {
            message
        }
    }
}

internal fun CardSnapshot.previewCardAdvance(
    card: BankCard, purchase: CardPurchase, move: CardAdvance, today: LocalDate,
): CardPart {
    require(purchase.cardId == card.id && purchase.stopMonth == null && purchase.advances().none { it.index == move.index })
    val source = parts(purchase).single { it.index == move.index }
    require(move.index > 1 && move.destination >= maxOf(purchase.start, cardFirstInvoice(today, card.closeDay)))
    require(move.destination < source.month && move.discountCents in 0 until source.cents)
    requireInvoicesEditable(card, listOf(source.month, move.destination))
    return source
}
