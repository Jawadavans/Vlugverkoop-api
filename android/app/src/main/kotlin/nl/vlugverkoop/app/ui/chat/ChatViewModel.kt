package nl.vlugverkoop.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nl.vlugverkoop.app.data.ChatRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.ChatMessage
import nl.vlugverkoop.app.data.model.Conversation
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.messageRes

/** How long the app waits before it asks for new messages again. */
const val CHAT_POLL_MILLIS = 3_000L

private const val MAX_MESSAGE_LENGTH = 1000

/** @property offline asking for new messages fails now; what is shown may be old. */
data class ChatUiState(
    val conversation: Loadable<Conversation> = Loadable.Loading,
    val messages: List<ChatMessage> = emptyList(),
    val draft: String = "",
    val sending: Boolean = false,
    val offline: Boolean = false,
    val message: Int? = null
)

class ChatViewModel(private val chats: ChatRepository, private val conversationId: Int) : ViewModel() {
    private val _state = MutableStateFlow(ChatUiState())
    val state = _state.asStateFlow()

    // Only one fetch at a time, or the same messages would be added twice
    private val fetching = Mutex()

    /**
     * Keeps asking for new messages until it is cancelled. The screen runs this while it is
     * visible, so nothing happens in the background.
     */
    suspend fun poll() {
        while (true) {
            fetch()
            delay(CHAT_POLL_MILLIS)
        }
    }

    fun retry() {
        _state.update { it.copy(conversation = Loadable.Loading) }
        viewModelScope.launch { fetch() }
    }

    fun onDraft(text: String) = _state.update { it.copy(draft = text.take(MAX_MESSAGE_LENGTH)) }

    fun send() {
        val text = state.value.draft.trim()
        if (text.isEmpty() || state.value.sending) return
        _state.update { it.copy(sending = true, message = null) }
        viewModelScope.launch {
            try {
                chats.send(conversationId, text)
                _state.update { it.copy(sending = false, draft = "") }
                // Not added from the answer: fetching keeps the order and misses nothing
                fetch()
            } catch (e: ApiException) {
                _state.update { it.copy(sending = false, message = e.messageRes()) }
            }
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }

    private suspend fun fetch() = fetching.withLock {
        try {
            if (state.value.conversation !is Loadable.Loaded) {
                val conversation = chats.get(conversationId)
                _state.update { it.copy(conversation = Loadable.Loaded(conversation)) }
            }
            do {
                val new = chats.messages(conversationId, after = state.value.messages.lastOrNull()?.id ?: 0)
                _state.update { it.copy(messages = it.messages + new, offline = false) }
            } while (new.size == ChatRepository.PAGE)
        } catch (e: ApiException) {
            _state.update {
                if (it.conversation is Loadable.Loaded) it.copy(offline = true)
                else it.copy(conversation = Loadable.Failed(e.messageRes()))
            }
        }
    }
}
