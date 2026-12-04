package br.com.contasalfa.finance

import br.com.contasalfa.data.CardInvoice
import br.com.contasalfa.data.CardSnapshot
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.ObligationSnapshot
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.data.isManagedPayment
import java.time.LocalDate
import java.time.YearMonth

internal enum class CalendarEventType {
    EXPECTED_INCOME, INCOME_RECEIVED, FIXED_DUE, INSTALLMENT_DUE, INVOICE_DUE, PAYMENT,
}

internal sealed interface CalendarEventSource {
    data class LedgerEntry(val id: Long) : CalendarEventSource
    data class Commitment(val item: FixedCommitment) : CalendarEventSource
    data class Statement(val month: YearMonth) : CalendarEventSource
    data class CardBill(val cardId: String, val month: YearMonth) : CalendarEventSource
}

internal data class FinancialCalendarEvent(
    val type: CalendarEventType,
    val title: String,
    val date: LocalDate?,
    val amountCents: Long,
    val source: CalendarEventSource,
    val remainingCents: Long? = null,
    val overdue: Boolean = false,
    val installment: String? = null,
    val includedInInvoice: Boolean = false,
)

internal data class FinancialCalendarDay(
    val ledger: CalendarDay,
    val events: List<FinancialCalendarEvent>,
) {
    val date: LocalDate get() = ledger.date
}

internal data class FinancialCalendar(
    val weeks: List<List<FinancialCalendarDay?>>,
    val undated: List<FinancialCalendarEvent>,
    val period: FinancialMonth,
    val projectionBase: CalendarProjectionBase? = null,
    val confirmedOpeningCents: Long? = null,
)

internal fun financialCalendar(
    month: YearMonth,
    ledgerEntries: List<TransactionEntity>,
    obligations: ObligationSnapshot,
    cards: CardSnapshot,
    today: LocalDate,
    period: FinancialMonth = FinancialMonth(month),
): FinancialCalendar {
    val invoices = cards.allInvoices()
    val scheduled = buildList {
        val lastMonth = YearMonth.from(period.endExclusive.minusDays(1))
        val months = if (lastMonth == month) listOf(month) else listOf(month, lastMonth)
        months.forEach { competence ->
            val statement = obligations.statement(competence)
            obligations.fixedAt(competence).forEach { occurrence ->
                val type = when {
                    occurrence.item.income -> CalendarEventType.EXPECTED_INCOME
                    occurrence.item.firstInstallment != null -> CalendarEventType.INSTALLMENT_DUE
                    else -> CalendarEventType.FIXED_DUE
                }
                add(commitmentCalendarEvent(occurrence.commitment(today), type))
            }
            statement.partBalances().forEach { (part, balance) ->
                add(commitmentCalendarEvent(part.commitment(today, balance), CalendarEventType.INSTALLMENT_DUE)
                    .copy(includedInInvoice = true))
            }
            if (statement.total > 0L || statement.settlement.movements.isNotEmpty()) {
                add(FinancialCalendarEvent(CalendarEventType.INVOICE_DUE, "Fatura do cartão", statement.due,
                    statement.total, CalendarEventSource.Statement(competence), statement.remaining,
                    statement.remaining > 0L && statement.due < today))
            }
        }
        invoices.filter { it.due in period }.forEach { invoice ->
            if (invoice.total > 0L || invoice.payments.isNotEmpty()) addAll(invoiceCalendarEvents(invoice, today))
        }
    }
    val paymentSources = if (ledgerEntries.any { it.isManagedPayment }) {
        calendarPaymentSources(period, obligations, invoices, today)
    } else emptyMap()
    val realized = ledgerEntries.map { entry ->
        val type = if (entry.type == TransactionType.INCOME) CalendarEventType.INCOME_RECEIVED
            else CalendarEventType.PAYMENT
        FinancialCalendarEvent(
            type, entry.description.ifBlank { entry.category }, LocalDate.ofEpochDay(entry.dateEpochDay),
            entry.amountCents, paymentSources[entry.id] ?: CalendarEventSource.LedgerEntry(entry.id),
        )
    }
    val byDate = (scheduled + realized).filter { it.date?.let { date -> date in period } ?: true }
        .groupBy(FinancialCalendarEvent::date)
    // The ledger alone supplies realized totals, regardless of how many due events a bill contains.
    val weeks = ledgerCalendar(period, ledgerEntries).map { week ->
        week.map { day -> day?.let { FinancialCalendarDay(it, byDate[it.date].orEmpty()) } }
    }
    return FinancialCalendar(weeks, byDate[null].orEmpty(), period)
}

private fun commitmentCalendarEvent(item: FixedCommitment, type: CalendarEventType) =
    FinancialCalendarEvent(type, item.name, item.due, item.cents, CalendarEventSource.Commitment(item),
        item.remainingCents, item.overdue, item.installment)

private fun invoiceCalendarEvents(invoice: CardInvoice, today: LocalDate): List<FinancialCalendarEvent> {
    val source = CalendarEventSource.CardBill(invoice.card.id, invoice.month)
    val overdue = invoice.remainingCents > 0L && invoice.due < today
    val bill = FinancialCalendarEvent(CalendarEventType.INVOICE_DUE, "Fatura · ${invoice.card.name}",
        invoice.due, invoice.total, source, invoice.remainingCents, overdue)
    val parts = invoice.parts.filter { it.purchase.count > 1 }.map { part ->
        // The invoice is the actionable obligation for its constituent installments.
        FinancialCalendarEvent(CalendarEventType.INSTALLMENT_DUE, part.purchase.name, invoice.due,
            part.cents, source, installment = "${part.index}/${part.purchase.count}", includedInInvoice = true)
    }
    return listOf(bill) + parts
}

private fun calendarPaymentSources(
    period: FinancialMonth,
    obligations: ObligationSnapshot,
    invoices: List<CardInvoice>,
    today: LocalDate,
): Map<Long, CalendarEventSource> = buildMap {
    obligations.fixedWithMovements().forEach { occurrence ->
        val source = CalendarEventSource.Commitment(occurrence.commitment(today))
        occurrence.settlement.movements.filter { it.date in period }.forEach { movement ->
            put(movement.ledgerId, source)
        }
    }
    obligations.relevantStatementMonths().forEach { competence ->
        val statement = obligations.statement(competence)
        statement.ledger().filter { LocalDate.ofEpochDay(it.dateEpochDay) in period }
            .forEach { put(it.id, CalendarEventSource.Statement(competence)) }
        statement.partBalances().forEach { (part, balance) ->
            val source = CalendarEventSource.Commitment(part.commitment(today, balance))
            part.settlement.movements.filter { it.date in period }.forEach { movement ->
                put(movement.ledgerId, source)
            }
        }
    }
    invoices.forEach { invoice ->
        val source = CalendarEventSource.CardBill(invoice.card.id, invoice.month)
        invoice.settlement.movements.filter { it.date in period }.forEach { movement ->
            put(movement.ledgerId, source)
        }
    }
}
