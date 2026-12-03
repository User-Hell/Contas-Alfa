package br.com.contasalfa.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "shopping_collections")
internal data class ShoppingCollection(@PrimaryKey val id: String, val name: String)

@Entity(tableName = "shopping_collection_products", primaryKeys = ["collectionId", "productId"],
    foreignKeys = [
        ForeignKey(entity = ShoppingCollection::class, parentColumns = ["id"], childColumns = ["collectionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ShoppingItem::class, parentColumns = ["id"], childColumns = ["productId"], onDelete = ForeignKey.CASCADE),
    ], indices = [Index("productId")])
internal data class CollectionProduct(val collectionId: String, val productId: Long)

@Dao
internal interface ShoppingCollectionDao {
    @Query("SELECT * FROM shopping_collections ORDER BY name COLLATE NOCASE, id")
    fun observe(): Flow<List<ShoppingCollection>>

    @Query("SELECT * FROM shopping_collection_products")
    fun observeProducts(): Flow<List<CollectionProduct>>

    @Upsert suspend fun save(collection: ShoppingCollection)
    @Delete suspend fun delete(collection: ShoppingCollection)
    @Delete suspend fun unlink(link: CollectionProduct)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun link(link: CollectionProduct)
}
