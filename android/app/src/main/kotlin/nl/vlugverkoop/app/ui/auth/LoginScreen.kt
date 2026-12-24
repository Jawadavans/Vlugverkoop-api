package nl.vlugverkoop.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.ui.common.BusyButton
import nl.vlugverkoop.app.ui.common.FormField
import nl.vlugverkoop.app.ui.common.ScreenScaffold

@Composable
fun LoginScreen(
    state: LoginUiState,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onLogin: () -> Unit,
    onRegister: () -> Unit,
    onBack: () -> Unit = {}
) {
    ScreenScaffold(title = stringResource(R.string.login_title), onBack = onBack) { modifier ->
        Column(
            modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.login_intro), style = MaterialTheme.typography.bodyLarge)
            FormField(state.email, onEmail, R.string.field_email, keyboardType = KeyboardType.Email)
            FormField(
                state.password,
                onPassword,
                R.string.field_password,
                secret = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onLogin() })
            )
            state.message?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            BusyButton(stringResource(R.string.action_log_in), state.busy, onLogin)
            TextButton(onClick = onRegister) { Text(stringResource(R.string.login_no_account)) }
        }
    }
}
