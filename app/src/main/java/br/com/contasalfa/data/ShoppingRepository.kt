package br.com.contasalfa.data

import androidx.room.*
import androidx.room.withTransaction
import java.time.LocalDate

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
                linkedExpense == null
            ) {
                finance.insertTransaction(TransactionEntity(
                    price, stored.name, TransactionType.EXPENSE, LocalDate.now().toEpochDay(),
                    stored.category.ifBlank { "Compras" },
                ))
            } else linkedExpense
            dao.update(stored.copy(status = status, expenseId = expense))
        }

    suspend fun delete(item: ShoppingItem) = dao.delete(item)
}
