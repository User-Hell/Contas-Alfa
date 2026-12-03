package br.com.contasalfa.feature

import br.com.contasalfa.data.CheckoutRecord
import org.junit.Assert.*
import org.junit.Test

class AcquisitionHistoryTest {
    @Test fun keepsSavedTotalsAndRejectsIncompatibleRowsIndividually() {
        val request = """{"date":"2026-12-01","freightCents":5,"discountCents":0,"cashCents":105,"recordFinances":false}"""
        val snapshot = """{"totalCents":105,"products":[{"name":"Livro","costCents":105}],"cards":[],"reversedOn":"2026-12-02"}"""
        val record = CheckoutRecord("one", request, snapshot, null)
        val entry = requireNotNull(decodeAcquisition(record))
        assertEquals(105L, entry.total)
        assertEquals("Livro", entry.title)
        assertTrue(entry.reversed)
        assertFalse(entry.recorded)
        assertNull(decodeAcquisition(record.copy(snapshot = "{}")))
        assertNull(decodeAcquisition(record.copy(request = request.replace("2026-12-01", "2026-12-"))))
    }
}
