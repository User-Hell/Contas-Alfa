package br.com.contasalfa.data

import androidx.room.withTransaction
import br.com.contasalfa.finance.MAX_AMOUNT_CENTS
import java.text.Normalizer
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class PlanningRepository(
    private val database: ContasAlfaDatabase,
    private val preferences: PreferencesRepository,
) {
    private val dao = database.planningDao()
    private val migrationLock = Mutex()
    @Volatile private var imported = false

    internal suspend fun importOnce() = migrationLock.withLock {
        if (imported) return@withLock
        preferences.importPlanning { limits, items, payments ->
            database.withTransaction {
                dao.importLimits(limits)
                dao.importFixed(items)
                dao.importPayments(payments)
            }
        }
        imported = true
    }

    fun limits(month: YearMonth) = flow {
        importOnce()
        emitAll(preferences.financialMonthStart.flatMapLatest { startDay ->
            database.invalidationTracker.createFlow("category_limits", "category_limit_rules", "transactions").map {
                database.withTransaction { resolvedCategoryLimits(dao, database.financeDao(), month, startDay) }
            }
        })
    }

    internal fun scheduledLimits(month: YearMonth) =
        database.invalidationTracker.createFlow("category_limits", "category_limit_rules").map {
            database.withTransaction {
                val period = month.plusMonths(1).toString()
                buildMap {
                    dao.limitRulesAt(period).forEach { rule ->
                        put(limitCategoryKey(rule.name), br.com.contasalfa.finance.ScheduledCategoryLimit(rule.cents, rule.carry))
                    }
                    dao.monthLimits(period).forEach { limit ->
                        put(limitCategoryKey(limit.name), br.com.contasalfa.finance.ScheduledCategoryLimit(limit.cents, false))
                    }
                }
            }
        }

    suspend fun copyLimitsFromPreviousMonth(month: YearMonth, categories: Set<String>): Int {
        if (categories.isEmpty()) return 0
        importOnce()
        val destination = month.toString()
        val startDay = preferences.financialMonthStart.first()
        val selected = categories.mapTo(hashSetOf(), ::limitCategoryKey)
        return database.withTransaction {
            val occupied = resolvedCategoryLimits(dao, database.financeDao(), month, startDay).mapTo(hashSetOf()) { limitCategoryKey(it.name) }
            val copies = dao.monthLimits(month.minusMonths(1).toString()).mapNotNull { limit ->
                val key = limitCategoryKey(limit.name)
                if (key in selected && occupied.add(key)) limit.copy(month = destination) else null
            }
            dao.importLimits(copies)
            copies.size
        }
    }

    fun categoryNames() = flow {
        importOnce()
        emitAll(dao.categoryNames().map { names -> names.distinctBy { it.lowercase() } })
    }

    fun commitments(month: YearMonth) = flow {
        importOnce()
        emitAll(preferences.financialMonthStart.flatMapLatest { day ->
            database.invalidationTracker.createFlow(*obligationTables).map {
                database.withTransaction { database.obligations().commitments(month, br.com.contasalfa.DemoEnvironment.today(), day) }
            }
        })
    }

    fun essentialFixedSources(month: YearMonth) = flow {
        importOnce()
        emitAll(database.invalidationTracker.createFlow(*obligationTables).map {
            database.withTransaction {
                val snapshot = database.obligations()
                val current = month.toString()
                snapshot.fixed.asSequence().filter { item ->
                    !item.income && item.firstInstallment == null && item.starts <= current &&
                        (item.endsBefore == null || item.endsBefore > current)
                }.mapNotNull { item ->
                    val interval = item.intervalMonths ?: 1
                    val upcoming = (0 until interval).asSequence().flatMap { offset ->
                        snapshot.occurrenceKeys(item, month.plusMonths(offset.toLong())).mapNotNull(snapshot::fixedAt)
                    }.firstOrNull { it.original > 0L }
                    upcoming?.let {
                        br.com.contasalfa.finance.EssentialFixedSource(item.id, item.name, it.original, interval,
                            intervalDays = item.intervalDays)
                    }?.takeIf { it.monthlyCents > 0L }
                }.sortedWith(compareBy({ it.name }, { it.id })).toList()
            }
        })
    }

    fun realizationHistory(year: Int) = flow {
        importOnce()
        emitAll(database.invalidationTracker.createFlow(*obligationTables).map {
            database.withTransaction {
                br.com.contasalfa.finance.fixedRealizations(database.obligations().fixedWithMovements(), year)
            }
        })
    }

    suspend fun saveLimits(month: YearMonth, changes: List<CategoryLimitChange>) {
        importOnce()
        val period = month.toString()
        database.withTransaction {
            changes.forEach { change ->
                val name = change.name.trim()
                require(!isUncategorized(name))
                val previous = change.previous
                val cents = change.cents
                if (change.recurring) {
                    require(previous == null || previous.equals(name, ignoreCase = true))
                    require(cents == null || cents in 1..MAX_AMOUNT_CENTS)
                    dao.deleteLimit(period, previous ?: name)
                    dao.deleteLimitRule(period, name)
                    dao.saveLimitRule(CategoryLimitRule(period, name, cents, change.icon.name,
                        change.carry && cents != null))
                } else if (cents == null) {
                    dao.deleteLimit(period, checkNotNull(previous))
                } else {
                    require(cents in 1..MAX_AMOUNT_CENTS)
                    require(previous?.equals(name, ignoreCase = true) == true || !dao.limitExists(period, name))
                    if (previous != null && previous != name) {
                        dao.deleteLimit(period, previous)
                        dao.renameTransactionCategory(previous, name, month.atDay(1).toEpochDay(),
                            month.plusMonths(1).atDay(1).toEpochDay())
                    }
                    dao.saveLimit(CategoryLimit(period, name, cents, change.icon.name))
                }
            }
        }
    }

    internal suspend fun registerLimit(month: YearMonth, change: CategoryLimitChange) {
        importOnce()
        database.withTransaction {
            val name = change.name
            val period = month.toString()
            require(change.previous == null && change.cents != null && !change.carry)
            require(!dao.limitExists(period, name))
            require(dao.limitRulesThrough(period).none { it.name.equals(name, true) }) {
                "Esta categoria já tem uma regra. Use o editor do limite existente."
            }
            saveLimits(month, listOf(change))
        }
    }

    internal suspend fun undoLimitRegistration(month: YearMonth, change: CategoryLimitChange) = database.withTransaction {
        val period = month.toString()
        if (change.recurring) {
            val expected = CategoryLimitRule(period, change.name, change.cents, change.icon.name, false)
            require(expected in dao.limitRulesAt(period))
            dao.deleteLimitRule(period, change.name)
        } else {
            val expected = CategoryLimit(period, change.name, checkNotNull(change.cents), change.icon.name)
            require(expected in dao.limitOverrides(period, period))
            dao.deleteLimit(period, change.name)
        }
    }

    suspend fun addFixed(month: YearMonth, name: String, cents: Long, income: Boolean) {
        addFixed(month, FixedDraft(name, cents, income, null, "", null, null, null))
    }

    suspend fun addFixed(month: YearMonth, draft: FixedDraft): String {
        importOnce()
        require(draft.name.isNotBlank() && draft.cents in 1..MAX_AMOUNT_CENTS)
        require(draft.dueDay == null || draft.dueDay in 1..31)
        require(draft.intervalMonths in br.com.contasalfa.finance.fixedMonthlyIntervals)
        require(draft.firstInstallment == null || draft.intervalMonths == 1)
        require(!draft.subscription || (!draft.income && draft.firstInstallment == null))
        val first = draft.firstInstallment
        val total = draft.totalInstallments
        require((first == null && total == null) || (first != null && total != null && first in 1..total && total <= 120))
        val firstDue = draft.firstDue
        require((draft.intervalDays == null) == (firstDue == null))
        require(draft.intervalDays == null || (draft.intervalDays in setOf(7, 14) && first == null &&
            draft.intervalMonths == 1 && draft.dueDay == null))
        val start = firstDue?.let(YearMonth::from) ?: draft.starts ?: month
        require(start.year in 1..9989 && (draft.starts == null || draft.starts == start))
        val note = draft.note?.trim()?.takeIf { it.isNotEmpty() }
        require(note == null || note.length <= 500)
        require(draft.colorRgb == null || draft.colorRgb in 0..0xffffff)
        val category = draft.category?.trim()?.takeIf { it.isNotEmpty() }
        require(category == null || category.length <= 80)
        val end = if (first != null && total != null) start.plusMonths((total - first + 1).toLong()) else null
        val id = UUID.randomUUID().toString()
        dao.addFixed(FixedItem(id, draft.name.trim(), draft.cents, draft.income,
            start.toString(), end?.toString(), draft.dueDay, draft.card.trim().ifEmpty { null },
            draft.method, first, total, category = category, intervalMonths = draft.intervalMonths.takeUnless { it == 1 },
            subscription = true.takeIf { draft.subscription }, intervalDays = draft.intervalDays,
            firstDueEpochDay = firstDue?.toEpochDay(), variableAmount = true.takeIf { draft.variableAmount }, note = note,
            symbol = draft.symbol?.name, colorRgb = draft.colorRgb))
        return id
    }

    internal suspend fun undoFixedRegistration(id: String) = database.withTransaction {
        val history = dao.paymentHistory()
        require(history.keys().none { it.id == id || decodeDatedFixedOccurrence(it.id)?.seriesId == id })
        require(dao.allFixedAmountRevisions().none { it.id == id })
        check(dao.removeFixedRegistration(id) == 1)
    }

    fun subscriptions(today: LocalDate) = flow {
        importOnce()
        emitAll(database.invalidationTracker.createFlow(*obligationTables).map {
            database.withTransaction { database.obligations().subscriptions(today) }
        })
    }

    suspend fun updateFixedAppearance(id: String, note: String, symbol: LimitIcon?, colorRgb: Int?) {
        val cleanNote = note.trim().takeIf { it.isNotEmpty() }
        require(cleanNote == null || cleanNote.length <= 500)
        require(colorRgb == null || colorRgb in 0..0xffffff)
        check(dao.updateFixedAppearance(id, cleanNote, symbol?.name, colorRgb) == 1)
    }

    suspend fun markSubscription(id: String, enabled: Boolean) = database.withTransaction {
        val item = requireNotNull(dao.findFixed(id))
        require(!item.income && item.firstInstallment == null)
        dao.setSubscription(id, true.takeIf { enabled })
    }

    suspend fun resumeSubscription(id: String, today: LocalDate) {
        importOnce()
        database.withTransaction {
            val item = requireNotNull(dao.findFixed(id))
            val cutoff = requireNotNull(item.endsBefore)
            require(item.subscription == true && !item.income && item.firstInstallment == null)
            val civil = YearMonth.from(today)
            val snapshot = database.obligations()
            val months = generateSequence(YearMonth.parse(cutoff)) { it.plusMonths(1) }.takeWhile { it <= civil }
            months.flatMap { month ->
                if (item.intervalDays != null) {
                    snapshot.occurrenceKeys(item, month).filter { checkNotNull(decodeDatedFixedOccurrence(it.id)).due < today }
                } else {
                    val due = br.com.contasalfa.finance.obligationDueDate(month, item.dueDay)
                    val scheduled = br.com.contasalfa.finance.isScheduledFixedMonth(YearMonth.parse(item.starts), month, item.intervalMonths ?: 1)
                    if (scheduled && (month < civil || (due != null && due < today))) sequenceOf(ObligationKey(month, id))
                    else emptySequence()
                }
            }.filter { snapshot.history.marker(it) == null && snapshot.history.rows(it).isEmpty() }.forEach { key ->
                dao.savePayment(MonthlyPayment(key.period, key.id, paid = false, overrideCents = 0))
            }
            dao.restoreFixed(id, cutoff, null)
        }
    }

    suspend fun setPaid(month: YearMonth, id: String, paid: Boolean) {
        importOnce()
        saveMonthlyPayment(database, month, id, paid)
    }

    suspend fun recordPayment(
        month: YearMonth, id: String, cents: Long, settled: Boolean, date: LocalDate, note: String? = null,
    ) {
        importOnce()
        database.withTransaction {
            val snapshot = database.obligations()
            val key = ObligationKey(month, id)
            val fixed = snapshot.fixedAt(key)
            if (fixed != null) {
                require(fixed.item.variableAmount != true || cents > 0L)
                dao.recordMovement(key, snapshot.history, fixed.settlement, fixed.amount, fixed.original,
                    cents, settled, date, note)
            } else {
                val statement = snapshot.statement(month)
                val part = statement.parts.firstOrNull { it.key == key } ?: error("Obrigação indisponível.")
                require(statement.settlement.movements.isEmpty()) {
                    "Reabra a fatura antes de alterar uma parcela incluída."
                }
                dao.recordMovement(key, snapshot.history, part.settlement, part.amount, part.amount,
                    cents, settled, date)
            }
        }
    }

    suspend fun revertPayment(month: YearMonth, id: String, date: LocalDate) {
        importOnce()
        database.withTransaction {
            val snapshot = database.obligations()
            val key = ObligationKey(month, id)
            require(snapshot.fixedAt(key) != null || snapshot.statement(month).parts.any { it.key == key })
            val statement = snapshot.statement(month)
            require(statement.parts.none { it.key == key } || statement.settlement.movements.isEmpty()) {
                "Reabra a fatura antes de estornar uma parcela incluída."
            }
            dao.revertMovement(key, date)
        }
    }

    suspend fun editAmount(month: YearMonth, id: String, cents: Long) {
        require(cents in 1..MAX_AMOUNT_CENTS)
        importOnce()
        database.withTransaction {
            val key = ObligationKey(month, id)
            val snapshot = database.obligations()
            val fixed = snapshot.fixedAt(key) ?: error("Obrigação indisponível.")
            require(!fixed.settlement.settled && cents > fixed.settlement.paidCents) {
                "Estorne o pagamento antes de reduzir o valor para menos do que já foi pago."
            }
            val marker = snapshot.history.marker(key) ?: MonthlyPayment(key.period, id, false)
            dao.savePayment(marker.copy(overrideCents = cents, originalCents = fixed.original))
        }
    }

    fun fixedRateHistory(id: String) = flow {
        importOnce()
        emitAll(database.invalidationTracker.createFlow(*obligationTables).map {
            database.withTransaction { database.obligations().fixedRateHistory(id, br.com.contasalfa.DemoEnvironment.today()) }
        })
    }

    suspend fun reviseFutureAmount(month: YearMonth, id: String, cents: Long, today: LocalDate = br.com.contasalfa.DemoEnvironment.today()) {
        val startDay = preferences.financialMonthStart.first()
        val current = br.com.contasalfa.finance.financialCompetence(today, startDay)
        require(cents in 1..MAX_AMOUNT_CENTS && month > current) {
            "Escolha uma competência posterior à atual."
        }
        importOnce()
        database.withTransaction {
            val item = dao.findFixed(id) ?: error("Fixo indisponível.")
            val period = month.toString()
            require(item.firstInstallment == null && item.starts <= period &&
                (item.endsBefore == null || period < item.endsBefore))
            val effective = if (item.intervalDays == null) null
                else br.com.contasalfa.finance.FinancialMonth(month, startDay).start.toEpochDay()
            require(effective == null || effective >= checkNotNull(item.firstDueEpochDay))
            dao.saveFixedAmountRevision(FixedAmountRevision(id, period, cents, effective))
        }
    }

    suspend fun cancelOccurrence(month: YearMonth, id: String) {
        importOnce()
        database.withTransaction {
            val key = ObligationKey(month, id)
            val snapshot = database.obligations()
            val fixed = snapshot.fixedAt(key) ?: return@withTransaction
            require(fixed.settlement.movements.isEmpty()) { "Estorne os pagamentos antes de excluir a obrigação." }
            val marker = snapshot.history.marker(key) ?: MonthlyPayment(key.period, id, false)
            dao.savePayment(marker.copy(overrideCents = 0, originalCents = fixed.original))
        }
    }

    suspend fun endFixed(month: YearMonth, id: String): (suspend () -> Unit)? {
        importOnce()
        return database.withTransaction {
            val current = dao.findFixed(id) ?: return@withTransaction null
            if (dao.endFixed(month.toString(), id) == 0) return@withTransaction null
            suspend { dao.restoreFixed(id, month.toString(), current.endsBefore) }
        }
    }
}

internal suspend fun saveMonthlyPayment(
    database: ContasAlfaDatabase, month: YearMonth, id: String, paid: Boolean, date: LocalDate = br.com.contasalfa.DemoEnvironment.today(),
) {
    database.withTransaction {
        val dao = database.planningDao()
        val snapshot = database.obligations()
        val key = ObligationKey(month, id)
        val fixed = snapshot.fixedAt(key)
        val bill = snapshot.statement(month)
        val part = bill.parts.firstOrNull { it.key == key }
        val settlement: RecordedSettlement
        val total: Long
        val original: Long
        when {
            id == "statement" -> {
                if (paid && bill.settled) return@withTransaction
                settlement = bill.settlement
                total = bill.base
                original = bill.planned
            }
            fixed != null -> {
                require(!paid || fixed.item.variableAmount != true) { "Informe o valor efetivo em Gerenciar." }
                settlement = fixed.settlement
                total = fixed.amount
                original = fixed.original
            }
            part != null -> {
                require(bill.settlement.movements.isEmpty()) { "Reabra a fatura antes de alterar uma parcela incluída." }
                settlement = part.settlement
                total = part.amount
                original = part.amount
            }
            else -> return@withTransaction
        }
        if (!paid) {
            dao.revertMovement(key)
        } else if (!settlement.settled) {
            val paidToday = settlement.movements.firstOrNull { it.date == date }?.cents ?: 0L
            dao.recordMovement(key, snapshot.history, settlement, total, original,
                settlement.balance(total) + paidToday, true, date)
        }
    }
}

internal fun limitCategoryKey(name: String): String =
    Normalizer.normalize(name.trim(), Normalizer.Form.NFC).lowercase()
