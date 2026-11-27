package br.com.contasalfa.finance

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.YearMonth

internal sealed interface PurchaseTerms {
    data object Cash : PurchaseTerms
    data class NoInterest(val count: Int) : PurchaseTerms
    data class Price(val count: Int, val monthlyPercent: BigDecimal) : PurchaseTerms
    data class Surcharge(val count: Int, val totalPercent: BigDecimal) : PurchaseTerms
    data class ManualInstallments(val cents: List<Long>) : PurchaseTerms
    data class ManualTotal(val count: Int, val financedTotalCents: Long) : PurchaseTerms
}

internal data class PurchasePayment(val month: YearMonth, val cents: Long)

internal data class PurchaseQuote(
    val principalCents: Long,
    val initialPayment: PurchasePayment?,
    val installments: List<PurchasePayment>,
    val interestCents: Long,
    val adjustmentCents: Long,
) {
    val totalCents get() = (initialPayment?.cents ?: 0L) + installments.sumOf { it.cents }
    val additionalCostCents get() = interestCents + adjustmentCents
    val impactByMonth get() = (listOfNotNull(initialPayment) + installments)
        .groupingBy { it.month }.fold(0L) { total, payment -> total + payment.cents }
}

internal fun quotePurchase(
    cashPriceCents: Long,
    firstMonth: YearMonth,
    terms: PurchaseTerms,
    downPayment: PurchasePayment? = null,
): PurchaseQuote {
    require(cashPriceCents in 1..MAX_AMOUNT_CENTS)
    require(downPayment == null || downPayment.cents in 1..cashPriceCents && downPayment.month <= firstMonth)
    if (terms is PurchaseTerms.Cash) {
        require(downPayment == null)
        return PurchaseQuote(0, PurchasePayment(firstMonth, cashPriceCents), emptyList(), 0, 0)
    }

    val principal = cashPriceCents - (downPayment?.cents ?: 0L)
    val ceiling = MAX_AMOUNT_CENTS - (downPayment?.cents ?: 0L)
    fun split(total: Long, count: Int): List<Long> {
        require(count in 1..60 && total in 0..ceiling)
        return if (total == 0L) emptyList() else installmentAmounts(total, count)
    }
    fun rounded(value: BigDecimal): Long {
        val cents = value.setScale(0, RoundingMode.HALF_UP)
        require(cents <= BigDecimal.valueOf(ceiling))
        return cents.longValueExact()
    }

    val amounts = when (terms) {
        PurchaseTerms.Cash -> error("Cash quote already handled")
        is PurchaseTerms.NoInterest -> split(principal, terms.count)
        is PurchaseTerms.Price -> {
            require(terms.count in 1..60)
            val rate = purchaseRate(terms.monthlyPercent)
            val total = if (principal == 0L || rate.signum() == 0) principal else {
                val factor = BigDecimal.ONE.add(rate).pow(terms.count, MathContext.DECIMAL128)
                val numerator = BigDecimal.valueOf(principal).multiply(rate).multiply(factor)
                    .multiply(BigDecimal.valueOf(terms.count.toLong()))
                rounded(numerator.divide(factor.subtract(BigDecimal.ONE), MathContext.DECIMAL128))
            }
            split(total, terms.count)
        }
        is PurchaseTerms.Surcharge -> {
            val multiplier = BigDecimal.ONE.add(purchaseRate(terms.totalPercent))
            split(rounded(BigDecimal.valueOf(principal).multiply(multiplier)), terms.count)
        }
        is PurchaseTerms.ManualInstallments -> {
            require(terms.cents.size in 1..60 && principal > 0)
            require(terms.cents.all { it in 1..ceiling } && terms.cents.sum() <= ceiling)
            terms.cents
        }
        is PurchaseTerms.ManualTotal -> {
            require(principal > 0 && terms.financedTotalCents > 0)
            split(terms.financedTotalCents, terms.count)
        }
    }
    val difference = amounts.sum() - principal
    return PurchaseQuote(
        principal,
        downPayment,
        amounts.mapIndexed { index, cents -> PurchasePayment(firstMonth.plusMonths(index.toLong()), cents) },
        interestCents = if (terms is PurchaseTerms.Price) difference else 0,
        adjustmentCents = if (terms is PurchaseTerms.Price) 0 else difference,
    )
}

private fun purchaseRate(percent: BigDecimal): BigDecimal {
    require(percent.signum() >= 0 && percent.stripTrailingZeros().scale() <= 8)
    require(percent <= BigDecimal.valueOf(MAX_AMOUNT_CENTS))
    return percent.movePointLeft(2)
}

internal data class PurchaseMonthImpact(
    val month: YearMonth,
    val costCents: Long,
    val freeMarginBeforeCents: Long?,
    val freeMarginAfterCents: Long?,
)

internal fun projectPurchase(quote: PurchaseQuote, freeMarginByMonth: Map<YearMonth, Long>): List<PurchaseMonthImpact> =
    quote.impactByMonth.map { (month, cents) ->
        val margin = freeMarginByMonth[month]
        PurchaseMonthImpact(month, cents, margin, margin?.minus(cents))
    }.sortedBy { it.month }
