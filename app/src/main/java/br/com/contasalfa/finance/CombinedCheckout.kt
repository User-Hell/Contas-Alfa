package br.com.contasalfa.finance

import java.math.BigDecimal
import java.math.BigInteger
import java.time.LocalDate

internal data class CheckoutProduct(val id: String, val priceCents: Long)

internal data class CheckoutCardComponent(
    val id: String,
    val cardId: String,
    val closingDay: Int,
    val installments: Int,
    val interestPercent: BigDecimal,
    val principalCents: Long?, // Only the last card can receive the residual.
)

internal data class CheckoutCardQuote(val component: CheckoutCardComponent, val quote: PurchaseQuote)

internal data class CombinedCheckout(
    val productCosts: Map<String, Long>,
    val cashCents: Long,
    val cards: List<CheckoutCardQuote>,
) {
    val principalCents: Long get() = productCosts.values.sum()
    val interestCents: Long get() = cards.sumOf { it.quote.additionalCostCents }
    val totalCents: Long get() = Math.addExact(principalCents, interestCents)
    val productCostsWithInterest: Map<String, Long>
        get() = checkoutEffectiveCosts(productCosts, interestCents)
    val exposureByCard: Map<String, Long>
        get() = cards.groupingBy { it.component.cardId }
            .fold(0L) { total, card -> Math.addExact(total, card.quote.totalCents) }
}

internal data class CheckoutProductQuote(
    val prices: Map<String, Long>, val subtotalCents: Long, val principalCents: Long,
) {
    val adjustmentCents: Long get() = principalCents - subtotalCents
}

internal fun checkoutProductQuote(
    products: List<CheckoutProduct>, freightCents: Long, discountCents: Long,
): CheckoutProductQuote {
    require(products.isNotEmpty() && freightCents in 0..MAX_AMOUNT_CENTS && discountCents >= 0)
    val unique = products.distinctBy { it.id }
    val prices = unique.associate { it.id to it.priceCents }
    require(products.all { it.id.isNotBlank() && it.priceCents in 0..MAX_AMOUNT_CENTS && prices[it.id] == it.priceCents })
    val subtotal = prices.values.fold(0L, Math::addExact)
    val gross = Math.addExact(subtotal, freightCents)
    require(discountCents <= gross)
    val principal = gross - discountCents
    require(principal <= MAX_AMOUNT_CENTS)
    return CheckoutProductQuote(prices, subtotal, principal)
}

internal fun quoteCombinedCheckout(
    products: List<CheckoutProduct>,
    freightCents: Long,
    discountCents: Long,
    cashCents: Long,
    cards: List<CheckoutCardComponent>,
    purchaseDate: LocalDate,
    firstMonth: (CheckoutCardComponent) -> java.time.YearMonth = { cardFirstInvoice(purchaseDate, it.closingDay) },
): CombinedCheckout {
    val productQuote = checkoutProductQuote(products, freightCents, discountCents)
    val prices = productQuote.prices
    val principal = productQuote.principalCents
    require(cashCents in 0..principal)
    require(cards.map { it.id }.distinct().size == cards.size)
    var remaining = principal - cashCents
    val payments = cards.mapIndexed { index, card ->
        require(card.id.isNotBlank() && card.cardId.isNotBlank() && card.closingDay in 1..31)
        val amount = card.principalCents ?: run {
            require(index == cards.lastIndex)
            remaining
        }
        require(amount in 1..remaining)
        remaining -= amount
        val quote = quotePurchase(amount, firstMonth(card),
            PurchaseTerms.Surcharge(card.installments, card.interestPercent))
        require(quote.installments.all { it.cents > 0 })
        CheckoutCardQuote(card, quote)
    }
    require(remaining == 0L)
    val freight = allocateCheckoutCents(freightCents, prices)
    val grossByProduct = prices.mapValues { (id, price) -> Math.addExact(price, freight.getValue(id)) }
    val discounts = allocateCheckoutCents(discountCents, grossByProduct)
    val costs = grossByProduct.mapValues { (id, price) -> price - discounts.getValue(id) }
    return CombinedCheckout(costs, cashCents, payments)
}

internal fun checkoutEffectiveCosts(principalByProduct: Map<String, Long>, interestCents: Long): Map<String, Long> {
    require(interestCents >= -principalByProduct.values.sum())
    val allocation = allocateCheckoutCents(kotlin.math.abs(interestCents), principalByProduct)
    return principalByProduct.mapValues { (id, principal) ->
        val change = allocation.getValue(id)
        Math.addExact(principal, if (interestCents < 0) -change else change)
    }
}

private fun allocateCheckoutCents(amount: Long, weights: Map<String, Long>): Map<String, Long> {
    val equalShare = weights.values.all { it == 0L }
    val total = BigInteger.valueOf(if (equalShare) weights.size.toLong() else weights.values.sum())
    val quotas = weights.mapValues { (_, weight) ->
        BigInteger.valueOf(amount).multiply(BigInteger.valueOf(if (equalShare) 1 else weight))
            .divideAndRemainder(total)
    }
    val cents = quotas.mapValues { (_, quota) -> quota[0].longValueExact() }.toMutableMap()
    val remainder = (amount - cents.values.sum()).toInt()
    quotas.entries.sortedWith(compareByDescending<Map.Entry<String, Array<BigInteger>>> { it.value[1] }
        .thenBy { it.key }).take(remainder).forEach { (id, _) -> cents[id] = cents.getValue(id) + 1 }
    return cents
}

internal fun CombinedCheckout.goalFundingCaps(goalByProduct: Map<Long, String>): Map<String, Long> =
    productCosts.entries.mapNotNull { (product, cents) ->
        val goal = product.toLongOrNull()?.let(goalByProduct::get) ?: return@mapNotNull null
        goal to cents
    }.groupingBy { it.first }.fold(0L) { total, (_, cents) -> Math.addExact(total, cents) }
        .mapValues { (_, cents) -> minOf(cents, cashCents) }
