package nl.vlugverkoop.app.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.Conversation
import nl.vlugverkoop.app.ui.common.EmptyMessage
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.LoadableContent
import nl.vlugverkoop.app.ui.common.ScreenScaffold
import nl.vlugverkoop.app.ui.common.currentLocale
import nl.vlugverkoop.app.ui.common.formatDateTime

@Composable
fun ChatListScreen(
    state: Loadable<List<Conversation>>,
    onRetry: () -> Unit,
    onOpen: (Int) -> Unit
) {
    ScreenScaffold(title = stringResource(R.string.chats_title)) { modifier ->
        LoadableContent(state, onRetry, modifier) { conversations ->
            if (conversations.isEmpty()) {
                EmptyMessage(stringResource(R.string.chats_empty))
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(conversations, key = { it.id }) { ConversationCard(it, onClick = { onOpen(it.id) }) }
                }
            }
        }
    }
}

@Composable
private fun ConversationCard(conversation: Conversation, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(conversation.otherName, style = MaterialTheme.typography.titleMedium)
            Text(conversation.vehicleName, style = MaterialTheme.typography.labelLarge)
            conversation.lastMessage?.let { last ->
                Text(
                    if (last.mine) stringResource(R.string.chats_your_message, last.text) else last.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(formatDateTime(last.sentAt, currentLocale()), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
