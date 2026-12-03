package br.com.contasalfa.mascot

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import coil3.request.ImageRequest

@Composable
internal fun MascotAvatar(
    presentation: MascotPresentation,
    modifier: Modifier = Modifier,
    framed: Boolean = true,
    style: AvatarStyle = AvatarStyle(),
    previewFile: java.io.File? = null,
) {
    val context = LocalContext.current
    val drawableId = remember(context, presentation.expression) {
        val name = if (presentation.expression == MascotExpression.HURT) "gojo_seis_olhos"
            else presentation.expression.drawableName
        context.resources.getIdentifier(name, "drawable", context.packageName)
    }
    val custom = previewFile ?: style.slot.takeIf { it >= 0 && !hasMascotRecovery(context) }?.let { mascotMedia(context, presentation.expression, it) }
    val frame = (if (framed) modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape).padding(4.dp)
        else modifier).clip(CircleShape)

    val alignment = BiasAlignment(style.crop.horizontal / 100f, style.crop.vertical / 100f)
    val original = if (drawableId != 0) painterResource(drawableId) else null
    if (custom == null || !custom.isFile) {
        original?.let { Image(it, "Gojo", modifier = frame, contentScale = ContentScale.Crop) }
        return
    }
    if (style.reducedMotion || !android.animation.ValueAnimator.areAnimatorsEnabled()) {
        val image by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, custom.path, custom.lastModified()) {
            value = null
            value = withContext(Dispatchers.IO) {
                val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(custom.path, options)
                var sample = 1
                while (maxOf(options.outWidth, options.outHeight) / sample > 768) sample *= 2
                options.inJustDecodeBounds = false
                options.inSampleSize = sample
                android.graphics.BitmapFactory.decodeFile(custom.path, options)?.asImageBitmap()
            }
        }
        val bitmap = image
        if (bitmap != null) Image(bitmap, "Gojo", frame, alignment = alignment, contentScale = ContentScale.Crop)
        else original?.let { Image(it, "Gojo", frame, contentScale = ContentScale.Crop) }
    } else {
        val revision = custom.lastModified()
        val request = remember(custom.path, revision) {
            ImageRequest.Builder(context)
                .data(custom)
                .memoryCacheKey(custom.path + revision)
                .build()
        }
        AsyncImage(
            model = request, contentDescription = "Gojo", modifier = frame, alignment = alignment,
            contentScale = ContentScale.Crop,
            error = original,
        )
    }
}
