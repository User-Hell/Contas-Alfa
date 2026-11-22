package br.com.contasalfa.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test
    fun parsesBrazilianMoneyExactly() {
        assertEquals(123456L, parseMoney("R$ 1.234,56"))
        assertEquals(1290L, parseMoney("12,90"))
        assertEquals(5L, parseMoney(",05"))
        assertEquals(1290L, parseMoney("12.90"))
        assertEquals(123400L, parseMoney("1.234"))
    }

    @Test
    fun rejectsInvalidAmounts() {
        listOf("", "0", "-1", "1e6", "1,009", "1.2,34", "1.000.000.000,00")
            .forEach { assertNull(it, parseMoney(it)) }
    }
}
