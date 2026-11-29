package br.com.contasalfa.finance

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class CombinedCheckoutTest {
    private val date = LocalDate.of(2026, 12, 20)

    @Test fun repeatedCardAggregatesEachComponentWithItsOwnInterestAndSchedule() {
        val result = quoteCombinedCheckout(listOf(CheckoutProduct("p", 250_000)), 0, 0, 75_000,
            listOf(
                CheckoutCardComponent("a", "card", 15, 5, BigDecimal("10"), 100_000),
                CheckoutCardComponent("b", "card", 15, 3, BigDecimal.ZERO, null),
            ), date)
        assertEquals(260_000L, result.totalCents)
        assertEquals(mapOf("card" to 185_000L), result.exposureByCard)
        assertEquals(listOf(110_000L, 75_000L), result.cards.map { it.quote.totalCents })
        assertEquals(cardFirstInvoice(date, 15), result.cards[0].quote.installments.first().month)
    }

    @Test fun productOverlapAndRoundingPreserveTheAcquisitionPrincipal() {
        val result = quoteCombinedCheckout(listOf(
            CheckoutProduct("b", 100), CheckoutProduct("a", 100), CheckoutProduct("a", 100),
        ), 3, 1, 202, emptyList(), date)
        assertEquals(mapOf("a" to 101L, "b" to 101L), result.productCosts)
        assertEquals(202L, result.totalCents)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnassignedPrincipal() {
        quoteCombinedCheckout(listOf(CheckoutProduct("p", 100)), 0, 0, 1, emptyList(), date)
    }
}
