package br.com.contasalfa.finance

import br.com.contasalfa.data.BankCard
import br.com.contasalfa.data.CardInvoice
import br.com.contasalfa.data.CardPart
import br.com.contasalfa.data.CardPurchase
import br.com.contasalfa.data.CardSnapshot
import br.com.contasalfa.data.FixedCommitment
import java.time.LocalDate
import java.time.YearMonth

internal fun CardSnapshot.invoicesFor(month: YearMonth) = cards.map { invoice(it, month) }

internal fun CardSnapshot.monthlyInvoiceTotal(month: YearMonth) = invoicesFor(month).sumOf { it.total }

internal fun CardSnapshot.overdueInvoices(today: LocalDate): List<CardInvoice> =
    allInvoices().filter { !it.paid && it.remainingCents > 0L && it.due < today }.sortedBy { it.due }

internal data class CardCreditExposure(
    val usedCents: Long,
    val limitCents: Long?,
) {
    val availableCents: Long? get() = limitCents?.let { (it - usedCents).coerceAtLeast(0) }
    val excessCents: Long? get() = limitCents?.let { (usedCents - it).coerceAtLeast(0) }
    val utilization: Float? get() = limitCents?.let { limitUsageRatio(usedCents, it) }
}

internal fun CardSnapshot.creditExposure(card: BankCard): CardCreditExposure =
    CardCreditExposure(invoicesForCard(card).sumOf(CardInvoice::remainingCents), card.limitCents)

internal fun CardSnapshot.invoiceHistory(card: BankCard, year: Int): Map<YearMonth, CardInvoice> =
    invoicesForCard(card).filter { it.month.year == year }.associateBy(CardInvoice::month)

internal data class CardInstallmentOverview(
    val elapsed: Int,
    val current: CardPart?,
    val remainingCount: Int,
    val remainingUniformAmount: Long?,
    val remainingAmount: Long,
    val end: YearMonth?,
)

internal fun CardSnapshot.installmentOverview(purchase: CardPurchase, month: YearMonth): CardInstallmentOverview {
    val parts = parts(purchase)
    val future = parts.filter { it.month > month }
    val uniform = future.firstOrNull()?.cents?.takeIf { cents -> future.all { it.cents == cents } }
    return CardInstallmentOverview(
        elapsed = parts.count { it.month <= month },
        current = parts.lastOrNull { it.month <= month } ?: parts.firstOrNull(),
        remainingCount = future.size,
        remainingUniformAmount = uniform,
        remainingAmount = future.sumOf { it.cents },
        end = parts.lastOrNull()?.month,
    )
}

internal data class CardTimelineInput(val month: YearMonth, val fixed: List<FixedCommitment>, val recurring: Long)

internal data class CardTimelineMonth(
    val month: YearMonth,
    val fixed: List<FixedCommitment>,
    val bill: CardInvoice,
    val fixedCents: Long,
    val recurringCents: Long,
    val freedCents: Long,
) {
    val totalCents = bill.detailed + fixedCents + recurringCents
}

internal fun CardSnapshot.timeline(card: BankCard, entries: List<CardTimelineInput>): List<CardTimelineMonth> =
    entries.mapIndexed { index, entry ->
        val bill = invoice(card, entry.month)
        val nextFixedIds = entries.getOrNull(index + 1)?.fixed?.mapTo(hashSetOf()) { it.id }
        val endingFixed = if (nextFixedIds == null) 0L
            else entry.fixed.filter { it.id !in nextFixedIds }.sumOf { it.cents }
        val endingInstallments = bill.parts.filter { part ->
            part.purchase.count > 1 && parts(part.purchase).lastOrNull()?.month == entry.month
        }.sumOf { it.cents }
        CardTimelineMonth(entry.month, entry.fixed, bill, entry.fixed.sumOf { it.cents }, entry.recurring + bill.remainder,
            endingFixed + endingInstallments)
    }

internal fun CardSnapshot.limitedCreditExposure(): CardCreditExposure? {
    val exposures = cards.filter { it.limitCents != null }.map { creditExposure(it) }
    if (exposures.isEmpty()) return null
    return CardCreditExposure(exposures.sumOf { it.usedCents }, exposures.sumOf { requireNotNull(it.limitCents) })
}

internal data class CardWalletEntry(val card: BankCard, val invoice: CardInvoice, val exposure: CardCreditExposure)

internal data class CardWallet(val entries: List<CardWalletEntry>) {
    val outstandingCents: Long = entries.sumOf { it.exposure.usedCents }
    val invoiceRemainingCents: Long = entries.sumOf { it.invoice.remainingCents }
    val configuredCards: Int = entries.count { it.exposure.availableCents != null }
    val availableCents: Long? = if (configuredCards == 0) null else entries.sumOf { it.exposure.availableCents ?: 0L }
}

internal fun buildCardWallet(snapshot: CardSnapshot, month: YearMonth): CardWallet =
    CardWallet(snapshot.cards.map { card -> CardWalletEntry(card, snapshot.invoice(card, month), snapshot.creditExposure(card)) })

internal fun idealCardUsageCents(limitCents: Long?, targetPercent: Int?): Long? {
    val limit = limitCents?.takeIf { it in 1..MAX_AMOUNT_CENTS } ?: return null
    val percent = targetPercent?.takeIf { it in 1..100 } ?: return null
    return (limit * percent + 50L) / 100L
}

internal data class AnnualInvoiceOverview(
    val invoices: List<CardInvoice>, val paidCents: Long, val settled: Int, val open: Int,
)

internal fun CardSnapshot.annualInvoiceOverview(card: BankCard, year: Int): AnnualInvoiceOverview {
    val invoices = invoiceHistory(card, year).values.sortedByDescending(CardInvoice::month)
    return AnnualInvoiceOverview(invoices, invoices.sumOf(CardInvoice::paidCents), invoices.count { it.paid },
        invoices.count { !it.paid && it.remainingCents > 0L })
}

internal data class ActiveInstallmentTotals(val count: Int, val originalCents: Long, val futureCents: Long)

internal fun CardSnapshot.activeInstallmentTotals(card: BankCard, month: YearMonth): ActiveInstallmentTotals {
    val active = purchases.asSequence().filter { it.cardId == card.id && it.count > 1 && it.stoppedAs == null }
        .map { it to installmentOverview(it, month) }.filter { (_, overview) -> overview.remainingCount > 0 }.toList()
    return ActiveInstallmentTotals(active.size, active.sumOf { (purchase, _) -> purchase.totalCents },
        active.sumOf { (_, overview) -> overview.remainingAmount })
}
