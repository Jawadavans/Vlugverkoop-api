package nl.vlugverkoop.app.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.ChatMessage
import nl.vlugverkoop.app.data.model.Conversation
import nl.vlugverkoop.app.ui.common.EmptyMessage
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.LoadableContent
import nl.vlugverkoop.app.ui.common.ScreenScaffold
import nl.vlugverkoop.app.ui.common.currentLocale
import nl.vlugverkoop.app.ui.common.formatDateTime

@Composable
fun ChatScreen(
    state: ChatUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onDraft: (String) -> Unit,
    onSend: () -> Unit,
    onOpenListing: (Int) -> Unit,
    onMessageShown: () -> Unit,
    locationMessage: Int? = null,
    /** The live location part, above the messages. */
    location: @Composable (Conversation) -> Unit = {}
) {
    val conversation = (state.conversation as? Loadable.Loaded)?.value
    ScreenScaffold(
        title = conversation?.otherName ?: stringResource(R.string.chat_title),
        onBack = onBack,
        message = state.message ?: locationMessage,
        onMessageShown = onMessageShown
    ) { modifier ->
        LoadableContent(state.conversation, onRetry, modifier) { loaded ->
            Column(Modifier.fillMaxSize()) {
                TextButton(onClick = { onOpenListing(loaded.listingId) }) {
                    Text(stringResource(R.string.chat_about, loaded.vehicleName))
                }
                if (state.offline) {
                    Text(
                        stringResource(R.string.chat_offline),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                location(loaded)
                Messages(state.messages, Modifier.weight(1f))
                Composer(state.draft, state.sending, onDraft, onSend)
            }
        }
    }
}

@Composable
private fun Messages(messages: List<ChatMessage>, modifier: Modifier) {
    if (messages.isEmpty()) {
        EmptyMessage(stringResource(R.string.chat_empty), modifier)
        return
    }
    // Upside down, so the list starts at the newest message and stays there
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        reverseLayout = true,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom)
    ) {
        items(messages.asReversed(), key = { it.id }) { Bubble(it) }
    }
}

/** Your own messages on the right, the other's on the left. */
@Composable
private fun Bubble(message: ChatMessage) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (message.mine) Alignment.End else Alignment.Start) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = if (message.mine) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Text(message.text, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
        Text(formatDateTime(message.sentAt, currentLocale()), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun Composer(draft: String, sending: Boolean, onDraft: (String) -> Unit, onSend: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = draft,
            onValueChange = onDraft,
            placeholder = { Text(stringResource(R.string.chat_hint)) },
            maxLines = 4,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onSend, enabled = !sending && draft.isNotBlank()) {
            Icon(Icons.AutoMirrored.Filled.Send, stringResource(R.string.action_send))
        }
    }
}
