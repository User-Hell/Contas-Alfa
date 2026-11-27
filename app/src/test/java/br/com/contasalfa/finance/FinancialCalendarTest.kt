package br.com.contasalfa.finance

import br.com.contasalfa.data.BankCard
import br.com.contasalfa.data.CardPurchase
import br.com.contasalfa.data.CardSnapshot
import br.com.contasalfa.data.FixedAmountRevision
import br.com.contasalfa.data.FixedItem
import br.com.contasalfa.data.ObligationPaymentRow
import br.com.contasalfa.data.ObligationSnapshot
import br.com.contasalfa.data.PaymentHistory
import br.com.contasalfa.data.RecordedPayment
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.data.paymentEntry
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialCalendarTest {
    private val december = YearMonth.of(2026, 12)
    private val january = december.plusMonths(1)

    @Test
    fun futureFixedRevisionPreservesEarlierMonthsAndAnOccurrenceWithAnExistingPartialPayment() {
        val rent = FixedItem("rent", "Aluguel", 50_000L, false, december.toString())
        val paid = record(january, rent.id, december.atDay(30), 15_000L, false, rent.cents)
        val snapshot = ObligationSnapshot(
            listOf(rent), history(paid), emptyList(), emptyList(), emptyList(),
            listOf(FixedAmountRevision(rent.id, january.toString(), 60_000L)),
        )

        assertEquals(50_000L, snapshot.fixedAt(december).single().amount)
        assertEquals(35_000L, snapshot.fixedAt(january).single().remaining)
        assertEquals(60_000L, snapshot.fixedAt(january.plusMonths(1)).single().original)
    }

    @Test
    fun scheduledAndReceivedIncomeUseDistinctDatesAndOnlyReceiptAffectsTotals() {
        val due = december.atDay(8)
        val actualDate = december.atDay(6)
        val income = FixedItem("payroll", "Salário", 123_000L, true, december.toString(), dueDay = 8)
        val history = history(record(december, income.id, actualDate, income.cents, true, income.cents))
        val snapshot = obligations(history, listOf(income))
        val payment = paymentEntry(snapshot.fixedAt(december).single().settlement.movements.single(),
            income.name, true, "Fixos")
        val calendar = financialCalendar(december, listOf(payment), snapshot, CardSnapshot(), december.atDay(10))

        val expected = calendar.day(due).events.single()
        assertEquals(CalendarEventType.EXPECTED_INCOME, expected.type)
        assertEquals(0L, expected.remainingCents)
        assertFalse(expected.overdue)
        assertEquals(0L, calendar.day(due).ledger.incomeCents)
        val received = calendar.day(actualDate).events.single()
        assertEquals(CalendarEventType.INCOME_RECEIVED, received.type)
        assertEquals(expected.source, received.source)
        assertEquals(income.cents, calendar.day(actualDate).ledger.incomeCents)
    }

    @Test
    fun marksUnpaidAndPartiallyPaidExpensesOverdueButPreservesOriginalDueAfterSettlement() {
        val rent = FixedItem("rent", "Aluguel", 50_000L, false, december.toString(), dueDay = 10)
        val partialDate = december.atDay(11)
        val partial = record(december, rent.id, partialDate, 15_000L, false, rent.cents)
        val today = january.atDay(7)
        val open = obligations(history(partial), listOf(rent))
        val partialEntry = paymentEntry(open.fixedAt(december).single().settlement.movements.single(),
            rent.name, false, "Fixos")
        val openCalendar = financialCalendar(december, listOf(partialEntry), open, CardSnapshot(), today)

        val openDue = openCalendar.day(december.atDay(10)).events.single()
        assertTrue(openDue.overdue)
        assertEquals(35_000L, openDue.remainingCents)
        assertEquals(0L, openCalendar.day(december.atDay(10)).ledger.expenseCents)
        assertEquals(15_000L, openCalendar.day(partialDate).ledger.expenseCents)

        val settlementDate = january.atDay(2)
        val closed = obligations(history(partial, record(december, rent.id, settlementDate, 35_000L,
            true, rent.cents, id = 2)), listOf(rent))
        val settlement = closed.fixedAt(december).single().settlement.movements.last()
        val settlementEntry = paymentEntry(settlement, rent.name, false, "Fixos")
        val historic = financialCalendar(december, listOf(partialEntry), closed, CardSnapshot(), today)
        val closedDue = historic.day(december.atDay(10)).events.single()
        assertFalse(closedDue.overdue)
        assertEquals(0L, closedDue.remainingCents)
        assertEquals(50_000L, closedDue.amountCents)

        val current = financialCalendar(january, listOf(settlementEntry), closed, CardSnapshot(), today)
        val posted = current.day(settlementDate).events.single()
        assertEquals(CalendarEventType.PAYMENT, posted.type)
        assertEquals(closedDue.source, posted.source)
        assertEquals(35_000L, current.day(settlementDate).ledger.expenseCents)
    }

    @Test
    fun includesCardInstallmentsOnActualInvoiceDueDayAcrossYearBoundary() {
        val card = BankCard("card", "Cartão", 0L, closeDay = 25, dueDay = 5, limitCents = null)
        val cardPart = CardPurchase("phone", card.id, 25_000L, 2, december.atDay(10).toEpochDay(),
            december.toString(), "Celular", "Eletrônicos")
        val cards = CardSnapshot(listOf(card), purchases = listOf(cardPart))
        val due = january.atDay(5)
        val calendar = financialCalendar(january, emptyList(), obligations(), cards, january.atDay(6))
        val day = calendar.day(due)
        val invoice = day.events.single { it.type == CalendarEventType.INVOICE_DUE }
        val installment = day.events.single { it.type == CalendarEventType.INSTALLMENT_DUE }

        assertEquals(CalendarEventSource.CardBill(card.id, december), invoice.source)
        assertEquals(invoice.source, installment.source)
        assertEquals(12_500L, invoice.remainingCents)
        assertTrue(invoice.overdue)
        assertEquals("1/2", installment.installment)
        assertTrue(installment.includedInInvoice)
        assertNull(installment.remainingCents)
        assertEquals(0L, day.ledger.expenseCents)
    }

    @Test
    fun showsManualInstallmentsAndLeavesItemsWithoutADueDateUndated() {
        val undated = FixedItem("projected", "Renda eventual", 800L, true, december.toString())
        val due = december.atDay(12)
        val installment = TransactionEntity(2500L, "Fone", TransactionType.EXPENSE,
            due.toEpochDay(), "Compras", id = 9, creditGroup = "historic")
        val snapshot = obligations(fixed = listOf(undated), details = listOf(installment))
        val calendar = financialCalendar(december, emptyList(), snapshot, CardSnapshot(), december.atDay(15))

        assertEquals(CalendarEventType.EXPECTED_INCOME, calendar.undated.single().type)
        assertNull(calendar.undated.single().date)
        val dueEvent = calendar.day(due).events.single()
        assertEquals(CalendarEventType.INSTALLMENT_DUE, dueEvent.type)
        assertTrue(dueEvent.includedInInvoice)
        assertTrue(dueEvent.overdue)
        assertEquals(0L, calendar.day(due).ledger.expenseCents)
        val invoice = calendar.day(december.atEndOfMonth()).events.single()
        assertEquals(CalendarEventType.INVOICE_DUE, invoice.type)
        assertEquals(2500L, invoice.remainingCents)
    }

    private fun FinancialCalendar.day(date: LocalDate) =
        weeks.flatten().filterNotNull().single { it.date == date }

    private fun obligations(
        history: PaymentHistory = history(),
        fixed: List<FixedItem> = emptyList(),
        details: List<TransactionEntity> = emptyList(),
    ) = ObligationSnapshot(fixed, history, details, emptyList(), emptyList())

    private fun history(vararg rows: RecordedPayment) = PaymentHistory(emptyList(), rows.toList())

    private fun record(
        month: YearMonth,
        obligationId: String,
        date: LocalDate,
        paid: Long,
        settled: Boolean,
        planned: Long,
        id: Long = 1,
    ) = RecordedPayment(id, ObligationPaymentRow(month.toString(), obligationId, date.toEpochDay(),
        paid, settled, planned))
}
