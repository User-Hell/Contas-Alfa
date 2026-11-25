package br.com.contasalfa.mascot

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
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
internal fun MascotAvatar(
    presentation: MascotPresentation,
    modifier: Modifier = Modifier,
    framed: Boolean = true,
) {
    val context = LocalContext.current
    val drawableId = remember(context, presentation.expression) {
        val name = if (presentation.expression == MascotExpression.HURT) "gojo_seis_olhos"
            else presentation.expression.drawableName
        context.resources.getIdentifier(name, "drawable", context.packageName)
    }
    val custom = mascotMedia(context, presentation.expression)
    val frame = (if (framed) modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape).padding(4.dp)
        else modifier).clip(CircleShape)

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
