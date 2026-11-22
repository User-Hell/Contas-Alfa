package br.com.contasalfa.data

import br.com.contasalfa.finance.MAX_AMOUNT_CENTS
import br.com.contasalfa.finance.MonthlySummary
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class FinanceRepository internal constructor(private val dao: FinanceDao) {
    fun observeTransactions(month: YearMonth): Flow<List<TransactionEntity>> =
        dao.observeTransactions(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay() + 1)

    fun observeCategories(): Flow<List<String>> = dao.observeCategories()

    fun observeTransaction(id: Long): Flow<TransactionEntity?> = dao.observeTransaction(id)

    fun observeBudget(month: YearMonth): Flow<MonthlyBudgetEntity?> =
        dao.observeBudget(month.toString())

    fun observeSummary(month: YearMonth): Flow<MonthlySummary> =
        dao.observeSummary(
            month.toString(),
            month.atDay(1).toEpochDay(),
            month.atEndOfMonth().toEpochDay() + 1,
        ).map { MonthlySummary(month, it.spentCents, it.incomeCents, it.limitCents) }

    fun observeHistory(): Flow<List<MonthlySummary>> =
        combine(dao.observeDailyTotals(), dao.observeBudgets()) { dailyTotals, budgets ->
            val totalsByMonth = dailyTotals.groupBy {
                YearMonth.from(LocalDate.ofEpochDay(it.dateEpochDay))
            }
            val budgetsByMonth = budgets.associateBy { YearMonth.parse(it.month) }

            (totalsByMonth.keys + budgetsByMonth.keys).sortedDescending().map { month ->
                val totals = totalsByMonth[month].orEmpty()
                MonthlySummary(
                    month = month,
                    spentCents = totals.sumOf { it.spentCents },
                    incomeCents = totals.sumOf { it.incomeCents },
                    limitCents = budgetsByMonth[month]?.limitCents,
                )
            }
        }

    suspend fun saveTransaction(transaction: TransactionEntity) {
        require(transaction.amountCents in 1..MAX_AMOUNT_CENTS) { "Valor fora do intervalo aceito." }
        require(transaction.description.isNotBlank()) { "Informe a descrição." }
        require(transaction.category.isNotBlank()) { "Informe a categoria." }
        LocalDate.ofEpochDay(transaction.dateEpochDay)
        val normalized = transaction.copy(
            description = transaction.description.trim(),
            category = transaction.category.trim(),
        )
        if (normalized.id == 0L) {
            dao.insertTransaction(normalized)
        } else {
            check(dao.updateTransaction(normalized) == 1) { "Lançamento não encontrado." }
        }
    }

    suspend fun deleteTransaction(id: Long) {
        check(dao.deleteTransaction(id) == 1) { "Lançamento não encontrado." }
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
