package br.com.contasalfa.data

import br.com.contasalfa.finance.MAX_AMOUNT_CENTS
import br.com.contasalfa.finance.remainingObligationCents
import java.time.LocalDate
import java.time.YearMonth

data class StatementObligation(
    val totalCents: Long,
    val plannedCents: Long,
    val remainingCents: Long,
    val paidCents: Long,
    val settled: Boolean,
    val payments: List<ObligationPayment>,
)

internal data class ObligationKey(val month: YearMonth, val id: String) {
    val period: String get() = month.toString()
}

internal data class PaymentMovement(val date: LocalDate, val cents: Long, val settled: Boolean, val ledgerId: Long,
    val note: String? = null,
) {
    fun asPayment() = ObligationPayment(date, cents, settled, note)
}

internal data class RecordedSettlement(
    val movements: List<PaymentMovement>,
    val originalCents: Long? = null,
) {
    val paidCents = movements.sumOf(PaymentMovement::cents)
    val settled = movements.any(PaymentMovement::settled)
    val latest = movements.lastOrNull()
    fun balance(cents: Long) = remainingObligationCents(cents, paidCents, settled)
    fun payments() = movements.map(PaymentMovement::asPayment)
}

internal class PaymentHistory(
    markers: List<RecordedMarker>,
    recorded: List<RecordedPayment>,
) {
    private val markers = markers.associateBy { it.data.month to it.data.id }
    private val recorded = recorded.groupBy { it.data.month to it.data.id }

    fun months(id: String): Set<YearMonth> = (markers.keys + recorded.keys)
        .filter { it.second == id }.mapTo(hashSetOf()) { YearMonth.parse(it.first) }

    fun keys(): Set<ObligationKey> = (markers.keys + recorded.keys)
        .mapTo(hashSetOf()) { (month, id) -> ObligationKey(YearMonth.parse(month), id) }

    fun marker(key: ObligationKey) = markers[key.period to key.id]?.data
    fun markerId(key: ObligationKey): Long? = markers[key.period to key.id]?.rowId
    fun rows(key: ObligationKey) = recorded[key.period to key.id].orEmpty()
    fun snapshot(key: ObligationKey, amount: Long, legacyDate: LocalDate? = null, legacyId: Long = STATEMENT_LEDGER_ID): RecordedSettlement {
        val marker = marker(key)
        val stored = rows(key)
        if (stored.isNotEmpty()) return RecordedSettlement(stored.map {
            PaymentMovement(LocalDate.ofEpochDay(it.data.paidEpochDay), it.data.cents, it.data.settled,
                Long.MIN_VALUE / 2 + it.rowId, it.data.note)
        }, stored.first().data.plannedCents)
        val date = if (marker?.paid == true) {
            marker.paidEpochDay?.let(LocalDate::ofEpochDay) ?: key.month.atDay(1)
        } else if (marker?.paid == false) null else legacyDate
        return RecordedSettlement(date?.let { listOf(PaymentMovement(it, amount, true, legacyId)) }.orEmpty(),
            marker?.originalCents)
    }
}

internal fun fixedSettlementDifference(
    originalCents: Long,
    registeredCents: Long,
    replacedCents: Long,
    effectiveCents: Long,
): Long = Math.subtractExact(Math.addExact(registeredCents - replacedCents, effectiveCents), originalCents)

internal suspend fun PlanningDao.paymentHistory() = PaymentHistory(allPayments(), recordedPayments())

internal suspend fun PlanningDao.recordMovement(
    key: ObligationKey, history: PaymentHistory, balance: RecordedSettlement, total: Long, original: Long,
    cents: Long, settle: Boolean, date: LocalDate, note: String? = null,
) {
    require(cents in 0..MAX_AMOUNT_CENTS && (settle || cents > 0L))
    val row = history.rows(key).firstOrNull { it.data.paidEpochDay == date.toEpochDay() }
    require(!balance.settled || row?.data?.settled == true) { "Reabra a obrigação antes de lançar outro pagamento." }
    val paidOtherDates = balance.paidCents - (row?.data?.cents ?: 0L)
    require(settle || cents < remainingObligationCents(total, paidOtherDates, false)) {
        "Use Quitação quando o valor cobre o saldo da obrigação."
    }
    val lastOtherDate = balance.movements.filter { it.date != date }.maxOfOrNull { it.date }
    require(!settle || lastOtherDate == null || date >= lastOtherDate) {
        "A quitação precisa ocorrer na data do último pagamento ou depois."
    }
    val planned = balance.originalCents ?: history.marker(key)?.originalCents ?: original
    val savedNote = (note ?: row?.data?.note)?.trim()?.takeIf { it.isNotEmpty() }
    require(savedNote == null || savedNote.length <= 500)
    saveRecordedPayment(ObligationPaymentRow(key.period, key.id, date.toEpochDay(), cents, settle, planned, savedNote))
    val marker = history.marker(key) ?: MonthlyPayment(key.period, key.id, false)
    savePayment(marker.copy(paid = settle, paidEpochDay = date.toEpochDay(), originalCents = planned))
}

internal suspend fun PlanningDao.revertMovement(key: ObligationKey, date: LocalDate? = null) {
    val history = paymentHistory()
    val rows = history.rows(key)
    val marker = history.marker(key) ?: MonthlyPayment(key.period, key.id, false)
    val final = rows.firstOrNull { it.data.settled }
    val removal = if (date == null) final else rows.firstOrNull { it.data.paidEpochDay == date.toEpochDay() }
    if (removal == null && rows.isNotEmpty()) return
    if (removal != null) {
        require(final == null || final == removal) { "Estorne a quitação antes de remover um pagamento anterior." }
        deleteRecordedPayment(key.period, key.id, removal.data.paidEpochDay)
    }
    val remaining = rows.filterNot { it == removal }
    savePayment(marker.copy(paid = remaining.any { it.data.settled }, paidEpochDay = remaining.lastOrNull()?.data?.paidEpochDay))
}

internal fun legacyCreditId(transaction: TransactionEntity, number: Int) =
    "credit:${transaction.creditGroup}:$number"

internal fun invoicePaymentKey(cardId: String, month: YearMonth) = ObligationKey(month, "card:$cardId")

internal fun paymentEntry(movement: PaymentMovement, description: String, income: Boolean, category: String) =
    TransactionEntity(movement.cents, description, if (income) TransactionType.INCOME else TransactionType.EXPENSE,
        movement.date.toEpochDay(), category, movement.ledgerId)
