package nl.vlugverkoop.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.AccountRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.ui.common.messageRes

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val busy: Boolean = false,
    val message: Int? = null
) {
    // Without this, toString() would print the password
    override fun toString(): String = "LoginUiState(busy=$busy)"
}

class LoginViewModel(private val accounts: AccountRepository) : ViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state = _state.asStateFlow()

    fun onEmail(value: String) = _state.update { it.copy(email = value, message = null) }
    fun onPassword(value: String) = _state.update { it.copy(password = value, message = null) }

    fun login() {
        val current = state.value
        if (current.busy) return
        if (current.email.isBlank() || current.password.isEmpty()) {
            _state.update { it.copy(message = R.string.validation_login) }
            return
        }
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                // On success the session is saved, and the app moves on by itself
                accounts.login(current.email, current.password)
                _state.update { it.copy(busy = false) }
            } catch (e: ApiException) {
                val message = if (e.status == 401) R.string.error_wrong_login else e.messageRes()
                _state.update { it.copy(busy = false, message = message) }
            }
        }
    }
}
