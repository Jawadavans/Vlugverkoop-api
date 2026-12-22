package nl.vlugverkoop.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import nl.vlugverkoop.app.AppContainer
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.session.Session
import nl.vlugverkoop.app.ui.detail.ListingDetailScreen
import nl.vlugverkoop.app.ui.detail.ListingDetailViewModel
import nl.vlugverkoop.app.ui.form.ListingFormScreen
import nl.vlugverkoop.app.ui.form.ListingFormViewModel
import nl.vlugverkoop.app.ui.listings.ListingsScreen
import nl.vlugverkoop.app.ui.listings.ListingsViewModel
import nl.vlugverkoop.app.ui.listings.MyListingsScreen
import nl.vlugverkoop.app.ui.listings.MyListingsViewModel
import nl.vlugverkoop.app.ui.profile.ProfileScreen
import nl.vlugverkoop.app.ui.profile.ProfileViewModel

/** The tabs at the bottom. */
private enum class Tab(val key: NavKey, @param:StringRes val label: Int, val icon: ImageVector) {
    BROWSE(BrowseKey, R.string.tab_browse, Icons.Filled.Search),
    MINE(MyListingsKey, R.string.tab_my_listings, Icons.AutoMirrored.Filled.List),
    PROFILE(ProfileKey, R.string.tab_profile, Icons.Filled.Person)
}

/** The screens for someone who is logged in. */
@Composable
fun MainNavigation(container: AppContainer, session: Session) {
    val backStack = rememberNavBackStack(BrowseKey)
    val onTab = Tab.entries.any { it.key == backStack.lastOrNull() }

    // The keyboard pushes everything up, the tab bar included
    Column(Modifier.imePadding()) {
        NavDisplay(
            backStack = backStack,
            // The bar below takes the space of the system buttons, so the screen must not do it again
            modifier = Modifier
                .weight(1f)
                .then(if (onTab) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier),
            onBack = { backStack.back() },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator()
            ),
            entryProvider = entries(container, session, backStack)
        )
        if (onTab) {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = backStack.lastOrNull() == tab.key,
                        onClick = { backStack.switchTo(tab.key) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(stringResource(tab.label)) }
                    )
                }
            }
        }
    }
}

/** A tab starts a new stack. Back from another tab returns to the first one, then leaves the app. */
private fun NavBackStack<NavKey>.switchTo(key: NavKey) {
    if (lastOrNull() == key) return
    while (size > 1) removeLastOrNull()
    if (first() != key) add(key)
}

/** Connects each screen to its ViewModel. The screens themselves only get state and callbacks. */
private fun entries(container: AppContainer, session: Session, backStack: NavBackStack<NavKey>) =
    entryProvider<NavKey> {
        entry<BrowseKey> {
            val viewModel = viewModel { ListingsViewModel(container.listings) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            // Again every time the screen comes back, for example after placing a listing
            LaunchedEffect(Unit) { viewModel.refresh() }
            ListingsScreen(
                state = state,
                onSearch = viewModel::onSearch,
                onType = viewModel::onType,
                onMinPrice = viewModel::onMinPrice,
                onMaxPrice = viewModel::onMaxPrice,
                onApply = viewModel::refresh,
                onOpen = { backStack.open(DetailKey(it)) }
            )
        }
        entry<MyListingsKey> {
            val viewModel = viewModel { MyListingsViewModel(container.listings) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { viewModel.refresh() }
            MyListingsScreen(
                state = state,
                onRetry = viewModel::refresh,
                onOpen = { backStack.open(DetailKey(it)) },
                onNew = { backStack.open(FormKey()) }
            )
        }
        entry<ProfileKey> {
            val viewModel = viewModel { ProfileViewModel(container.accounts) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { viewModel.refresh() }
            ProfileScreen(
                state = state,
                onRetry = viewModel::refresh,
                onDisplayName = viewModel::onDisplayName,
                onSave = viewModel::save,
                onLogout = viewModel::logout,
                onMessageShown = viewModel::messageShown
            )
        }
        entry<DetailKey> { key ->
            val viewModel = viewModel {
                ListingDetailViewModel(container.listings, key.listingId, session.userId)
            }
            val state by viewModel.state.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { viewModel.refresh() }
            LaunchedEffect(state.deleted) {
                if (state.deleted) backStack.back()
            }
            ListingDetailScreen(
                state = state,
                onBack = { backStack.back() },
                onRetry = viewModel::refresh,
                onEdit = { backStack.open(FormKey(key.listingId)) },
                onDelete = viewModel::delete,
                onMessageShown = viewModel::messageShown
            )
        }
        entry<FormKey> { key ->
            val viewModel = viewModel { ListingFormViewModel(container.listings, key.listingId) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            LaunchedEffect(state.savedId) {
                val id = state.savedId ?: return@LaunchedEffect
                backStack.back()
                // A new listing: show it. A changed one is already underneath
                if (key.listingId == null) backStack.open(DetailKey(id))
            }
            ListingFormScreen(
                state = state,
                isNew = key.listingId == null,
                onBack = { backStack.back() },
                onRetry = viewModel::load,
                onChange = viewModel::onChange,
                onSave = viewModel::save,
                onMessageShown = viewModel::messageShown
            )
        }
    }
