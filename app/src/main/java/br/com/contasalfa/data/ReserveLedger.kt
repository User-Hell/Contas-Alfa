package br.com.contasalfa.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.withTransaction
import br.com.contasalfa.finance.FinancialMonth
import br.com.contasalfa.finance.EssentialCost
import br.com.contasalfa.finance.activeIn
import br.com.contasalfa.finance.essentialMonthlyTotal
import br.com.contasalfa.finance.financialCompetence
import br.com.contasalfa.finance.GoalPriority
import br.com.contasalfa.finance.GoalStatus
import br.com.contasalfa.finance.MAX_AMOUNT_CENTS
import br.com.contasalfa.finance.MonthlyBudget
import br.com.contasalfa.finance.reserveReferenceAfterWithdrawal
import br.com.contasalfa.finance.ReserveReplenishment
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.map

internal const val EMERGENCY_RESERVE_ID = "emergency-reserve"

@Entity(tableName = "reserve_accounts")
internal data class ReserveAccount(
    @PrimaryKey val id: String,
    val name: String,
    val targetCents: Long,
    val monthlyCents: Long,
    val priority: String,
    val status: String,
    val referenceCents: Long?,
    val essentialMonthlyCents: Long? = null,
    val temporaryMonthlyCents: Long? = null,
    val desiredMonth: String? = null,
    val essentialCosts: String? = null,
)

@Entity(
    tableName = "reserve_movements",
    primaryKeys = ["operationId", "accountId"],
    foreignKeys = [ForeignKey(entity = ReserveAccount::class, parentColumns = ["id"], childColumns = ["accountId"])],
    indices = [Index("accountId"), Index("epochDay")],
)
internal data class ReserveMovement(val operationId: String, val accountId: String, val epochDay: Long, val cents: Long)

@Entity(tableName = "reserve_cost_history")
internal data class ReserveCostConfirmation(
    @PrimaryKey val id: String,
    val dateEpochDay: Long,
    val costCents: Long,
    val coverageBalanceCents: Long,
)

internal fun ReserveAccount.effectiveEssentialCost(period: FinancialMonth): Long? =
    essentialCosts?.let { essentialMonthlyTotal(decodeEssentialCosts(it).activeIn(period)).takeIf { total -> total > 0 } }
        ?: essentialMonthlyCents.takeIf { essentialCosts == null }

internal data class StoredReserveBalance(val accountId: String, val savedCents: Long)

internal data class ReserveAccountBalance(val account: ReserveAccount, val savedCents: Long)

@Dao
internal interface ReserveLedgerDao {
    @androidx.room.Query("SELECT * FROM goal_photos WHERE goalId = :id")
    fun observePhoto(id: String): kotlinx.coroutines.flow.Flow<GoalPhoto?>

    @androidx.room.Query("SELECT COUNT(*) FROM goal_photos WHERE goalId != :id")
    suspend fun countOtherPhotos(id: String): Int

    @androidx.room.Query("DELETE FROM goal_photos WHERE goalId = :id")
    suspend fun deletePhoto(id: String)

    @androidx.room.Upsert suspend fun savePhoto(photo: GoalPhoto)

    @Query("SELECT * FROM reserve_accounts ORDER BY name, id")
    suspend fun accounts(): List<ReserveAccount>

    @Query("SELECT * FROM reserve_movements ORDER BY epochDay DESC, operationId, accountId")
    fun movements(): kotlinx.coroutines.flow.Flow<List<ReserveMovement>>

    @Query("SELECT accountId, SUM(cents) AS savedCents FROM reserve_movements GROUP BY accountId")
    suspend fun balances(): List<StoredReserveBalance>

    @Query("SELECT * FROM reserve_accounts WHERE id = :id")
    suspend fun account(id: String): ReserveAccount?

    @Query("SELECT COALESCE(SUM(cents), 0) FROM reserve_movements WHERE accountId = :id")
    suspend fun balance(id: String): Long

    @Query("SELECT COALESCE(SUM(cents), 0) FROM reserve_movements WHERE epochDay >= :start AND epochDay < :end")
    suspend fun netMovement(start: Long, end: Long): Long

    @Query("SELECT COALESCE(SUM(cents), 0) FROM reserve_movements WHERE accountId = :accountId AND epochDay >= :start AND epochDay < :end")
    suspend fun netAccountMovement(accountId: String, start: Long, end: Long): Long

    @Query("SELECT * FROM reserve_movements WHERE operationId = :id ORDER BY accountId")
    suspend fun operation(id: String): List<ReserveMovement>

    @Query("SELECT operationId FROM reserve_movements WHERE accountId = :id ORDER BY rowid DESC LIMIT 1")
    suspend fun latestOperation(id: String): String?

    @Query("DELETE FROM reserve_movements WHERE operationId = :id")
    suspend fun removeOperation(id: String): Int

    @Query("DELETE FROM reserve_accounts WHERE id = :id AND NOT EXISTS (SELECT 1 FROM reserve_movements WHERE accountId = :id) AND NOT EXISTS (SELECT 1 FROM shopping_product_goals WHERE goalId = :id) AND NOT EXISTS (SELECT 1 FROM goal_photos WHERE goalId = :id)")
    suspend fun removeUnusedGoal(id: String): Int

    @Query("SELECT * FROM reserve_cost_history ORDER BY dateEpochDay DESC, id DESC")
    fun costHistory(): kotlinx.coroutines.flow.Flow<List<ReserveCostConfirmation>>

    @Query("SELECT * FROM reserve_cost_history WHERE dateEpochDay >= :start AND dateEpochDay < :end ORDER BY dateEpochDay DESC, rowid DESC LIMIT 1")
    suspend fun costConfirmationInPeriod(start: Long, end: Long): ReserveCostConfirmation?

    @Insert
    suspend fun saveCostConfirmation(confirmation: ReserveCostConfirmation)

    @Upsert
    suspend fun save(account: ReserveAccount)

    @Insert
    suspend fun insert(movements: List<ReserveMovement>)
}

internal class ReserveLedgerRepository(
    private val database: ContasAlfaDatabase,
    private val finance: FinanceRepository,
    private val financialMonthStart: suspend () -> Int = { 1 },
) {
    private val dao = database.reserveLedgerDao()

    suspend fun saveEssentialCosts(costs: List<EssentialCost>, today: LocalDate = br.com.contasalfa.DemoEnvironment.today()) {
        val start = financialMonthStart()
        val period = FinancialMonth(financialCompetence(today, start), start)
        database.withTransaction {
            val account = requireNotNull(dao.account(EMERGENCY_RESERVE_ID))
            val total = essentialMonthlyTotal(costs)
            val encoded = encodeEssentialCosts(costs)
            if (account.essentialCosts == encoded) return@withTransaction
            dao.save(account.copy(essentialMonthlyCents = total.takeIf { it > 0 }, essentialCosts = encoded))
            val balance = dao.netAccountMovement(account.id, Long.MIN_VALUE, today.plusDays(1).toEpochDay())
            confirmCost(today, essentialMonthlyTotal(costs.activeIn(period)), balance)
        }
    }

    private suspend fun confirmCost(today: LocalDate, cents: Long, saved: Long) {
        dao.saveCostConfirmation(ReserveCostConfirmation(java.util.UUID.randomUUID().toString(), today.toEpochDay(), cents, saved))
    }

    fun observeGoalPhoto(id: String) = dao.observePhoto(id)

    suspend fun setGoalPhoto(id: String, jpeg: String?) = database.withTransaction {
        require(id != EMERGENCY_RESERVE_ID)
        if (jpeg == null) dao.deletePhoto(id)
        else {
            validateProductPhoto(jpeg)
            require(dao.countOtherPhotos(id) < PHOTO_COUNT_LIMIT)
            dao.savePhoto(GoalPhoto(id, jpeg))
        }
    }

    val state = database.invalidationTracker.createFlow("reserve_accounts", "reserve_movements").map {
        database.withTransaction {
            val balances = dao.balances().associate { it.accountId to it.savedCents }
            dao.accounts().map { ReserveAccountBalance(it, balances[it.id] ?: 0L) }
        }
    }
    val history = dao.movements()
    val costHistory = dao.costHistory()

    suspend fun save(account: ReserveAccount) = database.withTransaction {
        require(account.id.isNotBlank() && account.name.isNotBlank())
        require(account.targetCents in 1..MAX_AMOUNT_CENTS && account.monthlyCents in 0..MAX_AMOUNT_CENTS)
        GoalPriority.valueOf(account.priority)
        val status = GoalStatus.valueOf(account.status)
        val saved = dao.balance(account.id)
        require(status != GoalStatus.ARCHIVED || saved == 0L) { "Retire o saldo antes de arquivar." }
        require(status != GoalStatus.COMPLETED || saved >= account.targetCents)
        require(account.id != EMERGENCY_RESERVE_ID || status == GoalStatus.ACTIVE)
        require(account.essentialMonthlyCents == null || account.id == EMERGENCY_RESERVE_ID &&
            account.essentialMonthlyCents in 1..MAX_AMOUNT_CENTS)
        require(account.temporaryMonthlyCents == null || account.id == EMERGENCY_RESERVE_ID &&
            account.temporaryMonthlyCents in 0..MAX_AMOUNT_CENTS)
        val existing = dao.account(account.id)
        val reference = existing?.referenceCents
        require(account.temporaryMonthlyCents == null || reference != null)
        account.desiredMonth?.let {
            require(account.id != EMERGENCY_RESERVE_ID && br.com.contasalfa.finance.isDesiredMonth(it))
        }
        dao.save(account.copy(referenceCents = reference, essentialCosts = existing?.essentialCosts,
            essentialMonthlyCents = if (existing?.essentialCosts != null) existing.essentialMonthlyCents else account.essentialMonthlyCents))
        if (account.id == EMERGENCY_RESERVE_ID && existing?.essentialCosts == null &&
            account.essentialMonthlyCents != existing?.essentialMonthlyCents) {
            confirmCost(br.com.contasalfa.DemoEnvironment.today(), account.essentialMonthlyCents ?: 0L, saved)
        }
    }

    internal suspend fun undoGoalRegistration(id: String) {
        require(id != EMERGENCY_RESERVE_ID)
        check(dao.removeUnusedGoal(id) == 1)
    }

    internal suspend fun registerMovement(operationId: String, date: LocalDate, id: String, cents: Long): List<Long?> =
        database.withTransaction {
            val previous = checkNotNull(dao.account(id))
            move(operationId, date, mapOf(id to cents))
            val after = checkNotNull(dao.account(id))
            listOf(previous.referenceCents, previous.temporaryMonthlyCents, after.referenceCents, after.temporaryMonthlyCents)
        }

    internal suspend fun undoMovementRegistration(operationId: String, id: String, state: List<Long?>) =
        database.withTransaction {
            require(state.size == 4 && dao.latestOperation(id) == operationId)
            val movement = dao.operation(operationId).single()
            val account = checkNotNull(dao.account(id))
            require(movement.accountId == id && account.referenceCents == state[2] && account.temporaryMonthlyCents == state[3])
            check(dao.removeOperation(operationId) == 1)
            if (id == EMERGENCY_RESERVE_ID) {
                dao.save(account.copy(referenceCents = state[0], temporaryMonthlyCents = state[1]))
            }
        }

    suspend fun saveContributionPlan(id: String, monthly: Long, desiredMonth: String?) = database.withTransaction {
        val account = requireNotNull(dao.account(id))
        require(account.status != GoalStatus.ARCHIVED.name)
        save(account.copy(monthlyCents = monthly, desiredMonth = desiredMonth))
    }

    suspend fun setEmergencyTarget(cents: Long, monthly: Long? = null) = database.withTransaction {
        val account = requireNotNull(dao.account(EMERGENCY_RESERVE_ID))
        save(account.copy(targetCents = cents, monthlyCents = monthly ?: account.monthlyCents))
    }

    suspend fun setTemporaryContribution(cents: Long?) = database.withTransaction {
        val account = requireNotNull(dao.account(EMERGENCY_RESERVE_ID))
        require(account.referenceCents != null) { "A reserva não está em recomposição." }
        save(account.copy(temporaryMonthlyCents = cents))
    }

    suspend fun configureRecovery(expected: ReserveAccount, temporary: Long?, fullTarget: Boolean, end: Boolean) =
        database.withTransaction {
            val account = requireNotNull(dao.account(EMERGENCY_RESERVE_ID))
            require(account == expected && account.referenceCents != null) {
                "A reserva mudou. Reabra o plano para conferir os valores."
            }
            require(end || temporary == null || temporary in 0L..MAX_AMOUNT_CENTS)
            val target = if (fullTarget) account.targetCents else checkNotNull(account.referenceCents)
            val remaining = !end && dao.balance(account.id) < target
            dao.save(account.copy(referenceCents = target.takeIf { remaining },
                temporaryMonthlyCents = temporary.takeIf { remaining }))
        }

    suspend fun changeGoalStatus(id: String, expected: GoalStatus, target: GoalStatus) = database.withTransaction {
        require(id != EMERGENCY_RESERVE_ID)
        val account = requireNotNull(dao.account(id))
        require(account.status == expected.name) { "A situação da meta mudou." }
        save(account.copy(status = target.name))
    }

    suspend fun move(operationId: String, date: LocalDate, amounts: Map<String, Long>) = database.withTransaction {
        require(operationId.isNotBlank() && amounts.isNotEmpty())
        require(amounts.values.all { it in -MAX_AMOUNT_CENTS..MAX_AMOUNT_CENTS && it != 0L })
        require(amounts.values.all { it > 0 } || amounts.size == 1) { "Uma retirada deve ter uma única origem." }
        val requested = amounts.toSortedMap().map { (id, cents) -> ReserveMovement(operationId, id, date.toEpochDay(), cents) }
        val existing = dao.operation(operationId)
        if (existing.isNotEmpty()) {
            require(existing == requested) { "Esta operação já foi registrada com outros valores." }
            return@withTransaction
        }

        require(date == br.com.contasalfa.DemoEnvironment.today()) { "Só é possível registrar o movimento na data atual." }
        val total = amounts.values.fold(0L, Math::addExact)
        if (total > 0) require(total <= freeReserveCash(finance.budgetForReserveMovement(date, financialMonthStart()))) {
            "Saldo livre insuficiente para este aporte."
        }
        for ((id, cents) in amounts) {
            val account = requireNotNull(dao.account(id)) { "Objetivo indisponível." }
            require(account.status != GoalStatus.ARCHIVED.name) { "Objetivo arquivado." }
            val before = dao.balance(id)
            val after = Math.addExact(before, cents)
            require(after in 0..MAX_AMOUNT_CENTS) { "Valor acima do saldo ou do limite permitido." }
            if (cents > 0 && id != EMERGENCY_RESERVE_ID) {
                require(after <= account.targetCents && account.status != GoalStatus.COMPLETED.name) {
                    "O aporte ultrapassa o valor restante da meta."
                }
            }
            if (id == EMERGENCY_RESERVE_ID) {
                val previous = account.referenceCents?.let(::ReserveReplenishment)
                val reference = if (cents < 0) reserveReferenceAfterWithdrawal(before, previous) else previous
                val active = reference?.takeIf { it.deficitCents(after) > 0 }
                dao.save(account.copy(referenceCents = active?.referenceCents,
                    temporaryMonthlyCents = account.temporaryMonthlyCents.takeIf { active != null }))
            }
        }
        dao.insert(requested)
    }
}

internal fun freeReserveCash(budget: MonthlyBudget): Long =
    (budget.realBalanceCents - budget.committedCents - budget.reservedCents - budget.netReserveMovementCents)
        .coerceAtLeast(0)
