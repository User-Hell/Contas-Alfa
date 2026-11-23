package br.com.contasalfa.finance

import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import java.io.StringWriter
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionTextTest {
    private val date = LocalDate.of(2025, 11, 23)
    private val expense = TransactionEntity(124590, "Café: fatura", TransactionType.EXPENSE,
        date.toEpochDay(), "Alimentação")

    @Test
    fun searchAcceptsTextWithoutAccentsAndExactAmountWithoutGrouping() {
        fun matches(query: String) = expense.matchesSearch(transactionSearchKey(query), parseMoney(query))
        assertTrue(matches(" CAFE "))
        assertTrue(matches("alimentacao"))
        assertTrue(matches("1245,90"))
        assertTrue(matches("45,90"))
        assertFalse(matches("Jantar"))
    }

    @Test
    fun exportsNumericValuesAndEscapesFormattedTextInOneCsvRecord() {
        val output = StringWriter()
        writeTransactionCsv(output, listOf(expense.copy(description = "\"Café\"; almoço", category = "=1+1")))
        assertEquals(
            "\uFEFFData;Tipo;Descrição;Categoria;Valor (R$);Data da compra\r\n" +
                "2025-11-23;Saída;\"\"\"Café\"\"; almoço\";\"'=1+1\";1245,90;\r\n",
            output.toString(),
        )
    }
}
