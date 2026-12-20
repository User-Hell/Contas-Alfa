package br.com.contasalfa.data

import androidx.room.*
import androidx.room.withTransaction
import br.com.contasalfa.finance.MAX_AMOUNT_CENTS
import br.com.contasalfa.finance.cardFirstInvoice
import br.com.contasalfa.finance.cardDue
import br.com.contasalfa.finance.creditRemainder
import br.com.contasalfa.finance.installmentAmounts
import br.com.contasalfa.finance.CardAdvance
import br.com.contasalfa.finance.advances
import br.com.contasalfa.finance.encodeCardAdvances
import br.com.contasalfa.finance.previewCardAdvance
import br.com.contasalfa.finance.requireInvoicesEditable
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal const val MAX_CARD_REGISTRATION_INSTALLMENTS = 60

@Entity(tableName = "bank_cards")
data class BankCard(
    @PrimaryKey val id: String,
    val name: String,
    val color: Long,
    val closeDay: Int,
    val dueDay: Int,
    val limitCents: Long?,
    val idealUsagePercent: Int? = null,
)

@Entity(tableName = "card_purchases", indices = [Index("cardId")])
internal data class CardPurchase(
    @PrimaryKey val id: String,
    val cardId: String,
    val totalCents: Long,
    val count: Int,
    val dateEpochDay: Long,
    val firstInvoice: String,
    val description: String,
    val category: String,
    val stopMonth: String? = null,
    val stoppedAs: String? = null,
    val advancedParts: String? = null,
) {
    val start get() = YearMonth.parse(firstInvoice)
    val end get() = start.plusMonths(count.toLong() - 1)
    val name get() = description.ifBlank { "Compra no crédito" }
}

@Entity(tableName = "card_invoices", primaryKeys = ["cardId", "month"])
internal data class SavedCardInvoice(
    val cardId: String,
    val month: String,
    val expectedCents: Long?,
    val actualCents: Long?,
    val paidEpochDay: Long?,
    @androidx.room.ColumnInfo(defaultValue = "0") val locked: Boolean = false,
)

@Dao
internal interface CardsDao {
    @Query("SELECT * FROM bank_cards ORDER BY name COLLATE NOCASE, id") suspend fun cards(): List<BankCard>
    @Query("SELECT * FROM bank_cards WHERE id = :id") suspend fun card(id: String): BankCard?
    @Query("SELECT * FROM card_purchases") suspend fun purchases(): List<CardPurchase>
    @Query("SELECT * FROM card_purchases WHERE id = :id") suspend fun purchase(id: String): CardPurchase?
    @Query("SELECT * FROM card_invoices") suspend fun invoices(): List<SavedCardInvoice>
    @Query("SELECT * FROM card_invoices WHERE cardId = :id AND month = :month")
    suspend fun invoice(id: String, month: String): SavedCardInvoice?
    @Upsert suspend fun save(card: BankCard)
    @Query("DELETE FROM bank_cards WHERE id = :id") suspend fun removeCard(id: String): Int
    @Query("DELETE FROM card_purchases WHERE id = :id") suspend fun removePurchase(id: String): Int
    @Upsert suspend fun save(purchase: CardPurchase)
    @Upsert suspend fun save(invoice: SavedCardInvoice)
    @Query("UPDATE card_purchases SET stopMonth = :stop, stoppedAs = :status WHERE id = :id AND stopMonth = :expectedStop AND stoppedAs = :expectedStatus")
    suspend fun undoStop(id: String, stop: String?, status: String?, expectedStop: String, expectedStatus: String)
}

internal data class CardPart(val purchase: CardPurchase, val month: YearMonth, val index: Int, val cents: Long)

internal data class CardInvoice(
    val card: BankCard,
    val month: YearMonth,
    val saved: SavedCardInvoice?,
    val parts: List<CardPart>,
    private val history: PaymentHistory,
) {
    val locked = saved?.locked == true
    val detailed = parts.sumOf { it.cents }
    val remainder = creditRemainder(saved?.actualCents ?: saved?.expectedCents ?: 0L, detailed)
    val total = detailed + remainder
    val key = invoicePaymentKey(card.id, month)
    val settlement = history.snapshot(key, total, saved?.paidEpochDay?.let(LocalDate::ofEpochDay),
        Long.MIN_VALUE / 8 + card.id.hashCode().toLong() * 4_000_000L + month.atDay(1).toEpochDay())
    val paid = settlement.settled
    val paidCents = settlement.paidCents
    val remainingCents = settlement.balance(total)
    val plannedCents = settlement.originalCents ?: maxOf(saved?.expectedCents ?: 0L, detailed)
    val payments = settlement.payments()
    val due = cardDue(month, card.closeDay, card.dueDay)
}

internal data class CardSnapshot(
    val cards: List<BankCard> = emptyList(),
    val purchases: List<CardPurchase> = emptyList(),
    val invoices: List<SavedCardInvoice> = emptyList(),
    private val paymentHistory: PaymentHistory = PaymentHistory(emptyList(), emptyList()),
) {
    private val invoiceIndex = invoices.associateBy { it.cardId to it.month }

    fun parts(purchase: CardPurchase): List<CardPart> {
        val advances = purchase.advances().associateBy { it.index }
        return installmentAmounts(purchase.totalCents, purchase.count).mapIndexed { offset, cents ->
            val advance = advances[offset + 1]
            CardPart(purchase, advance?.destination ?: purchase.start.plusMonths(offset.toLong()),
                offset + 1, cents - (advance?.discountCents ?: 0L))
        }.filter { part ->
        purchase.stopMonth == null || part.month.toString() < purchase.stopMonth ||
            invoiceIndex[purchase.cardId to part.month.toString()]?.paidEpochDay != null ||
            paymentHistory.rows(invoicePaymentKey(purchase.cardId, part.month)).isNotEmpty()
        }.sortedWith(compareBy(CardPart::month, CardPart::index))
    }

    fun purchaseStart(card: BankCard, date: LocalDate, today: LocalDate): YearMonth {
        var first = cardFirstInvoice(date, card.closeDay)
        if (date >= today) {
            while (invoiceIndex[card.id to first.toString()]?.locked == true) first = first.plusMonths(1)
        }
        return first
    }

    fun lockedMonth(cardId: String, months: Iterable<YearMonth>) =
        months.firstOrNull { invoiceIndex[cardId to it.toString()]?.locked == true }

    fun requireUnlocked(cardId: String, months: Iterable<YearMonth>) {
        lockedMonth(cardId, months)?.let { throw InvoiceLocked(it) }
    }

    fun invoice(card: BankCard, month: YearMonth) = CardInvoice(card, month, invoiceIndex[card.id to month.toString()],
        purchases.filter { it.cardId == card.id }.flatMap { parts(it) }.filter { it.month == month }
            .sortedBy { it.purchase.dateEpochDay }, paymentHistory)

    fun firstBooked(month: YearMonth, today: LocalDate): Long =
        purchases.filter { purchase ->
            val day = LocalDate.ofEpochDay(purchase.dateEpochDay)
            YearMonth.from(day) == month && day <= today
        }.sumOf { purchase -> parts(purchase).firstOrNull { it.index == 1 }?.cents ?: 0L }

    fun booked(month: YearMonth, today: LocalDate): Long {
        val invoiced = cards.map { invoice(it, month) }
        val early = purchases.flatMap { parts(it).take(1).filter { part -> part.index == 1 } }.filter { part ->
            val day = LocalDate.ofEpochDay(part.purchase.dateEpochDay)
            YearMonth.from(day) == month && part.month > month && day <= today
        }.sumOf { it.cents }
        val alreadyBooked = invoiced.flatMap { it.parts }.filter { part ->
            part.index == 1 && YearMonth.from(LocalDate.ofEpochDay(part.purchase.dateEpochDay)) < month
        }.sumOf { it.cents }
        return invoiced.sumOf { it.total } + early - alreadyBooked
    }

    private fun invoiceMonths(card: BankCard): Set<YearMonth> =
        (purchases.filter { it.cardId == card.id }.flatMap { purchase -> parts(purchase).map(CardPart::month) } +
            invoices.filter { it.cardId == card.id }.map { YearMonth.parse(it.month) } +
            paymentHistory.months("card:${card.id}")).toSet()

    fun invoicesForCard(card: BankCard): List<CardInvoice> = invoiceMonths(card).map { invoice(card, it) }

    fun allInvoices(): List<CardInvoice> = cards.flatMap(::invoicesForCard)

    fun paidForLedger(month: YearMonth): List<TransactionEntity> = paidForLedger(br.com.contasalfa.finance.FinancialMonth(month))

    fun paidForLedger(period: br.com.contasalfa.finance.FinancialMonth): List<TransactionEntity> = allInvoices().flatMap { invoice ->
        invoice.settlement.movements.filter { it.cents > 0 && it.date in period }.map { movement ->
            paymentEntry(movement, "Fatura · ${invoice.card.name}", false, "Cartões")
        }
    }
}

internal fun CardSnapshot.paymentConflict(card: BankCard, months: Iterable<YearMonth>, date: LocalDate): YearMonth? =
    months.firstOrNull { month ->
        val bill = invoice(card, month)
        bill.settlement.movements.any { it.date > date || it.date >= bill.due }
    }

internal val cardTables = arrayOf("bank_cards", "card_purchases", "card_invoices", "monthly_payments", "obligation_payments")

internal suspend fun ContasAlfaDatabase.cardSnapshot(
    history: PaymentHistory? = null,
): CardSnapshot = cardsDao().let { CardSnapshot(it.cards(), it.purchases(), it.invoices(), history ?: planningDao().paymentHistory()) }

internal class InvoiceLocked(month: YearMonth) :
    IllegalArgumentException("Reabra a fatura de ${month.monthValue}/${month.year} antes de alterar os lançamentos.")

internal class CardRepository(private val database: ContasAlfaDatabase) {
    private val dao = database.cardsDao()
    val state: Flow<CardSnapshot> = database.invalidationTracker.createFlow(*cardTables)
        .map { database.withTransaction { database.cardSnapshot() } }

    suspend fun saveCard(
        name: String, color: Long, closeDay: Int, dueDay: Int, limit: Long?, id: String? = null,
        idealUsagePercent: Int? = null,
    ) {
        require(name.isNotBlank() && closeDay in 1..31 && dueDay in 1..31)
        require(limit == null || limit in 1..MAX_AMOUNT_CENTS)
        require(idealUsagePercent == null || idealUsagePercent in 1..100)
        dao.save(BankCard(id ?: UUID.randomUUID().toString(), name.trim(), color, closeDay, dueDay, limit, idealUsagePercent))
    }

    internal suspend fun undoCardRegistration(id: String) = database.withTransaction {
        require(dao.purchases().none { it.cardId == id } && dao.invoices().none { it.cardId == id })
        check(dao.removeCard(id) == 1)
    }

    suspend fun purchase(cardId: String, total: Long, count: Int, date: LocalDate, description: String, category: String,
        purchaseId: String = UUID.randomUUID().toString(),
        registration: Boolean = false,
    ) = database.withTransaction {
            require(count in 1..(if (registration) MAX_CARD_REGISTRATION_INSTALLMENTS else 24) && total in count.toLong()..MAX_AMOUNT_CENTS)
            val card = checkNotNull(dao.card(cardId))
            val snapshot = database.cardSnapshot()
            val first = snapshot.purchaseStart(card, date, br.com.contasalfa.DemoEnvironment.today())
            val months = (0 until count).map { first.plusMonths(it.toLong()) }
            snapshot.requireUnlocked(cardId, months)
            require(snapshot.paymentConflict(card, months, date) == null) {
                "Estorne os pagamentos da fatura antes de incluir uma compra nesse período."
            }
            val amounts = installmentAmounts(total, count)
            months.forEachIndexed { index, month ->
                val bill = snapshot.invoice(card, month)
                if (bill.paidCents > 0L) applyChargeAfterPayment(bill, amounts[index])
            }
            dao.save(CardPurchase(purchaseId, cardId, total, count, date.toEpochDay(),
                first.toString(), description.trim(), category.trim()))
        }

    // Called inside the purchase transaction. A new charge must not consume
    // the undetailed portion of a bill that has already received a payment.
    private suspend fun applyChargeAfterPayment(bill: CardInvoice, charge: Long) {
        val newTotal = Math.addExact(bill.total, charge)
        if (bill.remainder > 0L) {
            require(newTotal <= MAX_AMOUNT_CENTS)
            dao.save(checkNotNull(bill.saved).copy(actualCents = newTotal))
        }
        if (!bill.paid || newTotal <= bill.paidCents) return
        val rules = database.planningDao()
        val history = rules.paymentHistory()
        val key = bill.key
        val final = bill.settlement.movements.single { it.settled }
        val stored = history.rows(key).singleOrNull { it.data.settled }?.data
        // Upsert retains the movement date, amount, note and row id. Older
        // marker-only payments must be frozen at their pre-purchase value.
        rules.saveRecordedPayment(stored?.copy(settled = false) ?: ObligationPaymentRow(
            key.period, key.id, final.date.toEpochDay(), final.cents, false, bill.plannedCents, final.note))
        val marker = history.marker(key) ?: MonthlyPayment(key.period, key.id, false)
        rules.savePayment(marker.copy(paid = false, paidEpochDay = final.date.toEpochDay(),
            originalCents = marker.originalCents ?: bill.plannedCents))
    }

    suspend fun registerEarlyPayment(displayed: CardInvoice, amount: Long, date: LocalDate) =
        database.withTransaction {
            val card = checkNotNull(dao.card(displayed.card.id))
            val current = database.cardSnapshot().invoice(card, displayed.month)
            require(date <= br.com.contasalfa.DemoEnvironment.today() && date < current.due)
            require(current.total == displayed.total && current.payments == displayed.payments)
            registerInvoicePayment(card.id, current.month, amount, date)
        }

    internal suspend fun undoPurchaseRegistration(id: String) = database.withTransaction {
        val purchase = checkNotNull(dao.purchase(id))
        require(purchase.stopMonth == null && purchase.advances().isEmpty())
        require(database.checkoutDao().records().none { id in it.cardPurchaseIds() })
        val card = checkNotNull(dao.card(purchase.cardId))
        val months = List(purchase.count) { purchase.start.plusMonths(it.toLong()) }
        database.cardSnapshot().requireInvoicesEditable(card, months)
        check(dao.removePurchase(id) == 1)
    }

    suspend fun setLocked(displayed: CardInvoice, locked: Boolean) = database.withTransaction {
        val card = checkNotNull(dao.card(displayed.card.id))
        val current = database.cardSnapshot().invoice(card, displayed.month)
        require(current.saved == displayed.saved && current.parts == displayed.parts)
        val saved = current.saved ?: SavedCardInvoice(card.id, displayed.month.toString(), null, null, null)
        dao.save(saved.copy(locked = locked))
    }

    suspend fun confirmValue(displayed: CardInvoice, amount: Long) = database.withTransaction {
        val card = checkNotNull(dao.card(displayed.card.id))
        val current = database.cardSnapshot().invoice(card, displayed.month)
        // Never overwrite a newer bank adjustment or confirm a stale composition.
        require(!current.paid && current.saved == displayed.saved &&
            current.parts == displayed.parts && current.paidCents == displayed.paidCents)
        correct(card, current.month, current.saved?.expectedCents, amount)
    }

    suspend fun correct(card: BankCard, month: YearMonth, expected: Long?, actual: Long?) = database.withTransaction {
        require(expected == null || expected in 0..MAX_AMOUNT_CENTS)
        require(actual == null || actual in 0..MAX_AMOUNT_CENTS)
        val history = database.planningDao().paymentHistory()
        val invoice = database.cardSnapshot(history).invoice(card, month)
        if (invoice.locked) throw InvoiceLocked(month)
        val old = invoice.saved
        val frozen = invoice.settlement.latest
        if (frozen != null && history.rows(invoice.key).isEmpty()) {
            database.planningDao().saveRecordedPayment(ObligationPaymentRow(invoice.key.period, invoice.key.id,
                frozen.date.toEpochDay(), frozen.cents, true, invoice.plannedCents))
        }
        dao.save(SavedCardInvoice(card.id, month.toString(), old?.expectedCents?.takeIf {
            invoice.settlement.movements.isNotEmpty()
        } ?: expected, actual, old?.paidEpochDay))
    }

    suspend fun setPaid(card: BankCard, month: YearMonth, paid: Boolean, today: LocalDate = br.com.contasalfa.DemoEnvironment.today()) =
        database.withTransaction {
            val rules = database.planningDao()
            val history = rules.paymentHistory()
            val invoice = database.cardSnapshot(history).invoice(card, month)
            if (!paid) {
                rules.revertMovement(invoice.key)
            } else if (!invoice.paid && invoice.remainingCents > 0) {
                val paidToday = invoice.settlement.movements.firstOrNull { it.date == today }?.cents ?: 0L
                rules.recordMovement(invoice.key, history, invoice.settlement, invoice.total, invoice.plannedCents,
                    invoice.remainingCents + paidToday, true, today)
            }
        }

    suspend fun recordPayment(card: BankCard, month: YearMonth, cents: Long, settled: Boolean, date: LocalDate) =
        database.withTransaction {
            val rules = database.planningDao()
            val history = rules.paymentHistory()
            val invoice = database.cardSnapshot(history).invoice(card, month)
            require(dao.card(card.id) != null && invoice.total > 0)
            rules.recordMovement(invoice.key, history, invoice.settlement, invoice.total, invoice.plannedCents,
                cents, settled, date)
        }

    internal suspend fun registerInvoicePayment(cardId: String, month: YearMonth, requested: Long?, date: LocalDate): Long =
        database.withTransaction {
            val card = checkNotNull(dao.card(cardId))
            val rules = database.planningDao()
            val history = rules.paymentHistory()
            val invoice = database.cardSnapshot(history).invoice(card, month)
            require(invoice.remainingCents > 0 && !invoice.paid)
            require(invoice.payments.none { it.date == date }) { "Já existe um pagamento nesse dia." }
            val cents = requested ?: invoice.remainingCents
            require(cents in 1..invoice.remainingCents)
            rules.recordMovement(invoice.key, history, invoice.settlement, invoice.total, invoice.plannedCents,
                cents, cents == invoice.remainingCents, date)
            cents
        }

    internal suspend fun undoInvoiceRegistration(cardId: String, month: YearMonth, date: LocalDate, cents: Long) =
        database.withTransaction {
            val rules = database.planningDao()
            val key = invoicePaymentKey(cardId, month)
            val row = rules.paymentHistory().rows(key).singleOrNull { it.data.paidEpochDay == date.toEpochDay() }
            check(row?.data?.cents == cents)
            rules.revertMovement(key, date)
        }

    suspend fun revertPayment(card: BankCard, month: YearMonth, date: LocalDate) =
        database.withTransaction { database.planningDao().revertMovement(invoicePaymentKey(card.id, month), date) }

    suspend fun advance(id: String, move: CardAdvance, today: LocalDate = br.com.contasalfa.DemoEnvironment.today()) = database.withTransaction {
        val purchase = requireNotNull(dao.purchase(id))
        val existing = purchase.advances()
        existing.firstOrNull { it.index == move.index }?.let {
            require(it == move) { "Esta parcela já tem uma antecipação." }
            return@withTransaction
        }
        val card = requireNotNull(dao.card(purchase.cardId))
        database.cardSnapshot().previewCardAdvance(card, purchase, move, today)
        saveAdvance(purchase.copy(advancedParts = encodeCardAdvances(existing + move)))
    }

    suspend fun reverseAdvance(id: String, index: Int) = database.withTransaction {
        val purchase = requireNotNull(dao.purchase(id))
        val advances = purchase.advances()
        val move = advances.firstOrNull { it.index == index } ?: return@withTransaction
        val card = requireNotNull(dao.card(purchase.cardId))
        val original = purchase.start.plusMonths(index.toLong() - 1)
        database.cardSnapshot().requireInvoicesEditable(card, listOf(original, move.destination))
        saveAdvance(purchase.copy(advancedParts = encodeCardAdvances(advances.filterNot { it.index == index })))
    }

    private suspend fun saveAdvance(purchase: CardPurchase) {
        val checkout = database.checkoutDao()
        val records = checkout.records().filter { purchase.id in it.cardPurchaseIds() }
        check(records.size <= 1)
        dao.save(purchase)
        records.singleOrNull()?.let { checkout.update(it.withCardAdvances(purchase)) }
    }

    suspend fun stop(id: String, cutoff: YearMonth, status: String): (suspend () -> Unit)? =
        database.withTransaction {
            require(status == "Cancelado" || status == "Finalizado")
            val old = dao.purchase(id) ?: return@withTransaction null
            require(database.checkoutDao().records().none { id in it.cardPurchaseIds() }) {
                "Este componente pertence a uma aquisição. Estorne a compra em Compras."
            }
            require(old.advancedParts == null) { "Estorne as antecipações antes de alterar o parcelamento." }
            if (old.stopMonth != null) return@withTransaction null
            val affected = List(old.count) { old.start.plusMonths(it.toLong()) }.filter { it >= cutoff }
            database.cardSnapshot().requireUnlocked(old.cardId, affected)
            dao.save(old.copy(stopMonth = cutoff.toString(), stoppedAs = status))
            suspend {
                database.withTransaction {
                    database.cardSnapshot().requireUnlocked(old.cardId, affected)
                    dao.undoStop(id, old.stopMonth, old.stoppedAs, cutoff.toString(), status)
                    Unit
                }
            }
        }
}
