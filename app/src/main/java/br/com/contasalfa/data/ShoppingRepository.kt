package br.com.contasalfa.data

import androidx.room.*
import androidx.room.withTransaction
import br.com.contasalfa.finance.PurchasePayment
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.map
import org.json.JSONArray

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
    suspend fun insert(item: ShoppingItem)

    @Update
    suspend fun update(item: ShoppingItem)

    @Delete
    suspend fun delete(item: ShoppingItem)
}

class ShoppingRepository internal constructor(private val database: ContasAlfaDatabase) {
    private val dao = database.shoppingDao()
    val items = dao.observe()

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
        check(item.expenseId?.let { finance.findTransaction(it) } == null && !simulations.hasConverted(itemId)) {
            "Este produto já tem uma compra registrada."
        }

        val quote = saved.saved().draft.quote
        val paidOn = confirmation.initialPaidOn
        val initial = quote.initialPayment
        require(confirmation.purchaseDate <= LocalDate.now()) { "A data da compra não pode ser futura." }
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

    suspend fun save(item: ShoppingItem, updateStatus: Boolean = false) = database.withTransaction {
        require(item.name.isNotBlank())
        if (item.id == 0L) dao.insert(item)
        else {
            val stored = checkNotNull(dao.find(item.id))
            dao.update(item.copy(status = if (updateStatus) item.status else stored.status, expenseId = stored.expenseId))
        }
    }

    suspend fun status(item: ShoppingItem, status: ListStatus, recordExpense: Boolean) =
        database.withTransaction {
            val stored = dao.find(item.id) ?: return@withTransaction
            val price = stored.price
            val finance = database.financeDao()
            val linkedExpense = stored.expenseId?.let { finance.findTransaction(it) }
                ?.takeIf { it.type == TransactionType.EXPENSE }?.id
            val expense = if (recordExpense && status == ListStatus.BOUGHT && price != null &&
                linkedExpense == null && !database.purchaseSimulationDao().hasConverted(stored.id)
            ) {
                finance.insertTransaction(TransactionEntity(
                    price, stored.name, TransactionType.EXPENSE, LocalDate.now().toEpochDay(),
                    stored.category.ifBlank { "Compras" },
                ))
            } else linkedExpense
            dao.update(stored.copy(status = status, expenseId = expense))
        }

    suspend fun delete(item: ShoppingItem) = database.withTransaction {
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
