package nl.vlugverkoop.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.ui.common.BusyButton
import nl.vlugverkoop.app.ui.common.FormField
import nl.vlugverkoop.app.ui.common.ScreenScaffold

@Composable
fun RegisterScreen(
    state: RegisterUiState,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onDisplayName: (String) -> Unit,
    onRegister: () -> Unit,
    onBack: () -> Unit
) {
    ScreenScaffold(title = stringResource(R.string.register_title), onBack = onBack) { modifier ->
        Column(
            modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FormField(
                state.email, onEmail, R.string.field_email,
                error = state.emailError, keyboardType = KeyboardType.Email
            )
            FormField(
                state.password, onPassword, R.string.field_password,
                error = state.passwordError, keyboardType = KeyboardType.Password, secret = true
            )
            FormField(state.displayName, onDisplayName, R.string.field_display_name, error = state.nameError)
            state.message?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            BusyButton(stringResource(R.string.action_register), state.busy, onRegister)
        }
    }
}
