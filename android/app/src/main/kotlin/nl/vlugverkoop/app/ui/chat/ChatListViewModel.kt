package nl.vlugverkoop.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.data.ChatRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.Conversation
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.messageRes

class ChatListViewModel(private val chats: ChatRepository) : ViewModel() {
    private val _state = MutableStateFlow<Loadable<List<Conversation>>>(Loadable.Loading)
    val state = _state.asStateFlow()

    fun refresh() {
        if (_state.value !is Loadable.Loaded) _state.value = Loadable.Loading
        viewModelScope.launch {
            _state.value = try {
                Loadable.Loaded(chats.all())
            } catch (e: ApiException) {
                Loadable.Failed(e.messageRes())
            }
        }
    }
}
