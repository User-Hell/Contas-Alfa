package br.com.contasalfa.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import br.com.contasalfa.finance.PurchasePayment
import br.com.contasalfa.finance.PurchaseTerms
import br.com.contasalfa.finance.quotePurchase
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

internal data class PurchaseSimulationDraft(
    val label: String,
    val description: String,
    val category: String,
    val cashPriceCents: Long,
    val firstMonth: YearMonth,
    val terms: PurchaseTerms,
    val downPayment: PurchasePayment? = null,
) {
    val quote get() = quotePurchase(cashPriceCents, firstMonth, terms, downPayment)
}

internal data class SavedPurchaseSimulation(
    val id: Long,
    val itemId: Long,
    val productName: String,
    val draft: PurchaseSimulationDraft,
    val convertedOn: LocalDate?,
    val convertedExpenseId: Long?,
)

internal data class PurchaseConversion(val purchaseDate: LocalDate, val initialPaidOn: LocalDate? = null)

internal data class PurchaseConversionResult(val paidExpenseId: Long?, val obligationIds: List<String>)

@Entity(tableName = "purchase_simulations", indices = [Index("itemId")])
internal data class PurchaseSimulationRow(
    val itemId: Long,
    val productName: String,
    val label: String,
    val description: String,
    val category: String,
    val cashPriceCents: Long,
    val firstMonth: String,
    val terms: String,
    val initialMonth: String?,
    val initialCents: Long?,
    val convertedEpochDay: Long? = null,
    val convertedExpenseId: Long? = null,
    val obligationIds: String? = null,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
) {
    fun saved() = SavedPurchaseSimulation(
        id, itemId, productName,
        PurchaseSimulationDraft(
            label, description, category, cashPriceCents, YearMonth.parse(firstMonth),
            parsePurchaseTerms(terms),
            initialMonth?.let { PurchasePayment(YearMonth.parse(it), checkNotNull(initialCents)) },
        ),
        convertedEpochDay?.let(LocalDate::ofEpochDay), convertedExpenseId,
    )

    fun result() = PurchaseConversionResult(convertedExpenseId, parseSimulationObligationIds(obligationIds))
}

internal fun parseSimulationObligationIds(ids: String?): List<String> = ids?.let {
    val array = JSONArray(it)
    List(array.length()) { index -> array.getString(index) }
}.orEmpty()

@Dao
internal interface PurchaseSimulationDao {
    @Query("SELECT * FROM purchase_simulations WHERE itemId = :itemId ORDER BY id DESC")
    fun observe(itemId: Long): Flow<List<PurchaseSimulationRow>>

    @Query("SELECT * FROM purchase_simulations WHERE id = :id AND itemId = :itemId")
    suspend fun find(itemId: Long, id: Long): PurchaseSimulationRow?

    @Query("SELECT EXISTS(SELECT 1 FROM purchase_simulations WHERE itemId = :itemId AND convertedEpochDay IS NOT NULL)")
    suspend fun hasConverted(itemId: Long): Boolean

    @Insert
    suspend fun insert(row: PurchaseSimulationRow): Long

    @Update
    suspend fun update(row: PurchaseSimulationRow): Int

    @Query("DELETE FROM purchase_simulations WHERE itemId = :itemId AND id = :id AND convertedEpochDay IS NULL")
    suspend fun deleteDraft(itemId: Long, id: Long): Int

    @Query("DELETE FROM purchase_simulations WHERE itemId = :itemId AND convertedEpochDay IS NULL")
    suspend fun deleteDrafts(itemId: Long)
}

internal fun PurchaseSimulationDraft.toRow(item: ShoppingItem, id: Long): PurchaseSimulationRow {
    val normalizedLabel = label.trim()
    require(normalizedLabel.isNotBlank() && normalizedLabel.length <= 120)
    require(description.length <= 512 && category.length <= 120)
    require(firstMonth.year in 1..9994 && (downPayment == null || downPayment.month.year in 1..9994))
    quote
    return PurchaseSimulationRow(
        item.id, item.name, normalizedLabel, description.trim(), category.trim().ifBlank { item.category.ifBlank { "Compras" } },
        cashPriceCents, firstMonth.toString(), serializePurchaseTerms(terms),
        downPayment?.month?.toString(), downPayment?.cents, id = id,
    )
}

private fun serializePurchaseTerms(terms: PurchaseTerms): String = JSONObject().apply {
    when (terms) {
        PurchaseTerms.Cash -> put("mode", "cash")
        is PurchaseTerms.NoInterest -> put("mode", "noInterest").put("count", terms.count)
        is PurchaseTerms.Price -> put("mode", "price").put("count", terms.count).put("rate", terms.monthlyPercent.toPlainString())
        is PurchaseTerms.Surcharge -> put("mode", "surcharge").put("count", terms.count).put("rate", terms.totalPercent.toPlainString())
        is PurchaseTerms.ManualInstallments -> put("mode", "manualInstallments").put("cents", JSONArray(terms.cents))
        is PurchaseTerms.ManualTotal -> put("mode", "manualTotal").put("count", terms.count).put("total", terms.financedTotalCents)
    }
}.toString()

internal fun parsePurchaseTerms(json: String): PurchaseTerms = JSONObject(json).let {
    when (it.getString("mode")) {
        "cash" -> PurchaseTerms.Cash
        "noInterest" -> PurchaseTerms.NoInterest(it.getInt("count"))
        "price" -> PurchaseTerms.Price(it.getInt("count"), it.getString("rate").toBigDecimal())
        "surcharge" -> PurchaseTerms.Surcharge(it.getInt("count"), it.getString("rate").toBigDecimal())
        "manualInstallments" -> {
            val cents = it.getJSONArray("cents")
            PurchaseTerms.ManualInstallments(List(cents.length()) { index -> cents.getLong(index) })
        }
        "manualTotal" -> PurchaseTerms.ManualTotal(it.getInt("count"), it.getLong("total"))
        else -> error("Modalidade de simulação desconhecida.")
    }
}
