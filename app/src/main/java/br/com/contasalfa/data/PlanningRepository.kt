package br.com.contasalfa.data

import androidx.room.withTransaction
import br.com.contasalfa.finance.MAX_AMOUNT_CENTS
import java.text.Normalizer
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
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

    fun limits(month: YearMonth) = flow { importOnce(); emitAll(dao.limits(month.toString())) }

    suspend fun copyLimitsFromPreviousMonth(month: YearMonth, categories: Set<String>): Int {
        if (categories.isEmpty()) return 0
        importOnce()
        val destination = month.toString()
        val selected = categories.mapTo(hashSetOf(), ::limitCategoryKey)
        return database.withTransaction {
            val occupied = dao.monthLimits(destination).mapTo(hashSetOf()) { limitCategoryKey(it.name) }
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
        val start = month.atDay(1).toEpochDay()
        val end = month.plusMonths(1).atDay(1).toEpochDay()
        emitAll(combine(dao.fixed(month.toString()), dao.paid(month.toString()), dao.installments(start, end)) {
                items, payments, installments ->
            val settled = payments.mapTo(hashSetOf()) { it.id }
            items.map {
                val starts = YearMonth.parse(it.starts)
                val details = buildList {
                    it.firstInstallment?.let { first ->
                        add("Parcela ${first + ChronoUnit.MONTHS.between(starts, month)}/${it.totalInstallments}")
                    }
                    it.dueDay?.let { day -> add("Dia ${day.coerceAtMost(month.lengthOfMonth())}") }
                    it.method?.let(::add)
                    it.card?.let(::add)
                }.joinToString(" · ")
                FixedCommitment(it.id, it.name, it.cents, it.income, starts, it.id in settled, details = details, dueDay = it.dueDay)
            } + installments.map {
                val id = "credit:${it.creditGroup}:${it.number}"
                val name = it.description.ifBlank { it.category.takeUnless(::isUncategorized) ?: "Compra no cartão" }
                FixedCommitment(id, name, it.amountCents, false, month, id in settled, "${it.number}/${it.count}")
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
                if (cents == null) {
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

    suspend fun addFixed(month: YearMonth, name: String, cents: Long, income: Boolean) {
        addFixed(month, FixedDraft(name, cents, income, null, "", null, null, null))
    }

    suspend fun addFixed(month: YearMonth, draft: FixedDraft): String {
        importOnce()
        require(draft.name.isNotBlank() && draft.cents in 1..MAX_AMOUNT_CENTS)
        require(draft.dueDay == null || draft.dueDay in 1..31)
        val first = draft.firstInstallment
        val total = draft.totalInstallments
        require((first == null && total == null) || (first != null && total != null && first in 1..total && total <= 120))
        val end = if (first != null && total != null) month.plusMonths((total - first + 1).toLong()) else null
        val id = UUID.randomUUID().toString()
        dao.addFixed(FixedItem(id, draft.name.trim(), draft.cents, draft.income,
            month.toString(), end?.toString(), draft.dueDay, draft.card.trim().ifEmpty { null },
            draft.method, first, total))
        return id
    }

    suspend fun setPaid(month: YearMonth, id: String, paid: Boolean) {
        importOnce()
        saveMonthlyPayment(database, month, id, paid)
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

internal suspend fun saveMonthlyPayment(database: ContasAlfaDatabase, month: YearMonth, id: String, paid: Boolean) {
    database.withTransaction {
        val dao = database.planningDao()
        val period = month.toString()
        if (dao.findPayment(period, id)?.paid == paid) return@withTransaction
        val date = if (paid) {
            LocalDate.now().coerceIn(month.atDay(1), month.atEndOfMonth()).toEpochDay()
        } else null
        dao.savePayment(MonthlyPayment(period, id, paid, date))
    }
}

internal fun limitCategoryKey(name: String): String =
    Normalizer.normalize(name.trim(), Normalizer.Form.NFC).lowercase()
