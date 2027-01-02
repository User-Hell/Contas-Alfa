package br.com.contasalfa.data

import androidx.room.*
import androidx.room.withTransaction
import br.com.contasalfa.finance.requireInvoicesEditable
import br.com.contasalfa.finance.PurchasePayment
import br.com.contasalfa.finance.CheckoutProduct
import br.com.contasalfa.finance.GoalStatus
import br.com.contasalfa.finance.creditExposure
import br.com.contasalfa.finance.goalFundingCaps
import br.com.contasalfa.finance.quoteCombinedCheckout
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import org.json.JSONArray

internal fun CardSnapshot.checkoutLimitError(exposureByCard: Map<String, Long>): String? {
    for (card in cards) {
        val total = exposureByCard[card.id] ?: continue
        val available = creditExposure(card).availableCents ?: continue
        if (total > available) return "Limite disponível insuficiente no cartão ${card.name}."
    }
    return null
}

enum class ListKind(val label: String) { SHOPPING("Compras"), WISH("Desejos") }
enum class ListPriority(val label: String) { LOW("Baixa"), MEDIUM("Média"), HIGH("Alta") }
enum class ListStatus(val label: String) { OPEN("A comprar"), CART("No carrinho"), BOUGHT("Comprado") }

@Entity(tableName = "shopping_items")
data class ShoppingItem(
    val name: String,
    // Kept to read items created before the lists were unified.
    val kind: ListKind,
    val price: Long?,
    val category: String,
    val priority: ListPriority,
    val platform: String,
    val link: String,
    val notes: String,
    val status: ListStatus = ListStatus.OPEN,
    val expenseId: Long? = null,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
)

@Dao
internal interface ShoppingDao {
    @Query("""
        SELECT s.id, s.name, s.kind, s.price, s.category, s.priority, s.platform, s.link,
            s.notes, s.status, t.id AS expenseId
        FROM shopping_items s
        LEFT JOIN transactions t ON t.id = s.expenseId AND t.type = 'EXPENSE'
        ORDER BY s.id DESC
    """)
    fun observe(): kotlinx.coroutines.flow.Flow<List<ShoppingItem>>

    @Query("SELECT DISTINCT expenseId FROM shopping_items WHERE expenseId IS NOT NULL")
    suspend fun linkedExpenses(): List<Long>

    @Query("SELECT * FROM shopping_items WHERE id = :id")
    suspend fun find(id: Long): ShoppingItem?

    @Query("""
        UPDATE shopping_items SET expenseId = NULL WHERE expenseId IN (
            SELECT id FROM transactions WHERE id = :id OR creditGroup = :groupId
        )
    """)
    suspend fun unlinkExpense(id: Long, groupId: String?)

    @Insert
    suspend fun insert(item: ShoppingItem): Long

    @Update
    suspend fun update(item: ShoppingItem)

    @Delete
    suspend fun delete(item: ShoppingItem)
}

class ShoppingRepository internal constructor(private val database: ContasAlfaDatabase) {
    private val dao = database.shoppingDao()
    val items = dao.observe()

    internal fun checkoutProductIds() = database.checkoutDao().observeProductIds()

    internal val collections = database.shoppingCollectionDao().observe()
    internal val collectionProducts = database.shoppingCollectionDao().observeProducts()

    internal suspend fun saveCollection(id: String?, name: String, icon: String? = null, tint: Int? = null) {
        require(name.isNotBlank() && name.trim().length <= 80)
        require(icon == null || icon in collectionIcons)
        require(tint == null || tint in collectionTints || tint in collectionSwatches || (0..360).any { collectionHue(it) == tint })
        database.shoppingCollectionDao().save(ShoppingCollection(id ?: UUID.randomUUID().toString(), name.trim(), icon, tint))
    }

    internal suspend fun deleteCollection(collection: ShoppingCollection) = database.shoppingCollectionDao().delete(collection)

    internal suspend fun setCollectionProduct(collectionId: String, productId: Long, included: Boolean) {
        val link = CollectionProduct(collectionId, productId)
        val dao = database.shoppingCollectionDao()
        if (included) dao.link(link) else dao.unlink(link)
    }

    internal fun observeProductPhoto(id: Long) = database.shoppingCollectionDao().observePhoto(id)

    internal suspend fun setProductPhoto(id: Long, jpeg: String?) = database.withTransaction {
        val dao = database.shoppingCollectionDao()
        if (jpeg == null) dao.deletePhoto(id)
        else {
            validateProductPhoto(jpeg)
            require(dao.countOtherPhotos(id) < PHOTO_COUNT_LIMIT) { "Limite de fotos atingido." }
            dao.savePhoto(ProductPhoto(id, jpeg))
        }
    }

    internal fun observeProductGoal(productId: Long) = database.shoppingCollectionDao().observeGoal(productId)

    internal suspend fun setProductGoal(productId: Long, goalId: String?) = database.withTransaction {
        val links = database.shoppingCollectionDao()
        if (goalId == null) links.clearGoal(productId)
        else {
            require(goalId != EMERGENCY_RESERVE_ID)
            val goal = requireNotNull(database.reserveLedgerDao().account(goalId))
            require(goal.status != GoalStatus.ARCHIVED.name)
            links.saveGoal(ShoppingProductGoal(productId, goalId))
        }
    }

    internal fun observeAcquisitions() = database.checkoutDao().observeRecords()

    internal fun observeCheckoutCosts() = observeAcquisitions().map { records ->
        buildMap {
            records.forEach { record ->
                runCatching { record.productEffectiveCosts() }.getOrNull()?.let { putAll(it) }
            }
        }
    }.flowOn(kotlinx.coroutines.Dispatchers.Default)

    internal suspend fun checkoutDraft(key: String) = database.checkoutDao().draft(key)

    internal suspend fun saveCheckoutDraft(draft: CheckoutDraft) = database.withTransaction {
        val checkout = database.checkoutDao()
        if (checkout.record(draft.operationId) == null) checkout.saveDraft(draft)
    }

    internal fun observeCheckoutGoalLinks() = database.shoppingCollectionDao().observeGoals()
        .map { links -> links.associate { it.productId to it.goalId } }

    internal fun checkoutCards() = CardRepository(database).state
    internal fun checkoutGoals() = database.invalidationTracker.createFlow("reserve_accounts", "reserve_movements").map {
        database.withTransaction {
            val reserves = database.reserveLedgerDao()
            val balances = reserves.balances().associate { it.accountId to it.savedCents }
            reserves.accounts().filter { it.id != EMERGENCY_RESERVE_ID && it.status == GoalStatus.ACTIVE.name }
                .mapNotNull { account -> balances[account.id]?.takeIf { it > 0 }?.let { ReserveAccountBalance(account, it) } }
        }
    }

    internal suspend fun confirmCheckout(command: CheckoutConfirmation): CheckoutRecord = database.withTransaction {
        require(command.id.isNotBlank())
        require(command.cashMethod == null || command.cashCents > 0L)
        val checkout = database.checkoutDao()
        val request = checkoutRequest(command)
        checkout.record(command.id)?.let {
            require(it.request == request) { "A aquisição já foi confirmada com outros valores." }
            return@withTransaction it
        }
        val today = br.com.contasalfa.DemoEnvironment.today()
        require(command.date <= today)
        require(command.recordFinances || command.goalCents.isEmpty())
        require(command.goalCents.isEmpty() || command.date == today)
        val finance = database.financeDao()
        val products = command.products.keys.sorted().map { id ->
            val item = checkNotNull(dao.find(id)) { "Produto removido." }
            check(checkout.acquisitionOf(id) == null && item.expenseId?.let { finance.findTransaction(it) } == null &&
                !database.purchaseSimulationDao().hasConverted(id)) { "Este produto já tem uma compra registrada." }
            item
        }
        val cards = database.cardsDao()
        val bankCards = command.cards.map { it.cardId }.distinct().associateWith { id ->
            checkNotNull(cards.card(id)) { "Cartão removido." }
        }
        val cardState = database.cardSnapshot()
        val quote = quoteCombinedCheckout(
            command.products.map { (id, cents) -> CheckoutProduct(id.toString(), cents) },
            command.freightCents, command.discountCents, command.cashCents,
            command.cards.map { it.copy(closingDay = bankCards.getValue(it.cardId).closeDay) }, command.date,
        ) { component ->
            cardState.purchaseStart(bankCards.getValue(component.cardId), command.date, today)
        }
        if (command.recordFinances && bankCards.values.any { it.limitCents != null }) {
            val limitError = cardState.checkoutLimitError(quote.exposureByCard)
            require(limitError == null) { checkNotNull(limitError) }
        }
        val description = products.joinToString(", ") { it.name }
        val category = products.map { it.category }.distinct().singleOrNull()?.ifBlank { "Compras" } ?: "Compras"
        val componentIds = mutableMapOf<String, String>()
        var expenseId: Long? = null
        if (command.recordFinances) {
            val reserves = database.reserveLedgerDao()
            require(command.goalCents.values.all { it > 0 })
            require(command.goalCents.values.fold(0L, Math::addExact) <= quote.cashCents)
            val caps = if (command.goalCents.isEmpty()) emptyMap() else quote.goalFundingCaps(
                database.shoppingCollectionDao().goalsForProducts(products.map { it.id })
                    .associate { it.productId to it.goalId },
            )
            val withdrawals = command.goalCents.toSortedMap().map { (id, cents) ->
                require(cents <= caps.getOrDefault(id, 0L)) {
                    "A retirada excede o custo dos produtos vinculados à meta."
                }
                val account = requireNotNull(reserves.account(id))
                require(id != EMERGENCY_RESERVE_ID && account.status == GoalStatus.ACTIVE.name && cents <= reserves.balance(id)) {
                    "Saldo ou meta indisponível para esta compra."
                }
                ReserveMovement("checkout:${command.id}", id, today.toEpochDay(), -cents)
            }
            if (withdrawals.isNotEmpty()) reserves.insert(withdrawals)
            if (quote.cashCents > 0) {
                expenseId = finance.insertTransaction(TransactionEntity(
                    quote.cashCents, description, TransactionType.EXPENSE, command.date.toEpochDay(), category,
                ))
            }
            val cardRepository = CardRepository(database)
            quote.cards.forEach { payment ->
                val id = UUID.randomUUID().toString()
                cardRepository.purchase(payment.component.cardId, payment.quote.totalCents,
                    payment.component.installments, command.date, description, category, purchaseId = id)
                componentIds[payment.component.id] = id
            }
        }
        val effectiveCosts = quote.productCostsWithInterest
        val snapshot = JSONObject().put("totalCents", quote.totalCents).put("principalCents", quote.principalCents)
            .put("products", JSONArray(products.map { item ->
                JSONObject().put("id", item.id).put("name", item.name).put("category", item.category)
                    .put("platform", item.platform.takeIf(String::isNotBlank))
                    .put("costCents", quote.productCosts.getValue(item.id.toString()))
                    .put("effectiveCostCents", effectiveCosts.getValue(item.id.toString()))
            }))
            .put("cards", JSONArray(quote.cards.map { payment ->
                JSONObject().put("componentId", payment.component.id).put("cardId", payment.component.cardId)
                    .put("purchaseId", componentIds[payment.component.id])
                    .put("principalCents", payment.quote.principalCents).put("totalCents", payment.quote.totalCents)
                    .put("installments", JSONArray(payment.quote.installments.map { part ->
                        JSONObject().put("month", part.month.toString()).put("cents", part.cents)
                    }))
            }))
        val record = CheckoutRecord(command.id, request, snapshot.toString(), expenseId)
        checkout.insert(record)
        checkout.clearDraft(command.id)
        checkout.insert(products.map { CheckoutProductLink(it.id, command.id) })
        products.forEach { dao.update(it.copy(status = ListStatus.BOUGHT, expenseId = expenseId)) }
        record
    }

    internal suspend fun activeCheckout(productId: Long): CheckoutRecord? = database.withTransaction {
        val checkout = database.checkoutDao()
        checkout.acquisitionOf(productId)?.let { checkout.record(it) }
    }

    internal suspend fun reverseCheckoutForProduct(productId: Long, reviewed: CheckoutRecord? = null): Boolean = database.withTransaction {
        val checkout = database.checkoutDao()
        val id = checkout.acquisitionOf(productId) ?: return@withTransaction false
        val record = checkNotNull(checkout.record(id))
        if (reviewed != null && record != reviewed) return@withTransaction false
        val cards = database.cardsDao()
        val snapshot = database.cardSnapshot()
        val purchases = record.cardPurchaseIds().map { checkNotNull(cards.purchase(it)) }
        purchases.forEach { purchase ->
            val card = checkNotNull(cards.card(purchase.cardId))
            snapshot.requireInvoicesEditable(card, snapshot.parts(purchase).map { it.month },
                "Estorne pagamentos e remova ajustes da fatura antes de estornar a aquisição.")
        }
        val reserves = database.reserveLedgerDao()
        val withdrawals = reserves.operation("checkout:$id")
        val today = br.com.contasalfa.DemoEnvironment.today()
        val reversals = withdrawals.map { movement ->
            require(Math.addExact(reserves.balance(movement.accountId), -movement.cents) <=
                br.com.contasalfa.finance.MAX_AMOUNT_CENTS) { "O estorno excede o saldo máximo da meta." }
            ReserveMovement("checkout-reversal:$id", movement.accountId, today.toEpochDay(), -movement.cents)
        }
        if (reversals.isNotEmpty()) reserves.insert(reversals)
        purchases.forEach { check(cards.removePurchase(it.id) == 1) }
        record.cashExpenseId?.let { check(database.financeDao().deleteTransaction(it) == 1) }
        checkout.products(id).forEach { product ->
            val item = checkNotNull(dao.find(product))
            dao.update(item.copy(status = ListStatus.CART, expenseId = null))
        }
        checkout.unlink(id)
        val historical = JSONObject(record.snapshot).put("reversedOn", today.toString())
        checkout.update(record.copy(snapshot = historical.toString(), cashExpenseId = null))
        true
    }

    internal fun observeSimulations(itemId: Long) =
        database.purchaseSimulationDao().observe(itemId).map { rows -> rows.map(PurchaseSimulationRow::saved) }

    internal suspend fun saveSimulation(itemId: Long, draft: PurchaseSimulationDraft, id: Long = 0): Long =
        database.withTransaction {
            val item = checkNotNull(dao.find(itemId)) { "Produto removido." }
            val simulations = database.purchaseSimulationDao()
            val row = draft.toRow(item, id)
            if (id == 0L) simulations.insert(row)
            else {
                val existing = checkNotNull(simulations.find(itemId, id)) { "Simulação removida." }
                check(existing.convertedEpochDay == null) { "Uma compra confirmada não pode ser editada como simulação." }
                check(simulations.update(row) == 1)
                id
            }
        }

    internal suspend fun deleteSimulation(itemId: Long, id: Long): Boolean =
        database.purchaseSimulationDao().deleteDraft(itemId, id) == 1

    internal suspend fun convertSimulation(
        itemId: Long,
        id: Long,
        confirmation: PurchaseConversion,
    ): PurchaseConversionResult = database.withTransaction {
        val simulations = database.purchaseSimulationDao()
        val saved = checkNotNull(simulations.find(itemId, id)) { "Simulação removida." }
        if (saved.convertedEpochDay != null) return@withTransaction saved.result()
        val item = checkNotNull(dao.find(itemId)) { "Produto removido." }
        val finance = database.financeDao()
        check(item.expenseId?.let { finance.findTransaction(it) } == null && !simulations.hasConverted(itemId) && database.checkoutDao().acquisitionOf(itemId) == null) {
            "Este produto já tem uma compra registrada."
        }

        val quote = saved.saved().draft.quote
        val paidOn = confirmation.initialPaidOn
        val initial = quote.initialPayment
        require(confirmation.purchaseDate <= br.com.contasalfa.DemoEnvironment.today()) { "A data da compra não pode ser futura." }
        require(paidOn == null || initial != null && paidOn <= confirmation.purchaseDate) {
            "Informe uma data de pagamento válida para a entrada."
        }
        val description = saved.description.ifBlank { saved.productName }
        val cashId = if (paidOn != null && initial != null) {
            finance.insertTransaction(TransactionEntity(
                initial.cents, description, TransactionType.EXPENSE, paidOn.toEpochDay(), saved.category,
            ))
        } else null
        val planning = database.planningDao()
        val obligations = buildList {
            if (paidOn == null && initial != null) {
                val name = if (quote.installments.isEmpty()) description else "$description · Entrada"
                add(initial.toObligation(name, saved.category))
            }
            quote.installments.forEachIndexed { index, payment ->
                add(payment.toObligation(description, saved.category, index + 1, quote.installments.size))
            }
        }
        obligations.forEach { planning.addFixed(it) }
        val ids = obligations.map(FixedItem::id)
        check(simulations.update(saved.copy(
            convertedEpochDay = confirmation.purchaseDate.toEpochDay(),
            convertedExpenseId = cashId,
            obligationIds = JSONArray(ids).toString(),
        )) == 1)
        dao.update(item.copy(status = ListStatus.BOUGHT, expenseId = cashId))
        PurchaseConversionResult(cashId, ids)
    }

    suspend fun save(item: ShoppingItem, updateStatus: Boolean = false): Unit = database.withTransaction {
        require(item.name.isNotBlank())
        if (item.id == 0L) dao.insert(item)
        else {
            val stored = checkNotNull(dao.find(item.id))
            require(!updateStatus || item.status == stored.status || database.checkoutDao().acquisitionOf(item.id) == null) {
                "Este produto pertence a uma aquisição confirmada."
            }
            dao.update(item.copy(status = if (updateStatus) item.status else stored.status, expenseId = stored.expenseId))
        }
    }

    internal suspend fun createProduct(item: ShoppingItem, collectionId: String?, photo: String? = null): Long =
        database.withTransaction {
            require(item.id == 0L && item.name.isNotBlank() && (item.status != ListStatus.BOUGHT || item.price == null) && item.expenseId == null)
            val id = dao.insert(item)
            if (collectionId != null) database.shoppingCollectionDao().link(CollectionProduct(collectionId, id))
            if (photo != null) setProductPhoto(id, photo)
            id
        }

    internal suspend fun undoCreateProduct(id: Long) = database.withTransaction {
        dao.find(id)?.let { item ->
            require(item.expenseId == null && database.checkoutDao().acquisitionOf(id) == null)
            delete(item)
        }
    }

    suspend fun status(item: ShoppingItem, status: ListStatus, recordExpense: Boolean) =
        database.withTransaction {
            val stored = dao.find(item.id) ?: return@withTransaction
            require(status == stored.status || database.checkoutDao().acquisitionOf(stored.id) == null) {
                "Este produto pertence a uma aquisição confirmada."
            }
            val price = stored.price
            val finance = database.financeDao()
            val linkedExpense = stored.expenseId?.let { finance.findTransaction(it) }
                ?.takeIf { it.type == TransactionType.EXPENSE }?.id
            val expense = if (recordExpense && status == ListStatus.BOUGHT && price != null &&
                linkedExpense == null && !database.purchaseSimulationDao().hasConverted(stored.id) &&
                database.checkoutDao().acquisitionOf(stored.id) == null
            ) {
                finance.insertTransaction(TransactionEntity(
                    price, stored.name, TransactionType.EXPENSE, br.com.contasalfa.DemoEnvironment.today().toEpochDay(),
                    stored.category.ifBlank { "Compras" },
                ))
            } else linkedExpense
            dao.update(stored.copy(status = status, expenseId = expense))
        }

    suspend fun delete(item: ShoppingItem) = database.withTransaction {
        require(database.checkoutDao().acquisitionOf(item.id) == null) {
            "Este produto pertence a uma aquisição confirmada."
        }
        database.purchaseSimulationDao().deleteDrafts(item.id)
        dao.delete(item)
    }
}

private fun PurchasePayment.toObligation(name: String, category: String, part: Int? = null, count: Int? = null): FixedItem =
    FixedItem(
        id = UUID.randomUUID().toString(),
        name = name,
        cents = cents,
        income = false,
        starts = month.toString(),
        endsBefore = month.plusMonths(1).toString(),
        dueDay = month.lengthOfMonth(),
        method = if (part == null) "Compra" else "Parcelamento",
        firstInstallment = part,
        totalInstallments = count,
        category = category,
    )

private fun checkoutRequest(command: CheckoutConfirmation): String = JSONObject()
    .put("cashMethod", command.cashMethod?.name)
    .put("date", command.date.toString()).put("recordFinances", command.recordFinances)
    .put("products", JSONArray(command.products.toSortedMap().map { (id, cents) -> JSONArray(listOf(id, cents)) }))
    .put("freightCents", command.freightCents).put("discountCents", command.discountCents).put("cashCents", command.cashCents)
    .put("goals", JSONArray(command.goalCents.toSortedMap().map { (id, cents) -> JSONArray(listOf(id, cents)) }))
    .put("cards", JSONArray(command.cards.map { card ->
        JSONArray(listOf(card.id, card.cardId, card.installments, card.interestPercent.stripTrailingZeros().toPlainString(),
            card.principalCents ?: JSONObject.NULL))
    })).toString()
