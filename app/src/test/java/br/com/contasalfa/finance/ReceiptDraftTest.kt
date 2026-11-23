package br.com.contasalfa.finance

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReceiptDraftTest {
    @Test
    fun prefersAmountDueAndReadsBrazilianDate() {
        val draft = receiptDraft("""
            MERCADO CENTRAL
            23/10/2026
            Subtotal 1.345,90
            Valor total R$ 1.245,90
            Troco 100,00
        """.trimIndent(), LocalDate.of(2026, 11, 22))
        assertEquals(124590L, draft.amount)
        assertEquals("MERCADO CENTRAL", draft.description)
        assertEquals(LocalDate.of(2026, 10, 23), draft.date)
    }

    @Test
    fun leavesConflictingTotalsAndFutureDateForManualReview() {
        val draft = receiptDraft("Total 20,00\nTotal 30,00\n05/01/2027", LocalDate.of(2026, 11, 22))
        assertNull(draft.amount)
        assertNull(draft.date)
    }

    @Test
    fun readsTotalOnNextLineAndIgnoresSubtotal() {
        assertEquals(4090L, receiptDraft("Subtotal 50,90\nTOTAL A PAGAR\nR$ 40,90").amount)
        assertNull(receiptDraft("Subtotal 50,90\nTroco 10,00").amount)
    }
}
