package br.com.contasalfa.finance

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

internal data class ScenarioCardPayment(
    val cardId: String,
    val name: String,
    val closingDay: Int,
    val dueDay: Int,
    val count: Int,
    val interest: BigDecimal,
    val principalCents: Long?,
    val availableCents: Long?,
)

internal data class ScenarioPurchase(
    val date: LocalDate,
    val priceCents: Long,
    val cashCents: Long,
    val cards: List<ScenarioCardPayment>,
) {
    init {
        require(priceCents > 0L && cards.all { it.dueDay in 1..31 && it.name.isNotBlank() &&
            (it.availableCents == null || it.availableCents >= 0L) })
    }

    fun quote() = quoteCombinedCheckout(listOf(CheckoutProduct("scenario-purchase", priceCents)), 0, 0, cashCents,
        cards.mapIndexed { index, card ->
            CheckoutCardComponent(index.toString(), card.cardId, card.closingDay, card.count, card.interest, card.principalCents)
        }, date)

    fun schedule(): List<ScenarioPurchasePayment> = buildList {
        val quote = quote()
        if (quote.cashCents > 0L) add(ScenarioPurchasePayment(YearMonth.from(date), date, quote.cashCents, null))
        quote.cards.zip(cards).forEach { (payment, card) ->
            payment.quote.installments.forEach { part ->
                add(ScenarioPurchasePayment(part.month, cardDue(part.month, card.closingDay, card.dueDay), part.cents, card.name))
            }
        }
    }

    fun creditWarnings(quote: CombinedCheckout = quote()): List<String> =
        cards.distinctBy { it.cardId }.mapNotNull { card ->
            val available = card.availableCents ?: return@mapNotNull null
            card.name.takeIf { quote.exposureByCard.getValue(card.cardId) > available }
        }

    fun monthlyCosts(startDay: Int? = null) = schedule().groupingBy { payment ->
        startDay?.let { financialCompetence(payment.due, it) } ?: payment.month
    }
        .fold(0L) { total, payment -> Math.addExact(total, payment.cents) }
}

internal data class ScenarioPurchasePayment(val month: YearMonth, val due: LocalDate, val cents: Long, val cardName: String?)
internal data class ScenarioPurchaseDateImpact(
    val date: LocalDate,
    val lowestMargin: Long?,
    val uncovered: List<YearMonth>,
    val preexistingDeficit: Boolean,
)

internal fun FinancialScenario.comparePurchaseDates(
    purchase: ScenarioPurchase,
    dates: List<LocalDate>,
): List<ScenarioPurchaseDateImpact> {
    val baseline = months().associateBy { it.month }
    return dates.distinct().map { date ->
        val costs = purchase.copy(date = date).monthlyCosts(reference.startDay)
        val start = reference.competence(date)
        val end = maxOf(start, costs.keys.maxOrNull() ?: start)
        val period = generateSequence(start) { it.plusMonths(1) }.takeWhile { it <= end }.toList()
        val unknown = period.filter { baseline[it]?.simulatedCents == null }
        ScenarioPurchaseDateImpact(date, if (unknown.isEmpty()) period.minOf { month ->
            Math.subtractExact(checkNotNull(baseline.getValue(month).simulatedCents), costs.getOrDefault(month, 0L))
        } else null, unknown, period.any { (baseline[it]?.simulatedCents ?: 0L) < 0L })
    }
}
