package br.com.contasalfa.finance

import java.math.BigDecimal
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PurchaseSimulationTest {
    private val december = YearMonth.of(2026, 12)
    private val january = december.plusMonths(1)

    @Test fun cashAndFullEntryUseOnePayment() {
        val cash = quotePurchase(10_000, december, PurchaseTerms.Cash)
        val fullEntry = quotePurchase(10_000, january, PurchaseTerms.Price(4, BigDecimal("5")), PurchasePayment(december, 10_000))
        assertEquals(mapOf(december to 10_000L), cash.impactByMonth)
        assertEquals(cash, fullEntry)
    }

    @Test fun zeroRateSplitsCentsAcrossCalendarYears() {
        val entry = PurchasePayment(december, 5_000)
        val plain = quotePurchase(15_001, january, PurchaseTerms.NoInterest(3), entry)
        assertEquals(plain, quotePurchase(15_001, january, PurchaseTerms.Price(3, BigDecimal.ZERO), entry))
        assertEquals(listOf(3_334L, 3_334L, 3_333L), plain.installments.map(PurchasePayment::cents))
        assertEquals(january.plusMonths(2), plain.installments.last().month)
        assertEquals(15_001L, plain.totalCents)
    }

    @Test fun priceInterestIsCalculatedOnPrincipalAfterTheEntry() {
        val quote = quotePurchase(15_000, january, PurchaseTerms.Price(2, BigDecimal("10")), PurchasePayment(december, 5_000))
        assertEquals(10_000L, quote.principalCents)
        assertEquals(listOf(5_762L, 5_762L), quote.installments.map(PurchasePayment::cents))
        assertEquals(1_524L, quote.interestCents)
        assertEquals(16_524L, quote.totalCents)
    }

    @Test fun manualAndPercentAdjustmentsIncludeDiscounts() {
        val entry = PurchasePayment(january, 5_000)
        val surcharge = quotePurchase(15_000, january, PurchaseTerms.Surcharge(2, BigDecimal("12")), entry)
        val manual = quotePurchase(15_000, january, PurchaseTerms.ManualInstallments(listOf(5_500, 5_700)), entry)
        val discount = quotePurchase(15_000, january, PurchaseTerms.ManualTotal(2, 9_001), entry)
        assertEquals(1_200L, surcharge.adjustmentCents)
        assertEquals(surcharge.totalCents, manual.totalCents)
        assertEquals(10_500L, manual.impactByMonth[january])
        assertEquals(-999L, discount.additionalCostCents)
        assertEquals(0L, discount.interestCents)
        assertEquals(listOf(4_501L, 4_500L), discount.installments.map(PurchasePayment::cents))
    }

    @Test fun projectedMarginDistinguishesKnownZeroFromMissingPlanning() {
        val quote = quotePurchase(300, december, PurchaseTerms.NoInterest(3))
        assertEquals(
            listOf(
                PurchaseMonthImpact(december, 100, 250, 150),
                PurchaseMonthImpact(january, 100, 0, -100),
                PurchaseMonthImpact(january.plusMonths(1), 100, null, null),
            ),
            projectPurchase(quote, mapOf(december to 250, january to 0)),
        )
    }

    @Test fun rejectsInvalidRatesAmountsCountsAndDates() {
        assertThrows(IllegalArgumentException::class.java) { quotePurchase(1, january, PurchaseTerms.NoInterest(2)) }
        assertThrows(IllegalArgumentException::class.java) { quotePurchase(100, january, PurchaseTerms.NoInterest(0)) }
        assertThrows(IllegalArgumentException::class.java) { quotePurchase(100, january, PurchaseTerms.Price(3, BigDecimal("-1"))) }
        assertThrows(IllegalArgumentException::class.java) { quotePurchase(100, january, PurchaseTerms.NoInterest(2), PurchasePayment(december, 101)) }
        assertThrows(IllegalArgumentException::class.java) { quotePurchase(100, december, PurchaseTerms.NoInterest(2), PurchasePayment(january, 10)) }
        assertThrows(IllegalArgumentException::class.java) { quotePurchase(MAX_AMOUNT_CENTS, january, PurchaseTerms.Surcharge(2, BigDecimal.ONE)) }
        assertThrows(IllegalArgumentException::class.java) { quotePurchase(100, january, PurchaseTerms.ManualInstallments(listOf(0, 100))) }
    }
}
