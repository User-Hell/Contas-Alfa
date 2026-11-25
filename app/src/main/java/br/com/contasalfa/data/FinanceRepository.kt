package br.com.contasalfa.data

import androidx.room.withTransaction
import br.com.contasalfa.finance.creditSchedule
import br.com.contasalfa.finance.creditRemainder
import br.com.contasalfa.finance.MAX_AMOUNT_CENTS
import java.util.UUID
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.ShoppingProjection
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

internal data class MonthlyLedger(
    val transactions: List<TransactionEntity>,
    val pendingFixed: List<FixedCommitment>,
    val summary: MonthlySummary,
)

class FinanceRepository internal constructor(
    private val database: ContasAlfaDatabase,
    private val preparePlanning: suspend () -> Unit = {},
) {
    private val dao = database.financeDao()

    fun observeTransactions(month: YearMonth): Flow<List<TransactionEntity>> =
        observeLedger(month).map { it.transactions }

    internal fun observeLedger(month: YearMonth): Flow<MonthlyLedger> {
        val firstDay = month.atDay(1).toEpochDay()
        val period = month.toString()
        val lastDay = month.plusMonths(1).atDay(1).toEpochDay()
        return database.invalidationTracker.createFlow(
            "transactions", "fixed_items", "monthly_payments", "category_limits", "monthly_budgets",
            "credit_statements", "recurring_statements", "monthly_savings", *cardTables,
        ).map {
            database.withTransaction {
                assembleLedger(month, firstDay, dao.monthLedger(period, firstDay, lastDay), dao.monthTotals(period), database.cardsDao().snapshot())
            }
        }.onStart { preparePlanning() }
    }

    private fun assembleLedger(
        month: YearMonth,
        firstDay: Long,
        entries: List<LedgerEntry>,
        totals: BudgetTotals,
        cards: CardSnapshot,
    ): MonthlyLedger {
        val (posted, planned) = entries.partition { it.pendingFixedId == null }
        val transactions = (posted.map(LedgerEntry::transaction) + cards.paidForLedger(month))
            .sortedWith(compareByDescending<TransactionEntity> { it.dateEpochDay }.thenByDescending { it.id })
        val pending = planned.map { row ->
            FixedCommitment(checkNotNull(row.pendingFixedId), row.transaction.description,
                row.transaction.amountCents, false, month, false)
        }
        val remainder = creditRemainder(totals.expectedCents, totals.creditCents)
        val summary = totals.toMonthlySummary().withCards(cards)
        if (!totals.paid || remainder == 0L) return MonthlyLedger(transactions, pending, summary)

        val statement = TransactionEntity(
            amountCents = remainder,
            description = if (totals.creditCents == 0L) "Fatura do cartão" else "Fatura do cartão · parte não detalhada",
            type = TransactionType.EXPENSE,
            dateEpochDay = totals.statementPaidEpochDay ?: firstDay,
            category = "Fatura",
            id = STATEMENT_LEDGER_ID,
        )
        val withStatement = (transactions + statement)
            .sortedWith(compareByDescending<TransactionEntity> { it.dateEpochDay }.thenByDescending { it.id })
        return MonthlyLedger(withStatement, pending, summary)
    }

    internal fun observeSuggestionHistory() = dao.observeSuggestionHistory()

    fun observeCategories(): Flow<List<String>> = dao.observeCategories()

    fun observeTransaction(id: Long) = dao.observeTransactionGroup(id)

    fun observeBudget(month: YearMonth): Flow<MonthlyBudgetEntity?> =
        dao.observeBudget(month.toString())

    private fun observeTotals(month: YearMonth) = dao.observeSummary(month.toString())

    fun observeSummary(month: YearMonth): Flow<MonthlySummary> =
        combine(observeTotals(month), CardRepository(database).state) { totals, cards -> totals.toMonthlySummary().withCards(cards) }
            .onStart { preparePlanning() }

    internal fun observeProjection(today: LocalDate): Flow<ShoppingProjection> {
        val month = YearMonth.from(today)
        val totals = dao.observeProjection(month.minusMonths(3).toString(), month.plusMonths(24).toString())
        return combine(totals, CardRepository(database).state) { records, cards ->
            ShoppingProjection(records.map { it.toMonthlySummary().withCards(cards) }, today)
        }.onStart { preparePlanning() }
    }

    suspend fun saveStatement(month: YearMonth, expected: Long, recurring: Boolean) {
        require(expected in 0..MAX_AMOUNT_CENTS)
        val period = month.toString()
        database.withTransaction {
            val existing = dao.findStatement(period)
            dao.saveStatement(CreditStatement(period, expected, existing?.paid ?: false))
            val rules = database.planningDao()
            if (recurring || rules.recurringAmount(period) > 0) {
                rules.saveRecurring(RecurringStatement(period, if (recurring) expected else 0))
            }
        }
    }

    suspend fun setStatementPaid(month: YearMonth, paid: Boolean) {
        preparePlanning()
        saveMonthlyPayment(database, month, "statement", paid)
    }

    fun observeHistory(): Flow<List<MonthlySummary>> =
        combine(dao.observeHistory(YearMonth.now().toString()), CardRepository(database).state) { totals, cards ->
            totals.map { it.toMonthlySummary().withCards(cards) }
        }
            .onStart { preparePlanning() }

    suspend fun saveTransaction(transaction: TransactionEntity, firstDue: LocalDate?, installments: Int): Long {
        require(transaction.amountCents in 1..MAX_AMOUNT_CENTS) { "Valor fora do intervalo aceito." }
        require(firstDue == null || transaction.type == TransactionType.EXPENSE)
        require(firstDue == null || firstDue.toEpochDay() >= transaction.dateEpochDay)
        LocalDate.ofEpochDay(transaction.dateEpochDay)
        val normalized = transaction.copy(
            description = transaction.description.trim(),
            category = transaction.category.trim().ifBlank { "Sem categoria" },
            purchaseDay = null,
            creditGroup = null,
        )
        return database.withTransaction {
            val previous = if (normalized.id == 0L) null else checkNotNull(dao.findTransaction(normalized.id))
            val firstId = previous?.creditGroup?.let { checkNotNull(dao.firstInstallmentId(it)) } ?: normalized.id
            if (previous?.type == TransactionType.EXPENSE && normalized.type == TransactionType.INCOME) {
                database.shoppingDao().unlinkExpense(previous.id, previous.creditGroup)
            }
            if (firstDue != null) {
                val group = previous?.creditGroup ?: UUID.randomUUID().toString()
                if (previous != null) deleteExisting(previous)
                val schedule = creditSchedule(normalized.amountCents, firstDue, installments)
                dao.insertTransactions(schedule.mapIndexed { index, (date, amount) ->
                    normalized.copy(
                        id = if (index == 0) firstId else 0L, amountCents = amount, dateEpochDay = date.toEpochDay(),
                        purchaseDay = normalized.dateEpochDay, creditGroup = group,
                    )
                })
                checkNotNull(dao.firstInstallmentId(group))
            } else if (previous?.creditGroup != null) {
                deleteExisting(previous)
                dao.insertTransaction(normalized.copy(id = firstId))
            } else if (previous == null) {
                dao.insertTransaction(normalized)
            } else {
                check(dao.updateTransaction(normalized) == 1)
                normalized.id
            }
        }
    }

    suspend fun deleteTransaction(id: Long) {
        database.withTransaction {
            val transaction = checkNotNull(dao.findTransaction(id))
            database.shoppingDao().unlinkExpense(id, transaction.creditGroup)
            deleteExisting(transaction)
        }
    }

    private suspend fun deleteExisting(transaction: TransactionEntity) {
        val group = transaction.creditGroup
        if (group == null) {
            check(dao.deleteTransaction(transaction.id) == 1)
        } else {
            check(dao.deleteCreditGroup(group) > 0)
        }
    }


    suspend fun setSavings(month: YearMonth, target: Long?, saved: Long) {
        require(target == null || target in 1..MAX_AMOUNT_CENTS)
        require(saved in 0..MAX_AMOUNT_CENTS)
        dao.saveSavings(MonthlySavings(month.toString(), target, saved))
    }

    suspend fun setBudget(month: YearMonth, limitCents: Long?) {
        if (limitCents == null) {
            dao.deleteBudget(month.toString())
        } else {
            require(limitCents in 1..MAX_AMOUNT_CENTS) { "Limite fora do intervalo aceito." }
            dao.saveBudget(MonthlyBudgetEntity(month.toString(), limitCents))
        }
    }
}

private fun BudgetTotals.toMonthlySummary() = MonthlySummary(
    month = YearMonth.parse(month),
    spentCents = spentCents + creditRemainder(expectedCents, creditCents),
    incomeCents = incomeCents,
    limitCents = limitCents,
    creditCents = creditCents,
    expectedCreditCents = expectedCents,
    creditPaid = paid,
    savingsTargetCents = savingsTargetCents,
    savedCents = savedCents,
    recurringStatement = recurringStatement,
    fixedSpentCents = fixedSpentCents,
    pendingFixedCents = pendingFixedCents,
    pendingIncomeCents = pendingIncomeCents,
    fixedPaidCount = fixedPaidCount,
    pendingFixedCount = pendingFixedCount,
    manualFirstCents = manualFirstCents,
    manualScheduleAdjustment = manualScheduleAdjustment,
)

private fun MonthlySummary.withCards(cards: CardSnapshot) = copy(
    cardBookedCents = cards.booked(month, LocalDate.now()),
    cardFirstCents = cards.firstBooked(month, LocalDate.now()),
    cardInvoiceCents = cards.cards.sumOf { cards.invoice(it, month).total },
    cardRealizedCents = cards.paidForLedger(month).sumOf { it.amountCents },
)
