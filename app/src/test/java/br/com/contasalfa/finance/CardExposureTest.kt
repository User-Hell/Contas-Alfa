package br.com.contasalfa.finance

import br.com.contasalfa.data.BankCard
import br.com.contasalfa.data.CardPurchase
import br.com.contasalfa.data.CardSnapshot
import br.com.contasalfa.data.SavedCardInvoice
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardExposureTest {
    @Test fun exposureUsesOpenInvoicesAcrossMonthsWithoutCountingTheirPartsTwice() {
        val month = YearMonth.of(2026, 11)
        val card = BankCard("card", "Cartão", 0, 20, 25, 150_000)
        val other = card.copy(id = "other", limitCents = null)
        val purchase = CardPurchase("purchase", card.id, 90_001, 2, month.atDay(1).toEpochDay(),
            month.toString(), "Compra", "")
        val saved = SavedCardInvoice(card.id, month.toString(), 48_000, null, null)
        val open = CardSnapshot(listOf(card, other), listOf(purchase), listOf(saved))
        assertEquals(48_000L, open.invoice(card, month).total)
        assertEquals(93_000L, open.creditExposure(card).usedCents)
        assertEquals(57_000L, open.creditExposure(card).availableCents)
        assertNull(open.creditExposure(other).availableCents)

        val paid = open.copy(invoices = listOf(saved.copy(paidEpochDay = month.atDay(25).toEpochDay())))
        assertEquals(45_000L, paid.creditExposure(card).usedCents)
        assertEquals(105_000L, paid.creditExposure(card).availableCents)
        assertEquals(0L, open.creditExposure(card.copy(limitCents = 90_000)).availableCents)
        assertEquals(3_000L, open.creditExposure(card.copy(limitCents = 90_000)).excessCents)
    }
}
