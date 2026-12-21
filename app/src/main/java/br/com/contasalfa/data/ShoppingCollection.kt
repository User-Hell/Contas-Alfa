package br.com.contasalfa.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "shopping_collections")
internal data class ShoppingCollection(@PrimaryKey val id: String, val name: String, val icon: String? = null, val tint: Int? = null)

@Entity(tableName = "shopping_collection_products", primaryKeys = ["collectionId", "productId"],
    foreignKeys = [
        ForeignKey(entity = ShoppingCollection::class, parentColumns = ["id"], childColumns = ["collectionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ShoppingItem::class, parentColumns = ["id"], childColumns = ["productId"], onDelete = ForeignKey.CASCADE),
    ], indices = [Index("productId")])
internal data class CollectionProduct(val collectionId: String, val productId: Long)

@Entity(tableName = "shopping_product_goals", foreignKeys = [
    ForeignKey(entity = ShoppingItem::class, parentColumns = ["id"], childColumns = ["productId"], onDelete = ForeignKey.CASCADE),
    ForeignKey(entity = ReserveAccount::class, parentColumns = ["id"], childColumns = ["goalId"], onDelete = ForeignKey.CASCADE),
], indices = [Index("goalId")])
internal data class ShoppingProductGoal(@PrimaryKey val productId: Long, val goalId: String)

internal val productSymbols = listOf("headphones", "monitor", "keyboard", "chair", "lamp", "coffee", "phone", "laptop", "camera", "watch", "shirt", "sneaker", "book", "gamepad", "tool", "home", "backpack", "plant", "utensils", "dumbbell", "gift", "music", "cpu", "tag")
internal val collectionIcons = listOf("★", "◆", "⌂", "♡", "✓") + productSymbols
internal val collectionTints = listOf(0xFF7659B7.toInt(), 0xFF166E9A.toInt(), 0xFF217858.toInt(),
    0xFF943C61.toInt(), 0xFF9A591C.toInt(), 0xFF525D70.toInt())

internal val collectionSwatches = listOf(0xFF78B7FF, 0xFF5FD3A4, 0xFFA992FA, 0xFFF28B9C,
    0xFFF0C46B, 0xFFF59E6C, 0xFF7EDCE2, 0xFFB8BDC7).map { it.toInt() }
internal fun collectionHue(degrees: Int) = android.graphics.Color.HSVToColor(floatArrayOf(degrees.toFloat(), .55f, .95f))

@Dao
internal interface ShoppingCollectionDao {
    @Query("SELECT * FROM shopping_collections ORDER BY name COLLATE NOCASE, id")
    fun observe(): Flow<List<ShoppingCollection>>

    @Query("SELECT * FROM shopping_collection_products")
    fun observeProducts(): Flow<List<CollectionProduct>>

    @Query("SELECT * FROM shopping_product_goals WHERE productId = :productId")
    fun observeGoal(productId: Long): Flow<ShoppingProductGoal?>

    @Query("SELECT * FROM shopping_product_goals")
    fun observeGoals(): Flow<List<ShoppingProductGoal>>

    @Query("SELECT * FROM shopping_product_goals WHERE productId IN (:productIds)")
    suspend fun goalsForProducts(productIds: List<Long>): List<ShoppingProductGoal>

    @Query("DELETE FROM shopping_product_goals WHERE productId = :productId")
    suspend fun clearGoal(productId: Long)

    @Query("SELECT * FROM shopping_product_photos WHERE productId = :id")
    fun observePhoto(id: Long): Flow<ProductPhoto?>

    @Query("SELECT COUNT(*) FROM shopping_product_photos WHERE productId != :id")
    suspend fun countOtherPhotos(id: Long): Int

    @Query("DELETE FROM shopping_product_photos WHERE productId = :id")
    suspend fun deletePhoto(id: Long)

    @Upsert suspend fun savePhoto(photo: ProductPhoto)

    @Upsert suspend fun saveGoal(link: ShoppingProductGoal)
    @Upsert suspend fun save(collection: ShoppingCollection)
    @Delete suspend fun delete(collection: ShoppingCollection)
    @Delete suspend fun unlink(link: CollectionProduct)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun link(link: CollectionProduct)
}
