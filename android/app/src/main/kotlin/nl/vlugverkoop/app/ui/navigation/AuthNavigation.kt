package nl.vlugverkoop.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import nl.vlugverkoop.app.AppContainer
import nl.vlugverkoop.app.ui.auth.LoginScreen
import nl.vlugverkoop.app.ui.auth.LoginViewModel
import nl.vlugverkoop.app.ui.auth.RegisterScreen
import nl.vlugverkoop.app.ui.auth.RegisterViewModel

/** The screens for someone who is not logged in. */
@Composable
fun AuthNavigation(container: AppContainer) {
    val backStack = rememberNavBackStack(LoginKey)
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.back() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        entryProvider = entryProvider {
            entry<LoginKey> {
                val viewModel = viewModel { LoginViewModel(container.accounts) }
                val state by viewModel.state.collectAsStateWithLifecycle()
                LoginScreen(
                    state = state,
                    onEmail = viewModel::onEmail,
                    onPassword = viewModel::onPassword,
                    onLogin = viewModel::login,
                    onRegister = { backStack.open(RegisterKey) }
                )
            }
            entry<RegisterKey> {
                val viewModel = viewModel { RegisterViewModel(container.accounts) }
                val state by viewModel.state.collectAsStateWithLifecycle()
                RegisterScreen(
                    state = state,
                    onEmail = viewModel::onEmail,
                    onPassword = viewModel::onPassword,
                    onDisplayName = viewModel::onDisplayName,
                    onRegister = viewModel::register,
                    onBack = { backStack.back() }
                )
            }
        }
    )
}
