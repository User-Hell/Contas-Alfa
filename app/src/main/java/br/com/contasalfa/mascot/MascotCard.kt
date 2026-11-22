package br.com.contasalfa.mascot

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest

@Composable
fun MascotCard(presentation: MascotPresentation, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val drawableId = remember(context, presentation.expression) {
        context.resources.getIdentifier(
            presentation.expression.drawableName,
            "drawable",
            context.packageName,
        )
    }

    val custom = mascotMedia(context, presentation.expression)
    val avatar = Modifier.size(52.dp).clip(MaterialTheme.shapes.small)
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (custom.isFile) {
                val request = remember(custom.path, custom.lastModified()) {
                    ImageRequest.Builder(context)
                        .data(custom)
                        .memoryCacheKey(custom.path + custom.lastModified())
                        .build()
                }
                AsyncImage(model = request, contentDescription = null, modifier = avatar,
                    contentScale = ContentScale.Crop)
            } else if (drawableId != 0) {
                Image(
                    painter = painterResource(drawableId),
                    contentDescription = null,
                    modifier = avatar,
                    contentScale = ContentScale.Crop,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Gojo", style = MaterialTheme.typography.labelMedium)
                Text(presentation.message, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
