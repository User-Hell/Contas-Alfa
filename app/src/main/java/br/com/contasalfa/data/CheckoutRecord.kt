package br.com.contasalfa.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import br.com.contasalfa.finance.CardAdvance
import br.com.contasalfa.finance.CheckoutCardComponent
import br.com.contasalfa.finance.checkoutEffectiveCosts
import br.com.contasalfa.finance.decodeCardAdvances
import org.json.JSONObject
import java.time.YearMonth
import java.time.LocalDate

@Entity(tableName = "checkout_records")
internal data class CheckoutRecord(
    @PrimaryKey val id: String,
    val request: String,
    val snapshot: String,
    val cashExpenseId: Long?,
)

@Entity(tableName = "checkout_products")
internal data class CheckoutProductLink(
    @PrimaryKey val productId: Long,
    val checkoutId: String,
)

internal const val SCOPED_CART_DRAFT_ID = -2L

@Entity(tableName = "checkout_drafts")
internal data class CheckoutDraft(
    @PrimaryKey val draftKey: String,
    val operationId: String,
    val content: String,
)

@Dao
internal interface CheckoutDao {
    @Query("SELECT * FROM checkout_drafts WHERE draftKey = :key")
    suspend fun draft(key: String): CheckoutDraft?

    @androidx.room.Upsert
    suspend fun saveDraft(draft: CheckoutDraft)

    @Query("DELETE FROM checkout_drafts WHERE operationId = :operationId")
    suspend fun clearDraft(operationId: String)

    @Query("SELECT * FROM checkout_records WHERE id = :id")
    suspend fun record(id: String): CheckoutRecord?

    @Query("SELECT checkoutId FROM checkout_products WHERE productId = :id")
    suspend fun acquisitionOf(id: Long): String?

    @Query("SELECT EXISTS(SELECT 1 FROM checkout_records WHERE cashExpenseId = :id)")
    suspend fun ownsExpense(id: Long): Boolean

    @Query("SELECT productId FROM checkout_products")
    fun observeProductIds(): kotlinx.coroutines.flow.Flow<List<Long>>

    @Query("SELECT * FROM checkout_records")
    suspend fun records(): List<CheckoutRecord>

    @Query("SELECT * FROM checkout_records")
    fun observeRecords(): kotlinx.coroutines.flow.Flow<List<CheckoutRecord>>

    @Query("SELECT productId FROM checkout_products WHERE checkoutId = :id")
    suspend fun products(id: String): List<Long>

    @Query("DELETE FROM checkout_products WHERE checkoutId = :id")
    suspend fun unlink(id: String)

    @androidx.room.Update
    suspend fun update(record: CheckoutRecord)

    @Insert suspend fun insert(record: CheckoutRecord)
    @Insert suspend fun insert(products: List<CheckoutProductLink>)
}

internal data class CheckoutConfirmation(
    val id: String,
    val products: Map<Long, Long>,
    val freightCents: Long,
    val discountCents: Long,
    val cashCents: Long,
    val cards: List<CheckoutCardComponent>,
    val goalCents: Map<String, Long>,
    val date: LocalDate,
    val recordFinances: Boolean,
    val cashMethod: CashMethod? = null,
)

internal enum class CashMethod(val label: String) {
    PIX("Pix"), DEBIT("Débito"), CASH("Dinheiro")
}

internal fun CheckoutRecord.cardPurchaseIds(): List<String> {
    val data = org.json.JSONObject(snapshot)
    if (data.has("reversedOn")) return emptyList()
    val cards = data.getJSONArray("cards")
    return (0 until cards.length()).mapNotNull { index ->
        cards.getJSONObject(index).let { if (it.has("purchaseId")) it.getString("purchaseId") else null }
    }
}

internal fun CheckoutRecord.withCardAdvances(purchase: CardPurchase): CheckoutRecord {
    val data = JSONObject(snapshot)
    check(!data.has("reversedOn"))
    val cards = data.getJSONArray("cards")
    val component = (0 until cards.length()).map(cards::getJSONObject)
        .single { it.optString("purchaseId") == purchase.id }
    if (purchase.advancedParts == null) component.remove("advancedParts")
    else component.put("advancedParts", purchase.advancedParts)
    val active = (0 until cards.length()).any { cards.getJSONObject(it).has("advancedParts") }
    val products = data.getJSONArray("products")
    repeat(products.length()) { index ->
        val product = products.getJSONObject(index)
        if (!active) product.remove("advanceAllocationIndex")
        else if (!product.has("advanceAllocationIndex")) product.put("advanceAllocationIndex", index)
    }
    return copy(snapshot = data.toString())
}

internal fun JSONObject.checkoutCardAdvances(): List<CardAdvance> {
    if (!has("advancedParts")) return emptyList()
    val parts = getJSONArray("installments")
    return decodeCardAdvances(getString("advancedParts"), YearMonth.parse(parts.getJSONObject(0).getString("month")),
        parts.length(), getLong("totalCents"))
}

internal fun JSONObject.checkoutAdvanceDiscount(): Long {
    val cards = getJSONArray("cards")
    return (0 until cards.length()).sumOf {
        cards.getJSONObject(it).checkoutCardAdvances().sumOf(CardAdvance::discountCents)
    }
}

internal fun CheckoutRecord.productEffectiveCosts(): Map<Long, Long> = productEffectiveCosts(includeReversed = false)

internal fun CheckoutRecord.productEffectiveCosts(includeReversed: Boolean): Map<Long, Long> {
    val data = org.json.JSONObject(snapshot)
    if (!includeReversed && data.has("reversedOn")) return emptyMap()
    val products = data.getJSONArray("products")
    val rows = (0 until products.length()).map(products::getJSONObject)
    val weights = rows.associate { it.getLong("id").toString() to it.getLong("costCents") }
    val legacy = if (rows.any { !it.has("effectiveCostCents") }) {
        br.com.contasalfa.finance.checkoutEffectiveCosts(weights, data.getLong("totalCents") - weights.values.sum())
    } else emptyMap()
    val quoted = rows.map { product ->
        if (product.has("effectiveCostCents")) product.getLong("effectiveCostCents")
        else legacy.getValue(product.getLong("id").toString())
    }
    val discount = data.checkoutAdvanceDiscount()
    if (discount == 0L) return rows.mapIndexed { index, product -> product.getLong("id") to quoted[index] }.toMap()
    // The saved order survives product ID remapping in backup merges.
    val keys = rows.map { it.getInt("advanceAllocationIndex").toString() }
    require(keys.distinct().size == rows.size)
    val current = checkoutEffectiveCosts(keys.zip(quoted).toMap(), -discount)
    return rows.mapIndexed { index, product -> product.getLong("id") to current.getValue(keys[index]) }.toMap()
}
