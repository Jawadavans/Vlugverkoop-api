package nl.vlugverkoop.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import kotlinx.coroutines.flow.map
import nl.vlugverkoop.app.AppContainer
import nl.vlugverkoop.app.data.session.Session
import nl.vlugverkoop.app.ui.navigation.MainNavigation

/** Whether someone is logged in. At the very start this is not known yet. */
private sealed interface AuthState {
    data object Unknown : AuthState

    /** @property session null for a guest: someone who looks around without logging in. */
    class Known(val session: Session?) : AuthState
}

/**
 * Shows the app for the stored session, or for a guest when there is none. When the server
 * refuses the token, the session is removed and this goes back to the guest screens by itself.
 */
@Composable
fun AppRoot(container: AppContainer) {
    val states = remember(container) {
        container.accounts.session.map { session -> AuthState.Known(session) }
    }
    val state by states.collectAsStateWithLifecycle<AuthState>(AuthState.Unknown)

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (val current = state) {
            AuthState.Unknown -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            // Each user gets new screens and ViewModels, so nothing of the previous one is left
            is AuthState.Known -> key(current.session?.userId) {
                val owner = rememberViewModelStoreOwner()
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                    MainNavigation(container, current.session)
                }
            }
        }
    }
}
