package nl.vlugverkoop.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.ui.common.BusyButton
import nl.vlugverkoop.app.ui.common.FormField
import nl.vlugverkoop.app.ui.common.LoadableContent
import nl.vlugverkoop.app.ui.common.ScreenScaffold

@Composable
fun ProfileScreen(
    state: ProfileUiState,
    onRetry: () -> Unit,
    onDisplayName: (String) -> Unit,
    onSave: () -> Unit,
    onLogout: () -> Unit,
    onMessageShown: () -> Unit,
    onFavorites: () -> Unit = {},
    onSearches: () -> Unit = {}
) {
    ScreenScaffold(
        title = stringResource(R.string.tab_profile),
        message = state.message,
        onMessageShown = onMessageShown
    ) { modifier ->
        Column(modifier.fillMaxSize()) {
            Column(Modifier.weight(1f)) {
                LoadableContent(state.user, onRetry) { user ->
                    Column(
                        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(user.email)
                        FormField(state.displayName, onDisplayName, R.string.field_display_name,
                            error = state.nameError)
                        BusyButton(stringResource(R.string.action_save), state.busy, onSave)
                    }
                }
            }
            OutlinedButton(onClick = onFavorites, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.favorites_title))
            }
            OutlinedButton(onClick = onSearches, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.searches_title))
            }
            // Outside the loading part: logging out must work without a connection too
            OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text(stringResource(R.string.action_log_out))
            }
        }
    }
}
