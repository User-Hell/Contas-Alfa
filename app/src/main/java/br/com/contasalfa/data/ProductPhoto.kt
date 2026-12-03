package br.com.contasalfa.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val PHOTO_LIMIT = 65_536
internal const val PHOTO_COUNT_LIMIT = 120

@Entity(tableName = "shopping_product_photos", foreignKeys = [
    ForeignKey(entity = ShoppingItem::class, parentColumns = ["id"], childColumns = ["productId"], onDelete = ForeignKey.CASCADE),
])
internal data class ProductPhoto(@PrimaryKey val productId: Long, val jpeg: String)

internal fun validateProductPhoto(encoded: String) {
    require(encoded.length in 1..PHOTO_LIMIT)
    val bytes = Base64.decode(encoded, Base64.NO_WRAP)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    require(bounds.outMimeType == "image/jpeg" && bounds.outWidth in 1..768 && bounds.outHeight in 1..768)
}

internal suspend fun encodeProductPhoto(resolver: ContentResolver, uri: Uri): String = withContext(Dispatchers.IO) {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    requireNotNull(resolver.openInputStream(uri)).use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth in 1..32768 && bounds.outHeight in 1..32768)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 640) sample *= 2
    val bitmap = requireNotNull(requireNotNull(resolver.openInputStream(uri)).use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    })
    try {
        for (quality in listOf(82, 65, 48, 30, 16)) {
            val bytes = ByteArrayOutputStream()
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, bytes))
            val encoded = Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= PHOTO_LIMIT) {
                validateProductPhoto(encoded)
                return@withContext encoded
            }
        }
        error("A foto excede o limite após compressão.")
    } finally {
        bitmap.recycle()
    }
}

@Entity(tableName = "goal_photos", foreignKeys = [
    ForeignKey(entity = ReserveAccount::class, parentColumns = ["id"], childColumns = ["goalId"], onDelete = ForeignKey.CASCADE),
])
internal data class GoalPhoto(@PrimaryKey val goalId: String, val jpeg: String)
