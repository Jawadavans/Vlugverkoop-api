package nl.vlugverkoop.app.ui.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import nl.vlugverkoop.app.AppContainer
import nl.vlugverkoop.app.ui.auth.LoginScreen
import nl.vlugverkoop.app.ui.auth.LoginViewModel
import nl.vlugverkoop.app.ui.auth.RegisterScreen
import nl.vlugverkoop.app.ui.auth.RegisterViewModel

/** Logging in and creating an account. After that, AppRoot opens the app for that user by itself. */
fun EntryProviderScope<NavKey>.authEntries(container: AppContainer, backStack: NavBackStack<NavKey>) {
    entry<LoginKey> {
        val viewModel = viewModel { LoginViewModel(container.accounts) }
        val state by viewModel.state.collectAsStateWithLifecycle()
        LoginScreen(
            state = state,
            onEmail = viewModel::onEmail,
            onPassword = viewModel::onPassword,
            onLogin = viewModel::login,
            onRegister = { backStack.open(RegisterKey) },
            onBack = { backStack.back() }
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
