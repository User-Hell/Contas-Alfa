package br.com.contasalfa.data

import androidx.room.withTransaction
import br.com.contasalfa.finance.creditSchedule
import br.com.contasalfa.finance.CategoryOverrun
import br.com.contasalfa.finance.categorySpending
import br.com.contasalfa.finance.RealizedMonth
import br.com.contasalfa.finance.realizedMonth
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.closeMonth
import br.com.contasalfa.finance.planForClosing
import br.com.contasalfa.finance.financialCalendar
import br.com.contasalfa.finance.scenarioOfficialSource
import br.com.contasalfa.finance.scenarioPlanSources
import br.com.contasalfa.finance.MAX_AMOUNT_CENTS
import java.util.UUID
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.ProjectionEvidence
import br.com.contasalfa.finance.ProjectionInstallmentItem
import br.com.contasalfa.finance.ShoppingProjection
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

internal data class MonthlyLedger(
    val transactions: List<TransactionEntity>,
    val pendingFixed: List<FixedCommitment>,
    val summary: MonthlySummary,
    val statementDetails: List<TransactionEntity> = emptyList(),
    val projectionEvidence: ProjectionEvidence? = null,
    val categoryOverruns: List<CategoryOverrun> = emptyList(),
    val expenseSources: Map<Long, LedgerExpenseSource> = emptyMap(),
    val diagnostics: br.com.contasalfa.finance.InsightDiagnosticDetails? = null,
)

class FinanceRepository internal constructor(
    private val database: ContasAlfaDatabase,
    private val preparePlanning: suspend () -> Unit = {},
    private val registrationRules: Flow<RegistrationRules> = kotlinx.coroutines.flow.flowOf(RegistrationRules()),
) {
    private val dao = database.financeDao()

    internal suspend fun loadExampleMonth(today: LocalDate, startDay: Int): Boolean = database.withTransaction {
        val competence = br.com.contasalfa.finance.financialCompetence(today, startDay)
        val period = br.com.contasalfa.finance.FinancialMonth(competence, startDay)
        val start = period.start.toEpochDay()
        val end = period.endExclusive.toEpochDay()
        if (dao.cashTransactions(start, end).isNotEmpty() ||
            dao.allCreditTransactions().any { it.dateEpochDay in start until end }) return@withTransaction false

        fun example(day: Long, amount: Long, name: String, type: TransactionType, category: String) =
            TransactionEntity(amount, "Exemplo · $name", type,
                minOf(period.start.plusDays(day), today).toEpochDay(), category)

        dao.insertTransactions(listOf(
            example(0, 425_000, "Salário", TransactionType.INCOME, "Salário"),
            example(1, 125_000, "Aluguel", TransactionType.EXPENSE, "Moradia"),
            example(3, 24_590, "Supermercado", TransactionType.EXPENSE, "Alimentação"),
            example(5, 9_990, "Internet", TransactionType.EXPENSE, "Moradia"),
            example(8, 12_000, "Combustível", TransactionType.EXPENSE, "Transporte"),
            example(11, 7_450, "Restaurante", TransactionType.EXPENSE, "Alimentação"),
        ))
        true
    }

    fun observeTransactions(month: YearMonth): Flow<List<TransactionEntity>> =
        observeLedger(month).map { it.transactions }

    private val overviewTables = (obligationTables + cardTables +
        arrayOf("category_limits", "category_limit_rules", "reserve_accounts", "reserve_movements", "monthly_budgets", "monthly_savings", "monthly_closing_plans", "shopping_items", "reserve_cost_history")).distinct().toTypedArray()

    internal fun observeLedger(month: YearMonth, startDay: Int = 1, includeDiagnostics: Boolean = false): Flow<MonthlyLedger> =
        observeFinancialState { state ->
            state.ledger(dao.monthTotals(month.toString()),
                linkedShoppingExpenses = database.shoppingDao().linkedExpenses().toSet(), startDay = startDay,
                includeDiagnostics = includeDiagnostics)
        }

    internal fun observeMonthlyClosing(month: YearMonth) = observeFinancialState { state ->
        val original = database.monthlyClosingPlanDao().find(month.toString())?.asPlan()
        val ledger = state.ledger(dao.monthTotals(month.toString()))
        val budget = state.budget(ledger.summary)
        val previous = state.budget(state.ledger(dao.monthTotals(month.minusMonths(1).toString())).summary)
        closeMonth(original, budget, previous, ledger.categoryOverruns)
    }

    internal suspend fun captureOriginalPlan(month: YearMonth): Boolean {
        preparePlanning()
        val plans = registrationRules.first().plans
        return database.withTransaction {
            val obligations = database.obligations()
            val state = FinanceRead(dao, database.planningDao(), obligations,
                database.cardSnapshot(obligations.history), LocalDate.now(), database.reserveLedgerDao(), plans)
            val period = month.toString()
            val plan = state.budget(state.ledger(dao.monthTotals(period)).summary).planForClosing()
            database.monthlyClosingPlanDao().capture(
                MonthlyClosingPlan(period, plan.incomeCents, plan.expenseCents, plan.savingsCents),
            ) != -1L
        }
    }

    internal suspend fun budgetForReserveMovement(today: LocalDate, startDay: Int): br.com.contasalfa.finance.MonthlyBudget {
        val month = br.com.contasalfa.finance.financialCompetence(today, startDay)
        val obligations = database.obligations()
        val state = FinanceRead(dao, database.planningDao(), obligations,
            database.cardSnapshot(obligations.history), today, database.reserveLedgerDao())
        return state.budget(state.ledger(dao.monthTotals(month.toString()), startDay = startDay).summary)
    }

    internal fun observeLimitWarnings(
        month: YearMonth, startDay: Int, configured: Map<String, br.com.contasalfa.data.LimitPresentation>,
    ): Flow<List<br.com.contasalfa.finance.LimitWarningObservation>> {
        if (configured.values.none { it.warningPercent != null }) return kotlinx.coroutines.flow.flowOf(emptyList())
        return observeFinancialState {
            val period = br.com.contasalfa.finance.FinancialMonth(month, startDay)
            val entries = dao.cashTransactions(period.start.toEpochDay(), period.endExclusive.toEpochDay())
            resolvedCategoryLimits(database.planningDao(), dao, month, startDay).mapNotNull { limit ->
                val key = limitCategoryKey(limit.name)
                val warning = configured[key]?.warningPercent ?: return@mapNotNull null
                val spent = br.com.contasalfa.finance.categorySpending(entries, limit.name).cents
                br.com.contasalfa.finance.LimitWarningObservation(key, limit.name, limit.cents, spent, warning)
            }
        }
    }

    internal fun observeEssentialInstallments(month: YearMonth, startDay: Int) =
        observeFinancialState { it.essentialInstallments(br.com.contasalfa.finance.FinancialMonth(month, startDay)) }

    internal fun observeEssentialCategories(month: YearMonth, startDay: Int) =
        database.invalidationTracker.createFlow("transactions").map {
            database.withTransaction {
                val current = br.com.contasalfa.finance.financialCompetence(LocalDate.now(), startDay)
                val endingBefore = minOf(month, current)
                val entries = (12L downTo 1L).map { offset ->
                    val period = br.com.contasalfa.finance.FinancialMonth(endingBefore.minusMonths(offset), startDay)
                    dao.cashTransactions(period.start.toEpochDay(), period.endExclusive.toEpochDay())
                }
                br.com.contasalfa.finance.essentialCategorySources(entries)
            }
        }

    internal fun observeCalendar(month: YearMonth, startDay: Int = 1, opening: Long? = null) =
        observeFinancialState { state -> state.calendar(dao.monthTotals(month.toString()), startDay, opening) }

    private fun <T> observeFinancialState(read: suspend (FinanceRead) -> T): Flow<T> =
        database.invalidationTracker.createFlow(*overviewTables).combine(registrationRules) { _, rules ->
            database.withTransaction {
                val obligations = database.obligations()
                read(FinanceRead(dao, database.planningDao(), obligations,
                    database.cardSnapshot(obligations.history), LocalDate.now(), database.reserveLedgerDao(), rules.plans))
            }
        }.onStart { preparePlanning() }

    fun observeStatementObligation(month: YearMonth): Flow<StatementObligation> =
        observeFinancialState { it.obligations.statement(month).display() }

    internal fun observeSuggestionHistory() = dao.observeSuggestionHistory()

    internal fun observeRegistrationWeek(date: LocalDate): Flow<List<TransactionEntity>> {
        val monday = date.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        return database.invalidationTracker.createFlow("transactions").map {
            dao.cashTransactions(monday.toEpochDay(), monday.plusDays(7).toEpochDay())
        }
    }

    fun observeCategories(): Flow<List<String>> = dao.observeCategories()

    fun observeTransaction(id: Long) = dao.observeTransactionGroup(id)

    fun observeBudget(month: YearMonth): Flow<MonthlyBudgetEntity?> =
        dao.observeBudget(month.toString())

    fun observeSummary(month: YearMonth): Flow<MonthlySummary> =
        observeLedger(month).map { it.summary }

    internal fun observeScenarioReference(today: LocalDate, startDay: Int) = observeFinancialState { state ->
        val current = br.com.contasalfa.finance.financialCompetence(today, startDay)
        val first = current.plusMonths(1)
        val totals = dao.projectionTotals(first.toString(), current.plusMonths(24).toString())
        val bills = mutableListOf<br.com.contasalfa.finance.ScenarioBill>()
        val sources = mutableListOf<br.com.contasalfa.finance.ScenarioOfficialSource>()
        val reserveDao = database.reserveLedgerDao()
        val balances = reserveDao.balances().associate { it.accountId to it.savedCents }
        val fundingAccounts = reserveDao.accounts().map { ReserveAccountBalance(it, balances.getOrDefault(it.id, 0L)) }
        val margins = totals.associate { row ->
            val month = YearMonth.parse(row.month)
            val period = br.com.contasalfa.finance.FinancialMonth(month, startDay)
            val ledger = state.ledger(row, startDay = startDay)
            val calendar = state.calendarFor(period, ledger.transactions)
            val events = calendar.weeks.flatten().filterNotNull().flatMap { it.events } + calendar.undated
            events.forEach { event ->
                event.scenarioOfficialSource(month)?.let(sources::add)
                val source = event.source
                val due = event.date
                val remaining = event.remainingCents
                if (event.type == br.com.contasalfa.finance.CalendarEventType.INVOICE_DUE &&
                    source is br.com.contasalfa.finance.CalendarEventSource.CardBill && due != null &&
                    remaining != null && remaining > 0L
                ) {
                    bills += br.com.contasalfa.finance.ScenarioBill(
                        "${source.cardId}:${source.month}", event.title, due, remaining, state.scenarioInvoiceParts(source),
                    )
                }
            }
            val budget = state.budget(ledger.summary)
            sources += scenarioPlanSources(month, budget, ledger.summary.savingsTargetCents)
            sources += br.com.contasalfa.finance.scenarioFundingSources(month, fundingAccounts)
            month to br.com.contasalfa.finance.scenarioPeriodMargin(budget, calendar)
        }
        br.com.contasalfa.finance.ScenarioReference(today.toEpochDay(), margins, startDay,
            bills.distinctBy { it.id }.sortedWith(compareBy({ it.due }, { it.id })),
            sources.distinctBy { it.id }.sortedWith(compareBy({ it.month }, { it.id })))
    }

    internal fun observeProjection(today: LocalDate): Flow<ShoppingProjection> {
        val month = YearMonth.from(today)
        return observeFinancialState { state ->
            val totals = dao.projectionTotals(month.minusMonths(3).toString(), month.plusMonths(24).toString())
            val months = totals.map { state.ledger(it, includeProjectionEvidence = true) }
            val reserves = database.reserveLedgerDao()
            val balances = reserves.balances().associate { it.accountId to it.savedCents }
            val accounts = reserves.accounts().map { ReserveAccountBalance(it, balances.getOrDefault(it.id, 0L)) }
            ShoppingProjection(months.map { it.summary }, today,
                months.associate { it.summary.month to checkNotNull(it.projectionEvidence) }, accounts)
        }
    }

    suspend fun saveStatement(month: YearMonth, expected: Long, recurring: Boolean) {
        require(expected in 0..MAX_AMOUNT_CENTS)
        val period = month.toString()
        database.withTransaction {
            val snapshot = database.obligations()
            val bill = snapshot.statement(month)
            val rules = database.planningDao()
            val frozen = bill.settlement.latest
            if (frozen != null && snapshot.history.rows(bill.key).isEmpty()) {
                rules.saveRecordedPayment(ObligationPaymentRow(period, bill.key.id,
                    frozen.date.toEpochDay(), frozen.cents, true, bill.planned))
            }
            val existing = dao.findStatement(period)
            dao.saveStatement(CreditStatement(period, expected, existing?.paid ?: false))
            if (recurring || rules.recurringAmount(period) > 0) {
                rules.saveRecurring(RecurringStatement(period, if (recurring) expected else 0))
            }
        }
    }

    suspend fun setStatementPaid(month: YearMonth, paid: Boolean) {
        preparePlanning()
        saveMonthlyPayment(database, month, "statement", paid)
    }

    suspend fun recordStatementPayment(month: YearMonth, cents: Long, settled: Boolean, date: LocalDate) {
        preparePlanning()
        database.withTransaction {
            val snapshot = database.obligations()
            val bill = snapshot.statement(month)
            require(bill.total > 0)
            database.planningDao().recordMovement(bill.key, snapshot.history, bill.settlement, bill.base,
                bill.planned, cents, settled, date)
        }
    }

    suspend fun revertStatementPayment(month: YearMonth, date: LocalDate) {
        preparePlanning()
        database.withTransaction { database.planningDao().revertMovement(ObligationKey(month, "statement"), date) }
    }

    internal fun realizedTrend(month: YearMonth, startDay: Int): Flow<List<RealizedMonth>> =
        observeFinancialState { state ->
            val shoppingExpenses = database.shoppingDao().linkedExpenses().toSet()
            dao.projectionTotals(month.minusMonths(6).toString(), month.toString())
                .map { realizedMonth(state.ledger(it, startDay = startDay, linkedShoppingExpenses = shoppingExpenses).summary, LocalDate.now()) }
                .sortedBy { it.month }
        }

    internal fun fullRealizedTrend(month: YearMonth, startDay: Int): Flow<List<br.com.contasalfa.finance.RealizedMonth>> =
        observeFinancialState { state ->
            val shoppingExpenses = database.shoppingDao().linkedExpenses().toSet()
            val rows = dao.historyTotals(month.toString())
            val candidates = rows.map { YearMonth.parse(it.month) }.flatMap {
                if (startDay == 1) listOf(it) else listOf(it.minusMonths(1), it)
            }.filter { it <= month }.distinct().sorted()
            val totals = rows.associateBy { YearMonth.parse(it.month) }
            candidates.map { competence ->
                val row = totals[competence] ?: dao.monthTotals(competence.toString())
                realizedMonth(state.ledger(row, startDay = startDay, linkedShoppingExpenses = shoppingExpenses).summary, LocalDate.now())
            }.filter { it.month == month || it.receivedIncomeCents != 0L || it.cashExpenseCents != 0L }
        }

    fun observeHistory(): Flow<List<MonthlySummary>> = observeFinancialState { state ->
        val totals = dao.historyTotals(YearMonth.now().toString())
        totals.map { state.ledger(it).summary }
    }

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
            require(previous == null || !database.checkoutDao().ownsExpense(previous.id)) {
                "Este lançamento pertence a uma aquisição. Gerencie a compra em Compras."
            }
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

    internal suspend fun registerUnexpectedExpense(
        entry: TransactionEntity, reserve: ReserveLedgerRepository, operationId: String?,
    ): Pair<Long, List<Long?>> = database.withTransaction {
        require(entry.id == 0L && entry.type == TransactionType.EXPENSE)
        val id = saveTransaction(entry, null, 1)
        val receipt = if (operationId == null) emptyList() else reserve.registerMovement(
            operationId, LocalDate.ofEpochDay(entry.dateEpochDay), EMERGENCY_RESERVE_ID, -entry.amountCents,
        )
        id to receipt
    }

    internal suspend fun undoUnexpectedExpense(
        id: Long, reserve: ReserveLedgerRepository, operationId: String?, receipt: List<Long?>,
    ) = database.withTransaction {
        if (operationId != null) reserve.undoMovementRegistration(operationId, EMERGENCY_RESERVE_ID, receipt)
        deleteTransaction(id)
    }

    suspend fun deleteTransaction(id: Long) {
        database.withTransaction {
            require(!database.checkoutDao().ownsExpense(id)) {
                "Este lançamento pertence a uma aquisição. Gerencie a compra em Compras."
            }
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
            val snapshot = database.obligations()
            val parts = snapshot.parts.filter { it.entry.creditGroup == group }
            require(parts.none { it.settlement.movements.isNotEmpty() ||
                snapshot.statement(it.key.month).settlement.movements.isNotEmpty() }) {
                "Estorne os pagamentos vinculados antes de editar ou excluir a compra."
            }
            val planning = database.planningDao()
            planning.deletePaymentsForCredit("credit:$group:%")
            planning.deleteMarkersForCredit("credit:$group:%")
            check(dao.deleteCreditGroup(group) > 0)
        }
    }


    suspend fun setSavings(month: YearMonth, target: Long?, saved: Long) {
        require(target == null || target in 1..MAX_AMOUNT_CENTS)
        require(saved in 0..MAX_AMOUNT_CENTS)
        dao.saveSavings(MonthlySavings(month.toString(), target, saved))
    }

    internal suspend fun setSavingsTarget(month: YearMonth, target: Long?) = database.withTransaction {
        val saved = dao.monthTotals(month.toString()).savedCents
        setSavings(month, target, saved)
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

private class FinanceRead(
    private val finance: FinanceDao,
    private val planning: PlanningDao,
    val obligations: ObligationSnapshot,
    private val cards: CardSnapshot,
    private val today: LocalDate,
    private val reserves: ReserveLedgerDao,
    private val planOverrides: Map<String, br.com.contasalfa.finance.PlanDistributionOverride> = emptyMap(),
) {
    private val allInvoices = cards.allInvoices()
    private val invoicesByMonth = allInvoices.groupBy(CardInvoice::month)
    private val paidFixeds by lazy { obligations.fixedWithMovements() }
    private val statementLedger by lazy {
        obligations.relevantStatementMonths().flatMap { obligations.statement(it).sourcedLedger() }
    }

    fun essentialInstallments(period: br.com.contasalfa.finance.FinancialMonth) =
        essentialInstallmentSources(period, obligations, allInvoices)

    fun budget(summary: MonthlySummary) = calculateMonthlyBudget(summary, today)

    fun scenarioInvoiceParts(source: br.com.contasalfa.finance.CalendarEventSource.CardBill): List<br.com.contasalfa.finance.ScenarioBillPart> {
        val card = cards.cards.firstOrNull { it.id == source.cardId } ?: return emptyList()
        val bill = cards.invoice(card, source.month)
        if (bill.settlement.movements.isNotEmpty() || bill.saved?.actualCents != null || bill.saved?.expectedCents != null) return emptyList()
        return bill.parts.filter { it.purchase.count > 1 }.map { part ->
            br.com.contasalfa.finance.ScenarioBillPart("${part.purchase.id}:${part.index}",
                "${part.purchase.name} · ${part.index}/${part.purchase.count}", part.cents)
        }.sortedBy { it.id }
    }

    fun calendarFor(period: br.com.contasalfa.finance.FinancialMonth, entries: List<TransactionEntity>) =
        financialCalendar(period.competence, entries, obligations, cards, today, period)

    suspend fun calendar(totals: BudgetTotals, startDay: Int, opening: Long?): br.com.contasalfa.finance.FinancialCalendar {
        val month = YearMonth.parse(totals.month)
        val period = br.com.contasalfa.finance.FinancialMonth(month, startDay)
        val ledger = ledger(totals, startDay = startDay)
        val calendar = financialCalendar(month, ledger.transactions, obligations, cards, today, period)
        val eligibleRealized = if (today in period) {
            val observed = calendar.weeks.flatten().filterNotNull().map { it.ledger }.filter { it.date <= today }
            if (opening != null || observed.any { it.entries.isNotEmpty() }) {
                val cash = br.com.contasalfa.finance.dailyCashFlow(observed, today).lastOrNull()?.accumulatedCents ?: 0L
                val reserved = reserves.netMovement(period.start.toEpochDay(), today.plusDays(1).toEpochDay())
                br.com.contasalfa.finance.realizedUnreservedCash(cash, ledger.summary.savedCents, reserved)
            } else null
        } else null
        return calendar.copy(projectionBase = br.com.contasalfa.finance.calendarProjectionBase(period, today, opening, eligibleRealized),
            confirmedOpeningCents = opening)
    }

    suspend fun ledger(
        totals: BudgetTotals,
        includeProjectionEvidence: Boolean = false,
        linkedShoppingExpenses: Set<Long>? = null,
        startDay: Int = 1,
        includeDiagnostics: Boolean = false,
    ): MonthlyLedger {
        val month = YearMonth.parse(totals.month)
        val period = br.com.contasalfa.finance.FinancialMonth(month, startDay)
        val first = period.start.toEpochDay()
        val last = period.endExclusive.toEpochDay()
        val posted = finance.cashTransactions(first, last)
        val fixed = obligations.fixedForPeriod(period)
        val fixedCash = paidFixeds.flatMap { occurrence ->
            occurrence.settlement.movements.filter { it.cents > 0 && it.date in period }.map {
                occurrence to paymentEntry(it, occurrence.item.name, occurrence.item.income,
                    occurrence.item.category ?: "Fixos")
            }
        }
        val cardCash = cards.paidForLedger(period)
        val statements = statementLedger.filter { it.transaction.dateEpochDay in first until last }
        val otherCash = statements.map(StatementLedgerEntry::transaction) + cardCash
        val entries = (posted + fixedCash.map { it.second } + otherCash)
            .sortedWith(compareByDescending<TransactionEntity> { it.dateEpochDay }.thenByDescending { it.id })
        val expenses = entries.filter { it.type == TransactionType.EXPENSE }
        val paidFixed = fixedCash.filter { it.second.type == TransactionType.EXPENSE }
        val statement = obligations.statement(month)
        val invoices = invoicesByMonth[month].orEmpty()
        val fixedOut = fixed.filterNot { it.item.income }
        val current = br.com.contasalfa.finance.financialCompetence(today, startDay)
        val pastFixed = if (month == current) obligations.priorFixed(period)
            .filter { !it.item.income && it.remaining > 0 }.sumOf { it.remaining } else 0L
        val pastStatements = if (month == current) obligations.priorStatementMonths(month)
            .sumOf { obligations.statement(it).remaining } else 0L
        val pastInvoices = if (month == current) allInvoices.filter { it.month < month } else emptyList()
        val pastOther = pastStatements + pastInvoices.sumOf(CardInvoice::remainingCents)
        val dueParts = statement.partBalances()
        val detailedOverdue = dueParts.filter { (part, _) -> part.due < today }.sumOf { it.second }
        val statementOverdue = if (statement.due < today) statement.remaining else detailedOverdue
        val overdue = fixedOut.filter { it.dueOrEnd < today }.sumOf(FixedOccurrence::remaining) + pastFixed +
            statementOverdue + pastStatements + (invoices + pastInvoices).filter { it.due < today }
                .sumOf(CardInvoice::remainingCents)
        val upcoming = if (month == current) {
            val end = today.plusDays(7)
            val through = YearMonth.from(end)
            val civil = YearMonth.from(today)
            val soonFixed = obligations.fixedAt(civil) + if (through > civil) obligations.fixedAt(through) else emptyList()
            val months = if (through > month) listOf(month, through) else listOf(month)
            val soonStatements = months.map(obligations::statement)
            soonFixed.count { !it.item.income && it.remaining > 0 && (it.due ?: LocalDate.MIN) in today..end } +
                allInvoices.count { it.remainingCents > 0 && it.due in today..end } +
                soonStatements.sumOf { st ->
                    val parts = st.partBalances()
                    parts.count { (part, balance) -> balance > 0 && part.due in today..end } +
                        if (st.due in today..end && st.remaining > parts.sumOf { it.second }) 1 else 0
                }
        } else 0
        val limits = resolvedCategoryLimits(planning, finance, month, startDay)
        val usedByCategory = limits.map { categorySpending(posted, it.name).cents }
        val remainingByCategory = limits.zip(usedByCategory) { limit, used -> limit.cents - used }
        val nominalFixed = fixedOut.filter { it.item.firstInstallment == null }
        val nominalInstallments = fixedOut.filter { it.item.firstInstallment != null }
        val statementDisplay = statement.display()
        val expenseCents = expenses.sumOf(TransactionEntity::amountCents)
        val fixedPaidCents = paidFixed.filter { it.first.item.firstInstallment == null }.sumOf { it.second.amountCents }
        val reservePlan = reserves.account(EMERGENCY_RESERVE_ID)
        val plannedReserve = reservePlan?.takeIf { month == current }?.let {
            if (it.referenceCents != null) it.temporaryMonthlyCents ?: it.monthlyCents else it.monthlyCents
        } ?: 0L
        val reserveProgress = if (plannedReserve > 0L) reserves.netAccountMovement(EMERGENCY_RESERVE_ID, first, last) else 0L
        val summary = MonthlySummary(
            month = month,
            planOverride = planOverrides[month.toString()],
            spentCents = expenseCents,
            incomeCents = entries.filter { it.type == TransactionType.INCOME }.sumOf(TransactionEntity::amountCents),
            limitCents = limits.takeIf { it.isNotEmpty() }?.sumOf { it.cents } ?: totals.limitCents,
            categoryLimitBaseCents = limits.takeIf { it.isNotEmpty() }?.sumOf { it.baseCents },
            categoryLimitUsedCents = usedByCategory.takeIf { it.isNotEmpty() }?.sum(),
            creditCents = statement.detailed,
            expectedCreditCents = totals.expectedCents,
            creditPaid = statement.settled,
            savingsTargetCents = totals.savingsTargetCents,
            savedCents = totals.savedCents,
            netReserveMovementCents = reserves.netMovement(first, last),
            financialMonthStartDay = startDay,
            plannedReserveContributionCents = plannedReserve,
            reserveContributionProgressCents = reserveProgress,
            recurringStatement = totals.recurringStatement,
            fixedSpentCents = fixedPaidCents,
            pendingFixedCents = fixedOut.sumOf(FixedOccurrence::remaining),
            pendingIncomeCents = fixed.filter { it.item.income }.sumOf(FixedOccurrence::remaining),
            fixedPaidCount = fixedOut.count { it.settlement.settled },
            pendingFixedCount = fixedOut.count { it.remaining > 0 },
            cardBookedCents = cards.booked(month, today),
            cardFirstCents = cards.firstBooked(month, today),
            manualFirstCents = totals.manualFirstCents,
            manualScheduleAdjustment = totals.manualScheduleAdjustment,
            cardRealizedCents = cardCash.sumOf(TransactionEntity::amountCents),
            cardInvoiceCents = invoices.sumOf(CardInvoice::total),
            cashExpenseCents = expenseCents,
            cashEverydayCents = posted.filter { it.type == TransactionType.EXPENSE }.sumOf(TransactionEntity::amountCents),
            plannedFixedCents = nominalFixed.sumOf(FixedOccurrence::original),
            plannedOtherObligationsCents = nominalInstallments.sumOf(FixedOccurrence::original) +
                statement.planned + invoices.sumOf(CardInvoice::plannedCents),
            realizedOtherObligationsCents = otherCash.sumOf(TransactionEntity::amountCents) +
                paidFixed.filter { it.first.item.firstInstallment != null }.sumOf { it.second.amountCents },
            openOtherObligationsCents = statement.remaining + invoices.sumOf(CardInvoice::remainingCents),
            overdueObligationsCents = overdue,
            priorOpenObligationsCents = pastFixed + pastOther,
            upcomingObligationCount = upcoming,
            categoryLimitRemainingCents = remainingByCategory.takeIf { it.isNotEmpty() }
                ?.sumOf { it.coerceAtLeast(0) },
            overdrawnCategoryCount = remainingByCategory.count { it < 0 },
            futureInstallmentCount = obligations.parts.count { it.key.month > month } +
                allInvoices.filter { it.month > month }.sumOf { it.parts.size },
            statementPaidCents = statementDisplay.paidCents,
            statementOutstandingCents = statement.remaining,
        )
        val pending = fixedOut.filter { it.remaining > 0 }.map { it.commitment(today) }
        val projection = if (includeProjectionEvidence) {
            val cardParts = invoices.flatMap(CardInvoice::parts)
            ProjectionEvidence(
                explicit = totals.hasExplicitPlan || totals.hasExplicitStatement || entries.isNotEmpty() ||
                    fixed.any { it.item.starts == totals.month || it.item.firstInstallment != null } ||
                    statement.parts.isNotEmpty() || invoices.any { it.saved != null || it.parts.isNotEmpty() },
                recurring = fixed.any { it.item.firstInstallment == null && it.item.starts < totals.month } ||
                    totals.recurringStatement && !totals.hasExplicitStatement,
                incomeKnown = entries.any { it.type == TransactionType.INCOME } || fixed.any { it.item.income } ||
                    (!month.isAfter(YearMonth.from(today)) && totals.hasExplicitPlan),
                installmentCents = nominalInstallments.sumOf(FixedOccurrence::original) +
                    statement.parts.filter { it.count > 1 }.sumOf(ManualPart::amount) +
                    cardParts.filter { it.purchase.count > 1 }.sumOf(CardPart::cents),
                installmentItems = buildList {
                    nominalInstallments.forEach {
                        add(ProjectionInstallmentItem("fixo:${it.item.id}", it.item.name, it.original))
                    }
                    statement.parts.filter { it.count > 1 }.forEach {
                        add(ProjectionInstallmentItem("legado:${it.entry.creditGroup ?: it.entry.id}", it.name, it.amount))
                    }
                    cardParts.filter { it.purchase.count > 1 }.forEach {
                        add(ProjectionInstallmentItem("cartao:${it.purchase.id}", it.purchase.name, it.cents))
                    }
                },
                installmentsEnding = buildList {
                    nominalInstallments.forEach { occurrence ->
                        val item = occurrence.item
                        val number = checkNotNull(item.firstInstallment) +
                            ChronoUnit.MONTHS.between(YearMonth.parse(item.starts), month)
                        if (number == item.totalInstallments?.toLong()) add(item.name)
                    }
                    statement.parts.filter { it.count > 1 && it.number == it.count }.forEach { add(it.name) }
                    cardParts.filter { it.purchase.count > 1 && it.index == it.purchase.count }
                        .forEach { add(it.purchase.name) }
                },
            )
        } else null
        val overruns = limits.zip(remainingByCategory).mapNotNull { (limit, remaining) ->
            if (remaining < 0) CategoryOverrun(limit.name, -remaining) else null
        }
        val sources = if (linkedShoppingExpenses == null) emptyMap() else buildMap {
            posted.filter { it.type == TransactionType.EXPENSE }.forEach {
                put(it.id, if (it.id in linkedShoppingExpenses) LedgerExpenseSource.SHOPPING else LedgerExpenseSource.EVERYDAY)
            }
            fixedCash.filter { !it.first.item.income }.forEach { (occurrence, entry) ->
                put(entry.id, if (occurrence.item.firstInstallment == null) LedgerExpenseSource.FIXED
                    else LedgerExpenseSource.INSTALLMENT)
            }
            statements.forEach { put(it.transaction.id, it.source) }
            cardCash.forEach { put(it.id, LedgerExpenseSource.CARD) }
        }
        val diagnostics = if (includeDiagnostics) {
            val received = posted.filter { it.type == TransactionType.INCOME }.map {
                br.com.contasalfa.finance.InsightIncomeSource("entry:${it.id}", it.description.ifBlank { it.category },
                    it.amountCents, scheduled = false)
            }
            val scheduled = fixedCash.filter { (occurrence, _) -> occurrence.item.income }
                .groupBy { (occurrence, _) -> occurrence.item.id }.map { (id, items) ->
                    br.com.contasalfa.finance.InsightIncomeSource("fixed:$id", items.first().first.item.name,
                        items.sumOf { (_, entry) -> entry.amountCents }, scheduled = true)
                }
            val protection = if (today in period) {
                reservePlan?.let {
                    br.com.contasalfa.finance.InsightProtection(today, reserves.balance(it.id), it.effectiveEssentialCost(period))
                }
            } else {
                reserves.costConfirmationInPeriod(first, last)?.let {
                    br.com.contasalfa.finance.InsightProtection(LocalDate.ofEpochDay(it.dateEpochDay),
                        it.coverageBalanceCents, it.costCents)
                }
            }
            val previousProtection = protection?.let {
                reserves.costConfirmationInPeriod(Long.MIN_VALUE, first)?.let { previous ->
                    br.com.contasalfa.finance.InsightProtection(LocalDate.ofEpochDay(previous.dateEpochDay),
                        previous.coverageBalanceCents, previous.costCents)
                }
            }
            br.com.contasalfa.finance.insightDiagnosticDetails(budget(summary), received + scheduled, protection, previousProtection)
        } else null
        return MonthlyLedger(entries, pending, summary, statement.parts.map(ManualPart::entry), projection, overruns, sources, diagnostics)
    }
}
