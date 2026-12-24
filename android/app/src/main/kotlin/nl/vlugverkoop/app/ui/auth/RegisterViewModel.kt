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

data class RegisterUiState(
    val email: String = "",
    val password: String = "",
    val displayName: String = "",
    val emailError: Int? = null,
    val passwordError: Int? = null,
    val nameError: Int? = null,
    val busy: Boolean = false,
    val message: Int? = null
) {
    override fun toString(): String = "RegisterUiState(busy=$busy)"
}

class RegisterViewModel(private val accounts: AccountRepository) : ViewModel() {
    private val _state = MutableStateFlow(RegisterUiState())
    val state = _state.asStateFlow()

    fun onEmail(value: String) = _state.update { it.copy(email = value, emailError = null) }
    fun onPassword(value: String) = _state.update { it.copy(password = value, passwordError = null) }
    fun onDisplayName(value: String) = _state.update { it.copy(displayName = value, nameError = null) }

    fun register() {
        val current = state.value
        if (current.busy) return
        val checked = current.copy(
            emailError = emailError(current.email),
            passwordError = passwordError(current.password),
            nameError = displayNameError(current.displayName),
            message = null
        )
        val valid = checked.emailError == null && checked.passwordError == null && checked.nameError == null
        _state.value = checked.copy(busy = valid)
        if (!valid) return

        viewModelScope.launch {
            try {
                accounts.register(current.email, current.password, current.displayName)
                _state.update { it.copy(busy = false) }
            } catch (e: ApiException) {
                // 409 on registering has one meaning: the address is taken
                val message = if (e.status == 409) R.string.error_email_taken else e.messageRes()
                _state.update { it.copy(busy = false, message = message) }
            }
        }
    }
}
