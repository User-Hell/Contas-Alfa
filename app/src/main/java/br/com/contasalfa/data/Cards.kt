package br.com.contasalfa.data

import androidx.room.*
import androidx.room.withTransaction
import br.com.contasalfa.finance.MAX_AMOUNT_CENTS
import br.com.contasalfa.finance.cardFirstInvoice
import br.com.contasalfa.finance.cardDue
import br.com.contasalfa.finance.creditRemainder
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "bank_cards")
data class BankCard(
    @PrimaryKey val id: String,
    val name: String,
    val color: Long,
    val closeDay: Int,
    val dueDay: Int,
    val limitCents: Long?,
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
) {
    val detailed = parts.sumOf { it.cents }
    val remainder = creditRemainder(saved?.actualCents ?: saved?.expectedCents ?: 0L, detailed)
    val total = detailed + remainder
    val paid = saved?.paidEpochDay != null
    val due = cardDue(month, card.closeDay, card.dueDay)
}

internal data class CardSnapshot(
    val cards: List<BankCard> = emptyList(),
    val purchases: List<CardPurchase> = emptyList(),
    val invoices: List<SavedCardInvoice> = emptyList(),
) {
    private val invoiceIndex = invoices.associateBy { it.cardId to it.month }

    fun parts(purchase: CardPurchase): List<CardPart> = List(purchase.count) { offset ->
        CardPart(purchase, purchase.start.plusMonths(offset.toLong()), offset + 1,
            purchase.totalCents / purchase.count + if (offset < purchase.totalCents % purchase.count) 1L else 0L)
    }.filter { part ->
        purchase.stopMonth == null || part.month.toString() < purchase.stopMonth ||
            invoiceIndex[purchase.cardId to part.month.toString()]?.paidEpochDay != null
    }

    fun invoice(card: BankCard, month: YearMonth) = CardInvoice(card, month, invoiceIndex[card.id to month.toString()],
        purchases.filter { it.cardId == card.id }.flatMap { parts(it) }.filter { it.month == month }
            .sortedBy { it.purchase.dateEpochDay })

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

    fun paidForLedger(month: YearMonth): List<TransactionEntity> = cards.flatMapIndexed { index, card ->
        // Use the actual payment date in the realized ledger, even when paid early or late.
        invoices.filter { it.cardId == card.id && it.paidEpochDay != null &&
            YearMonth.from(LocalDate.ofEpochDay(checkNotNull(it.paidEpochDay))) == month }
            .sortedBy { it.month }.mapIndexedNotNull { offset, saved ->
                val invoice = invoice(card, YearMonth.parse(saved.month))
                invoice.total.takeIf { it > 0 }?.let {
                    TransactionEntity(it, "Fatura · ${card.name}", TransactionType.EXPENSE,
                        checkNotNull(saved.paidEpochDay), "Cartões", id = Long.MIN_VALUE + 1 + index * 10_000L + offset)
                }
            }
    }
}

internal val cardTables = arrayOf("bank_cards", "card_purchases", "card_invoices")

internal suspend fun CardsDao.snapshot() = CardSnapshot(cards(), purchases(), invoices())

internal class CardRepository(private val database: ContasAlfaDatabase) {
    private val dao = database.cardsDao()
    val state: Flow<CardSnapshot> = database.invalidationTracker.createFlow(*cardTables)
        .map { database.withTransaction { dao.snapshot() } }

    suspend fun saveCard(name: String, color: Long, closeDay: Int, dueDay: Int, limit: Long?, id: String? = null) {
        require(name.isNotBlank() && closeDay in 1..31 && dueDay in 1..31)
        require(limit == null || limit in 1..MAX_AMOUNT_CENTS)
        dao.save(BankCard(id ?: UUID.randomUUID().toString(), name.trim(), color, closeDay, dueDay, limit))
    }

    suspend fun purchase(cardId: String, total: Long, count: Int, date: LocalDate, description: String, category: String) =
        database.withTransaction {
            require(count in 1..24 && total in count.toLong()..MAX_AMOUNT_CENTS)
            val card = checkNotNull(dao.card(cardId))
            val first = cardFirstInvoice(date, card.closeDay)
            repeat(count) { offset ->
                require(dao.invoice(cardId, first.plusMonths(offset.toLong()).toString())?.paidEpochDay == null) {
                    "Reabra a fatura paga antes de incluir uma compra nesse período."
                }
            }
            dao.save(CardPurchase(UUID.randomUUID().toString(), cardId, total, count, date.toEpochDay(),
                first.toString(), description.trim(), category.trim()))
        }

    suspend fun correct(card: BankCard, month: YearMonth, expected: Long?, actual: Long?) = database.withTransaction {
        require(expected == null || expected in 0..MAX_AMOUNT_CENTS)
        require(actual == null || actual in 0..MAX_AMOUNT_CENTS)
        val old = dao.invoice(card.id, month.toString())
        dao.save(SavedCardInvoice(card.id, month.toString(), expected, actual, old?.paidEpochDay))
    }

    suspend fun setPaid(card: BankCard, month: YearMonth, paid: Boolean, today: LocalDate = LocalDate.now()) =
        database.withTransaction {
            val old = dao.invoice(card.id, month.toString())
                ?: SavedCardInvoice(card.id, month.toString(), null, null, null)
            dao.save(old.copy(paidEpochDay = if (paid) old.paidEpochDay ?: today.toEpochDay() else null))
        }

    suspend fun stop(id: String, cutoff: YearMonth, status: String): (suspend () -> Unit)? =
        database.withTransaction {
            require(status == "Cancelado" || status == "Finalizado")
            val old = dao.purchase(id) ?: return@withTransaction null
            if (old.stopMonth != null) return@withTransaction null
            dao.save(old.copy(stopMonth = cutoff.toString(), stoppedAs = status))
            suspend { dao.undoStop(id, old.stopMonth, old.stoppedAs, cutoff.toString(), status) }
        }
}
