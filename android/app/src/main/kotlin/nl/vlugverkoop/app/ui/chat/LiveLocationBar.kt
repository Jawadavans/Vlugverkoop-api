package nl.vlugverkoop.app.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R

/**
 * The live location part of a chat. Sharing starts only after "yes" in the dialog, every time.
 * While sharing there is always a stop button.
 *
 * @param map draws where the other is; a parameter, so a UI test needs no real map.
 */
@Composable
fun LiveLocationBar(
    state: LiveLocationUiState,
    otherName: String,
    onShare: () -> Unit,
    onStop: () -> Unit,
    map: @Composable (latitude: Double, longitude: Double) -> Unit
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    var showMap by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        when {
            state.sharing -> Surface(color = MaterialTheme.colorScheme.errorContainer) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.sharing_now, state.minutesLeft), Modifier.weight(1f))
                    Button(onClick = onStop) { Text(stringResource(R.string.action_stop_sharing)) }
                }
            }
            state.starting -> Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.sharing_starting), Modifier.weight(1f))
                TextButton(onClick = onStop) { Text(stringResource(R.string.action_cancel)) }
            }
            else -> TextButton(onClick = { asking = true }) {
                Text(stringResource(R.string.action_share_location))
            }
        }

        state.other?.let { other ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.other_sharing, otherName, other.secondsAgo), Modifier.weight(1f))
                TextButton(onClick = { showMap = !showMap }) {
                    Text(stringResource(if (showMap) R.string.chat_hide_map else R.string.chat_show_map))
                }
            }
            if (showMap) map(other.latitude, other.longitude)
        }
    }

    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.share_title)) },
            text = { Text(stringResource(R.string.share_text, otherName)) },
            confirmButton = {
                TextButton(onClick = {
                    asking = false
                    onShare()
                }) { Text(stringResource(R.string.action_share)) }
            },
            dismissButton = {
                TextButton(onClick = { asking = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}
