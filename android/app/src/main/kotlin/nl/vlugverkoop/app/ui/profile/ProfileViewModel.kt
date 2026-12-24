package nl.vlugverkoop.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.AccountRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.User
import nl.vlugverkoop.app.ui.auth.displayNameError
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.messageRes

data class ProfileUiState(
    val user: Loadable<User> = Loadable.Loading,
    val displayName: String = "",
    val nameError: Int? = null,
    val busy: Boolean = false,
    val message: Int? = null
)

class ProfileViewModel(private val accounts: AccountRepository) : ViewModel() {
    private val _state = MutableStateFlow(ProfileUiState())
    val state = _state.asStateFlow()

    fun refresh() {
        if (_state.value.user is Loadable.Failed) {
            _state.update { it.copy(user = Loadable.Loading) }
        }
        viewModelScope.launch {
            try {
                val user = accounts.me()
                _state.update {
                    // This also runs after rotating: keep a name that is half typed
                    val name = if (it.user is Loadable.Loaded) it.displayName else user.displayName
                    it.copy(user = Loadable.Loaded(user), displayName = name)
                }
            } catch (e: ApiException) {
                _state.update { it.copy(user = Loadable.Failed(e.messageRes())) }
            }
        }
    }

    fun onDisplayName(value: String) = _state.update { it.copy(displayName = value, nameError = null) }

    fun messageShown() = _state.update { it.copy(message = null) }

    fun save() {
        val name = state.value.displayName
        val error = displayNameError(name)
        if (error != null) {
            _state.update { it.copy(nameError = error) }
            return
        }
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                val user = accounts.updateName(name)
                _state.update {
                    it.copy(
                        user = Loadable.Loaded(user),
                        displayName = user.displayName,
                        busy = false,
                        message = R.string.profile_saved
                    )
                }
            } catch (e: ApiException) {
                _state.update { it.copy(busy = false, message = e.messageRes()) }
            }
        }
    }

    fun logout() {
        viewModelScope.launch { accounts.logout() }
    }
}
