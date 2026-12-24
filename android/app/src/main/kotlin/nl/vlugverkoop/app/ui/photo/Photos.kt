package nl.vlugverkoop.app.ui.photo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import nl.vlugverkoop.app.BuildConfig
import nl.vlugverkoop.app.R

private fun photoUrl(id: Int) = "${BuildConfig.API_URL.trimEnd('/')}/photos/$id"

/** The small picture on a card in a list. */
@Composable
fun Thumbnail(photoId: Int) {
    AsyncImage(
        model = photoUrl(photoId),
        // The card already says which vehicle it is
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(width = 112.dp, height = 112.dp)
    )
}

/** All photos of a listing next to each other. The seller can remove each one. */
@Composable
fun Photos(photoIds: List<Int>, canDelete: Boolean, busy: Boolean, onDelete: (Int) -> Unit) {
    if (photoIds.isEmpty()) return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(photoIds, key = { _, id -> id }) { index, id ->
            Box {
                AsyncImage(
                    model = photoUrl(id),
                    contentDescription = stringResource(R.string.photo_description, index + 1, photoIds.size),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 280.dp, height = 210.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
                if (canDelete) {
                    FilledTonalIconButton(
                        onClick = { onDelete(id) },
                        enabled = !busy,
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Icon(Icons.Filled.Close, stringResource(R.string.photo_delete, index + 1))
                    }
                }
            }
        }
    }
}

/** The two ways to add a photo. Choosing from the gallery also works without the camera. */
@Composable
fun PhotoButtons(busy: Boolean, onTakePhoto: () -> Unit, onPickPhoto: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onTakePhoto, enabled = !busy) { Text(stringResource(R.string.photo_take)) }
        OutlinedButton(onClick = onPickPhoto, enabled = !busy) { Text(stringResource(R.string.photo_choose)) }
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
}
