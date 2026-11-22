package br.com.contasalfa.mascot

import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import coil3.request.ImageRequest

@Composable
internal fun MascotAvatar(presentation: MascotPresentation, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val drawableId = remember(context, presentation.expression) {
        context.resources.getIdentifier(presentation.expression.drawableName, "drawable", context.packageName)
    }
    val custom = mascotMedia(context, presentation.expression)
    val frame = modifier.clip(CircleShape)

    if (custom.isFile) {
        val revision = custom.lastModified()
        val request = remember(custom.path, revision) {
            ImageRequest.Builder(context)
                .data(custom)
                .memoryCacheKey(custom.path + revision)
                .build()
        }
        AsyncImage(
            model = request, contentDescription = "Gojo", modifier = frame,
            contentScale = ContentScale.Crop,
            error = if (drawableId != 0) painterResource(drawableId) else null,
        )
    } else if (drawableId != 0) {
        Image(painterResource(drawableId), "Gojo", modifier = frame, contentScale = ContentScale.Crop)
    }
}
