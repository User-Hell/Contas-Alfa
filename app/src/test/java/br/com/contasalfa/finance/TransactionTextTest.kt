package br.com.contasalfa.finance

import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import java.io.StringWriter
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionTextTest {
    private val date = LocalDate.of(2025, 11, 23)
    private val expense = TransactionEntity(124590, "Café: fatura", TransactionType.EXPENSE,
        date.toEpochDay(), "Alimentação")

    @Test
    fun annualRecurrenceReturnsInItsOriginalMonthAndNeverRunsBeforeItsStart() {
        val start = YearMonth.of(2025, 11)
        assertTrue(isScheduledFixedMonth(start, start, 12))
        assertFalse(isScheduledFixedMonth(start, start.minusYears(1), 12))
        assertFalse(isScheduledFixedMonth(start, start.plusMonths(1), 12))
        assertTrue(isScheduledFixedMonth(start, start.plusYears(1), 12))
        assertTrue(isScheduledFixedMonth(start, start.plusMonths(3), 3))
    }

    @Test
    fun ledgerSummaryReconcilesMonthlyAndFilteredEntriesWithoutChangingSource() {
        val entries = listOf(
            expense.copy(amountCents = 100_000, description = "Salário", type = TransactionType.INCOME),
            expense.copy(amountCents = 30_000, description = "Mercado"),
            expense.copy(amountCents = 5_000, description = "Café"),
        )
        val month = YearMonth.from(date)
        fun balance(rows: List<TransactionEntity>) =
            calculateMonthlyBudget(summaryFromRealizedLedger(month, rows), date).realBalanceCents

        val selected = entries.filter { it.matchesSearch(transactionSearchKey("cafe"), null) }
        assertEquals(-5_000L, balance(selected))
        assertEquals(65_000L, balance(entries))
        assertEquals(0L, balance(emptyList()))
    }

    @Test
    fun recurringDueDateClampsEachMonthWithoutLosingTheConfiguredDay() {
        val months = listOf("2023-02", "2024-02", "2024-04", "2024-05")
        assertEquals(listOf(28, 29, 30, 31), months.map {
            obligationDueDate(YearMonth.parse(it), 31)?.dayOfMonth
        })
    }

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
