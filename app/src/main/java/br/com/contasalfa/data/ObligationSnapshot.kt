package br.com.contasalfa.data

import br.com.contasalfa.finance.creditRemainder
import br.com.contasalfa.finance.isScheduledFixedMonth
import br.com.contasalfa.finance.obligationDueDate
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

internal val obligationTables = arrayOf(
    "transactions", "fixed_items", "monthly_payments", "credit_statements", "recurring_statements",
    "obligation_payments", "fixed_amount_revisions",
)

internal data class FixedOccurrence(
    val item: FixedItem,
    val key: ObligationKey,
    val amount: Long,
    val original: Long,
    val settlement: RecordedSettlement,
) {
    val due = obligationDueDate(key.month, item.dueDay)
    val dueDay = due?.dayOfMonth
    val remaining = settlement.balance(amount)
    val dueOrEnd = due ?: key.month.atEndOfMonth()

    fun commitment(today: LocalDate): FixedCommitment {
        val starts = YearMonth.parse(item.starts)
        val details = buildList {
            item.firstInstallment?.let { first ->
                add("Parcela ${first + ChronoUnit.MONTHS.between(starts, key.month)}/${item.totalInstallments}")
            }
            dueDay?.let { add("Dia $it") }
            item.method?.let(::add)
            item.card?.let(::add)
        }.joinToString(" · ")
        return FixedCommitment(item.id, item.name, amount, item.income, starts, settlement.settled,
            details = details, dueDay = dueDay, competence = key.month, remainingCents = remaining,
            paidCents = settlement.paidCents, due = due, overdue = remaining > 0 && dueOrEnd < today,
            paymentDate = settlement.latest?.date, plannedCents = original, payments = settlement.payments(),
            recurring = item.firstInstallment == null && item.endsBefore == null, category = item.category)
    }
}

internal data class ManualPart(
    val entry: TransactionEntity,
    val key: ObligationKey,
    val number: Int,
    val count: Int,
    val settlement: RecordedSettlement,
) {
    val amount = entry.amountCents
    val due: LocalDate = LocalDate.ofEpochDay(entry.dateEpochDay)
    val remaining = settlement.balance(amount)
    val name = entry.description.ifBlank {
        entry.category.takeUnless(::isUncategorized) ?: "Compra no cartão"
    }

    fun commitment(today: LocalDate, balance: Long = remaining): FixedCommitment =
        FixedCommitment(key.id, name, amount, false, key.month, balance == 0L,
            installment = if (count > 1) "$number/$count" else null, dueDay = due.dayOfMonth,
            competence = key.month, remainingCents = balance, paidCents = settlement.paidCents,
            due = due, overdue = balance > 0 && due < today, paymentDate = settlement.latest?.date,
            plannedCents = settlement.originalCents ?: amount, payments = settlement.payments(), transactionId = entry.id)
}

internal class GeneralStatement(
    val key: ObligationKey,
    val parts: List<ManualPart>,
    val expected: Long,
    val settlement: RecordedSettlement,
) {
    val detailed = parts.sumOf(ManualPart::amount)
    val total = maxOf(expected, detailed)
    val planned = settlement.originalCents ?: total
    // Individually paid installments cover only their share of the general statement.
    val base = total - parts.sumOf { it.amount - it.remaining }
    val remaining = settlement.balance(base)
    val due = key.month.atEndOfMonth()
    val settled = settlement.settled || total > 0L && remaining == 0L

    fun partBalances(): List<Pair<ManualPart, Long>> {
        var available = settlement.paidCents
        return parts.map { part ->
            val applied = minOf(available, part.remaining)
            available -= applied
            part to if (settlement.settled) 0L else part.remaining - applied
        }
    }

    fun display() = StatementObligation(total, planned, remaining,
        settlement.paidCents + parts.sumOf { it.settlement.paidCents }, settled, settlement.payments())

    fun ledger(): List<TransactionEntity> = sourcedLedger().map(StatementLedgerEntry::transaction)

    fun sourcedLedger(): List<StatementLedgerEntry> {
        val childPayments = parts.flatMap { part ->
            part.settlement.movements.filter { it.cents > 0 }.map { movement ->
                StatementLedgerEntry(paymentEntry(movement, part.name, false, "Parcelas"), LedgerExpenseSource.INSTALLMENT)
            }
        }
        val entry = settlement.movements.singleOrNull()
        if (entry != null && entry.settled && entry.cents == total && childPayments.isEmpty()) {
            return parts.map { part ->
                StatementLedgerEntry(
                    paymentEntry(entry.copy(cents = part.amount, ledgerId = Long.MIN_VALUE / 4 + part.entry.id),
                        part.name, false, "Parcelas"), LedgerExpenseSource.INSTALLMENT,
                )
            } + creditRemainder(total, detailed).takeIf { it > 0 }?.let {
                val id = if (YearMonth.from(entry.date) == key.month) STATEMENT_LEDGER_ID else entry.ledgerId
                listOf(StatementLedgerEntry(paymentEntry(entry.copy(cents = it, ledgerId = id),
                    if (detailed == 0L) "Fatura do cartão" else "Fatura do cartão · parte não detalhada",
                    false, "Fatura"), LedgerExpenseSource.CARD))
            }.orEmpty()
        }
        return childPayments + settlement.movements.filter { it.cents > 0 }.map {
            StatementLedgerEntry(paymentEntry(it, "Fatura do cartão", false, "Fatura"), LedgerExpenseSource.CARD)
        }
    }
}

internal class ObligationSnapshot(
    val fixed: List<FixedItem>,
    val history: PaymentHistory,
    entries: List<TransactionEntity>,
    statements: List<CreditStatement>,
    private val recurring: List<RecurringStatement>,
    revisions: List<FixedAmountRevision> = emptyList(),
) {
    private val statements = statements.associateBy(CreditStatement::month)
    private val fixedById = fixed.associateBy(FixedItem::id)
    private val revisionsById = revisions.groupBy(FixedAmountRevision::id)

    val parts: List<ManualPart> = entries.groupBy(TransactionEntity::creditGroup).values.flatMap { group ->
        group.mapIndexed { index, entry ->
            val date = LocalDate.ofEpochDay(entry.dateEpochDay)
            val key = ObligationKey(YearMonth.from(date), legacyCreditId(entry, index + 1))
            val payment = history.snapshot(key, entry.amountCents, legacyId = Long.MIN_VALUE / 4 + entry.id)
            ManualPart(entry, key, index + 1, group.size, payment)
        }
    }
    private val partsByMonth = parts.groupBy { it.key.month }

    fun fixedAt(key: ObligationKey): FixedOccurrence? {
        val item = fixedById[key.id]?.takeIf { it.starts <= key.period } ?: return null
        val marker = history.marker(key)
        val modelAmount = revisionsById[item.id].orEmpty().firstOrNull { it.month <= key.period }?.cents
            ?: item.cents
        val recordedPlan = history.rows(key).firstOrNull()?.data?.plannedCents ?: marker?.originalCents
        val amount = marker?.overrideCents ?: recordedPlan ?: modelAmount
        val legacyId = -(history.markerId(key) ?: 1L)
        val settlement = history.snapshot(key, amount, legacyId = legacyId)
        if ((item.endsBefore?.let { it <= key.period } == true || amount == 0L) &&
            settlement.movements.isEmpty()) return null
        if (settlement.movements.isEmpty() &&
            !isScheduledFixedMonth(YearMonth.parse(item.starts), key.month, item.intervalMonths ?: 1)) return null
        val original = settlement.originalCents ?: modelAmount
        return FixedOccurrence(item, key, amount, original, settlement)
    }

    fun fixedRateHistory(id: String, today: LocalDate): FixedRateHistory? {
        val item = fixedById[id]?.takeIf { it.firstInstallment == null && !it.income } ?: return null
        val month = YearMonth.from(today)
        val rates = listOf(YearMonth.parse(item.starts) to item.cents) +
            revisionsById[id].orEmpty().asReversed().map { YearMonth.parse(it.month) to it.cents }
        val realized = history.months(id).sumOf { period ->
            fixedAt(ObligationKey(period, id))?.settlement?.movements.orEmpty()
                .filter { it.date.year == today.year && it.date <= today }.sumOf { it.cents }
        }
        val future = (month.monthValue..12).mapNotNull { number ->
            fixedAt(ObligationKey(YearMonth.of(month.year, number), id))
        }
        return FixedRateHistory(rates, today.year, realized,
            future.takeIf { it.isNotEmpty() }?.sumOf { it.remaining })
    }

    fun fixedAt(month: YearMonth) = fixed.mapNotNull { fixedAt(ObligationKey(month, it.id)) }

    fun subscriptions(today: LocalDate): List<FixedSubscription> {
        val civil = YearMonth.from(today)
        return fixed.filter { it.subscription == true }.map { item ->
            val interval = item.intervalMonths ?: 1
            val current = maxOf(civil, YearMonth.parse(item.starts))
            val next = (0L..12L).asSequence().mapNotNull { offset ->
                fixedAt(ObligationKey(current.plusMonths(offset), item.id))
            }.firstOrNull { occurrence -> occurrence.remaining > 0L && occurrence.dueOrEnd >= today }
            val referenceAmount = next?.original ?: revisionsById[item.id].orEmpty()
                .firstOrNull { it.month <= civil.toString() }?.cents ?: item.cents
            FixedSubscription(
                item.id, item.name, interval, referenceAmount, item.endsBefore?.let(YearMonth::parse),
                next?.commitment(today), item.category,
            )
        }.sortedBy { it.name.lowercase() }
    }

    fun fixedWithMovements(): List<FixedOccurrence> = history.keys().mapNotNull(::fixedAt)
        .filter { it.settlement.movements.isNotEmpty() }

    fun fixedThrough(month: YearMonth): Sequence<FixedOccurrence> {
        val from = fixed.minOfOrNull { YearMonth.parse(it.starts) } ?: return emptySequence()
        return generateSequence(from) { it.plusMonths(1) }.takeWhile { it <= month }
            .flatMap { fixedAt(it).asSequence() }
    }

    fun statement(month: YearMonth): GeneralStatement {
        val key = ObligationKey(month, "statement")
        val record = statements[key.period]
        val expected = record?.expectedCents ?: recurring.lastOrNull { it.month <= key.period }?.cents ?: 0L
        val parts = partsByMonth[month].orEmpty()
        val total = maxOf(expected, parts.sumOf(ManualPart::amount))
        val base = total - parts.sumOf { it.amount - it.remaining }
        val legacyDate = key.month.atDay(1).takeIf { record?.paid == true }
        val legacyId = Long.MIN_VALUE / 8 + month.atDay(1).toEpochDay()
        return GeneralStatement(key, parts, expected, history.snapshot(key, base, legacyDate, legacyId))
    }

    fun relevantStatementMonths(): Set<YearMonth> =
        (partsByMonth.keys + statements.keys.map(YearMonth::parse) + history.months("statement")).toSet()

    fun priorStatementMonths(month: YearMonth): Sequence<YearMonth> {
        val first = (relevantStatementMonths() + recurring.map { YearMonth.parse(it.month) }).minOrNull()
            ?: return emptySequence()
        return generateSequence(first) { it.plusMonths(1) }.takeWhile { it < month }
    }

    fun commitments(month: YearMonth, today: LocalDate): List<FixedCommitment> {
        val includePrior = month == YearMonth.from(today)
        val current = fixedAt(month).map { it.commitment(today) }
        val past = if (includePrior) fixedThrough(month.minusMonths(1)).filter { it.remaining > 0 }
            .map { it.commitment(today) }.toList() else emptyList()
        val manual = statement(month).partBalances().map { (part, remaining) -> part.commitment(today, remaining) }
        val pastManual = if (includePrior) priorStatementMonths(month)
            .flatMap { statement(it).partBalances() }.filter { it.second > 0 }
            .map { (part, remaining) -> part.commitment(today, remaining) }.toList() else emptyList()
        return current + manual + past.sortedBy { it.competence } + pastManual.sortedBy { it.competence }
    }
}

internal suspend fun ContasAlfaDatabase.obligations() = ObligationSnapshot(
    planningDao().allFixed(), planningDao().paymentHistory(), financeDao().allCreditTransactions(),
    financeDao().allStatements(), planningDao().allRecurringStatements(),
    planningDao().allFixedAmountRevisions(),
)
