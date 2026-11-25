package br.com.contasalfa.data

import androidx.room.withTransaction
import br.com.contasalfa.finance.creditSchedule
import br.com.contasalfa.finance.creditRemainder
import br.com.contasalfa.finance.MAX_AMOUNT_CENTS
import java.util.UUID
import br.com.contasalfa.finance.MonthlySummary
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

class FinanceRepository internal constructor(
    private val database: ContasAlfaDatabase,
    private val preparePlanning: suspend () -> Unit = {},
) {
    private val dao = database.financeDao()

    fun observeTransactions(month: YearMonth): Flow<List<TransactionEntity>> {
        val firstDay = month.atDay(1).toEpochDay()
        return combine(dao.observeTransactions(firstDay, month.atEndOfMonth().toEpochDay() + 1),
            observeTotals(month)) { transactions, totals ->
            val remainder = creditRemainder(totals.expectedCents, totals.creditCents)
            if (!totals.paid || remainder == 0L) return@combine transactions

            val statement = TransactionEntity(
                amountCents = remainder,
                description = if (totals.creditCents == 0L) "Fatura do cartão" else "Fatura do cartão · parte não detalhada",
                type = TransactionType.EXPENSE,
                dateEpochDay = totals.statementPaidEpochDay ?: firstDay,
                category = "Fatura",
                id = STATEMENT_LEDGER_ID,
            )
            (transactions + statement).sortedWith(compareByDescending<TransactionEntity> { it.dateEpochDay }
                .thenByDescending { it.id })
        }.onStart { preparePlanning() }
    }

    fun observeCategories(): Flow<List<String>> = dao.observeCategories()

    fun observeTransaction(id: Long) = dao.observeTransactionGroup(id)

    fun observeBudget(month: YearMonth): Flow<MonthlyBudgetEntity?> =
        dao.observeBudget(month.toString())

    private fun observeTotals(month: YearMonth) =
        dao.observeSummary(
            month.toString(),
            month.atDay(1).toEpochDay(),
            month.atEndOfMonth().toEpochDay() + 1,
        )

    fun observeSummary(month: YearMonth): Flow<MonthlySummary> =
        observeTotals(month).map {
            MonthlySummary(month, it.spentCents + creditRemainder(it.expectedCents, it.creditCents),
                it.incomeCents, it.limitCents, it.creditCents, it.expectedCents, it.paid,
                it.savingsTargetCents, it.savedCents, it.recurringStatement, it.fixedSpentCents)
        }.onStart { preparePlanning() }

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
        combine(dao.observeDailyTotals(), dao.observeBudgets(), dao.observeStatements(),
            database.planningDao().recurringStatements()) { dailyTotals, budgets, statements, recurring ->
            val totalsByMonth = dailyTotals.groupBy {
                YearMonth.from(LocalDate.ofEpochDay(it.dateEpochDay))
            }
            val budgetsByMonth = budgets.associateBy { YearMonth.parse(it.month) }

            val statementsByMonth = statements.associateBy { YearMonth.parse(it.month) }
            val today = YearMonth.now()
            val activeRecurringMonths = generateSequence(today) { it.minusMonths(1) }.take(6)
                .filter { month -> recurring.lastOrNull { it.month <= month.toString() }?.cents?.let { it > 0 } == true }
                .toSet()
            (totalsByMonth.keys + budgetsByMonth.keys + statementsByMonth.keys + activeRecurringMonths)
                .sortedDescending().map { month ->
                val totals = totalsByMonth[month].orEmpty()
                val credit = totals.sumOf { it.creditCents }
                val expected = statementsByMonth[month]?.expectedCents
                    ?: recurring.lastOrNull { it.month <= month.toString() }?.cents ?: 0
                MonthlySummary(
                    month = month,
                    spentCents = totals.sumOf { it.spentCents } + creditRemainder(expected, credit),
                    incomeCents = totals.sumOf { it.incomeCents },
                    limitCents = budgetsByMonth[month]?.limitCents,
                )
            }
        }.onStart { preparePlanning() }

    suspend fun saveTransaction(transaction: TransactionEntity, firstDue: LocalDate?, installments: Int) {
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
        database.withTransaction {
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
            } else if (previous?.creditGroup != null) {
                deleteExisting(previous)
                dao.insertTransaction(normalized.copy(id = firstId))
            } else if (previous == null) {
                dao.insertTransaction(normalized)
            } else {
                check(dao.updateTransaction(normalized) == 1)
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
