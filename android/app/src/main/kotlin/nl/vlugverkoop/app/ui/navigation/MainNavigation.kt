package nl.vlugverkoop.app.ui.navigation

import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import nl.vlugverkoop.app.AppContainer
import nl.vlugverkoop.app.data.location.currentLocation
import nl.vlugverkoop.app.data.model.Role
import nl.vlugverkoop.app.ui.review.ReportScreen
import nl.vlugverkoop.app.ui.review.ReportViewModel
import nl.vlugverkoop.app.ui.review.ReviewSection
import nl.vlugverkoop.app.ui.review.ReviewViewModel
import nl.vlugverkoop.app.ui.review.SellerScreen
import nl.vlugverkoop.app.ui.review.SellerViewModel
import nl.vlugverkoop.app.data.model.SavedSearch
import nl.vlugverkoop.app.ui.account.FavoritesScreen
import nl.vlugverkoop.app.ui.chat.ChatListScreen
import nl.vlugverkoop.app.ui.chat.ChatListViewModel
import nl.vlugverkoop.app.ui.chat.ChatScreen
import nl.vlugverkoop.app.ui.chat.ChatViewModel
import nl.vlugverkoop.app.ui.chat.LiveLocationBar
import nl.vlugverkoop.app.ui.chat.LiveLocationViewModel
import nl.vlugverkoop.app.ui.map.LocationMap
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.ui.account.FavoritesViewModel
import nl.vlugverkoop.app.ui.account.SearchesScreen
import nl.vlugverkoop.app.ui.account.SearchesViewModel
import nl.vlugverkoop.app.ui.common.askingForLocation
import nl.vlugverkoop.app.ui.listings.DistanceActions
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
import nl.vlugverkoop.app.ui.photo.CameraScreen
import nl.vlugverkoop.app.ui.photo.CameraViewModel
import nl.vlugverkoop.app.ui.photo.preparePhoto
import nl.vlugverkoop.app.ui.profile.ProfileScreen
import nl.vlugverkoop.app.ui.profile.ProfileViewModel
import nl.vlugverkoop.app.ui.reservations.ReservationDetailScreen
import nl.vlugverkoop.app.ui.reservations.ReservationDetailViewModel
import nl.vlugverkoop.app.ui.reservations.ReservationsScreen
import nl.vlugverkoop.app.ui.reservations.ReservationsViewModel

/** The tabs at the bottom. */
private enum class Tab(val key: NavKey, @param:StringRes val label: Int, val icon: ImageVector) {
    BROWSE(BrowseKey, R.string.tab_browse, Icons.Filled.Search),
    MINE(MyListingsKey, R.string.nav_my_listings, Icons.AutoMirrored.Filled.List),
    RESERVATIONS(ReservationsKey, R.string.nav_reservations, Icons.Filled.DateRange),
    CHATS(ChatListKey, R.string.tab_chats, Icons.Filled.Email),
    PROFILE(ProfileKey, R.string.tab_profile, Icons.Filled.Person),
    LOGIN(LoginKey, R.string.action_log_in, Icons.Filled.Person)
}

private val USER_TABS = listOf(Tab.BROWSE, Tab.MINE, Tab.RESERVATIONS, Tab.CHATS, Tab.PROFILE)
private val GUEST_TABS = listOf(Tab.BROWSE, Tab.LOGIN)

/**
 * The screens of the app.
 *
 * @param session null for a guest, who can see all listings but has to log in to do something.
 */
@Composable
fun MainNavigation(container: AppContainer, session: Session?) {
    val backStack = rememberNavBackStack(BrowseKey)
    // A saved search on its way from "Saved searches" to the list
    val searchToRun = remember { mutableStateOf<SavedSearch?>(null) }
    val tabs = if (session == null) GUEST_TABS else USER_TABS
    val onTab = tabs.any { it.key == backStack.lastOrNull() }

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
            entryProvider = entries(container, session, backStack, searchToRun)
        )
        if (onTab) {
            NavigationBar {
                tabs.forEach { tab ->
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
private fun entries(
    container: AppContainer,
    session: Session?,
    backStack: NavBackStack<NavKey>,
    searchToRun: MutableState<SavedSearch?>
) =
    entryProvider<NavKey> {
        authEntries(container, backStack)
        entry<BrowseKey> {
            val viewModel = viewModel {
                ListingsViewModel(container.listings, container.searches, container.settings)
            }
            val state by viewModel.state.collectAsStateWithLifecycle()
            // Again every time the screen comes back, for example after placing a listing
            LaunchedEffect(Unit) {
                val saved = searchToRun.value
                searchToRun.value = null
                if (saved != null) viewModel.run(saved) else viewModel.refresh()
            }
            val context = LocalContext.current.applicationContext
            val useLocation = askingForLocation { viewModel.useMyLocation { currentLocation(context) } }
            LaunchedEffect(state.needsLocation) {
                if (state.needsLocation) {
                    viewModel.locationRequested()
                    useLocation()
                }
            }
            ListingsScreen(
                state = state,
                onSearch = viewModel::onSearch,
                onType = viewModel::onType,
                onMinPrice = viewModel::onMinPrice,
                onMaxPrice = viewModel::onMaxPrice,
                onApply = viewModel::refresh,
                onOpen = { backStack.open(DetailKey(it)) },
                distance = DistanceActions(
                    onToggle = viewModel::toggleDistance,
                    onMyLocation = useLocation,
                    onDistrict = viewModel::onDistrict,
                    onMaxDistance = viewModel::onMaxDistance
                ),
                onToggleMap = viewModel::toggleMap,
                onSelectDistrict = viewModel::onSelectDistrict,
                onMessageShown = viewModel::messageShown,
                onSaveSearch = viewModel::saveSearch,
                onShowList = viewModel::showList,
                isGuest = session == null
            )
        }
        entry<FavoritesKey> {
            val viewModel = viewModel { FavoritesViewModel(container.favorites) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { viewModel.refresh() }
            FavoritesScreen(
                state = state,
                onBack = { backStack.back() },
                onRetry = viewModel::refresh,
                onOpen = { backStack.open(DetailKey(it)) }
            )
        }
        entry<SearchesKey> {
            val viewModel = viewModel { SearchesViewModel(container.searches) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { viewModel.refresh() }
            SearchesScreen(
                state = state,
                onBack = { backStack.back() },
                onRetry = viewModel::refresh,
                onRun = {
                    searchToRun.value = it
                    backStack.switchTo(BrowseKey)
                },
                onDelete = viewModel::delete,
                onMessageShown = viewModel::messageShown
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
                onMessageShown = viewModel::messageShown,
                onFavorites = { backStack.open(FavoritesKey) },
                onSearches = { backStack.open(SearchesKey) }
            )
        }
        entry<DetailKey> { key ->
            val viewModel = viewModel {
                ListingDetailViewModel(
                    container.listings, container.reservations, container.favorites, container.chats,
                    key.listingId, session?.userId
                )
            }
            val state by viewModel.state.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { viewModel.refresh() }
            val context = LocalContext.current.applicationContext
            LaunchedEffect(state.deleted) {
                if (state.deleted) backStack.back()
            }
            LaunchedEffect(state.reservationId) {
                val id = state.reservationId ?: return@LaunchedEffect
                viewModel.reservationOpened()
                backStack.open(ReservationKey(id))
            }
            LaunchedEffect(state.conversationId) {
                val id = state.conversationId ?: return@LaunchedEffect
                viewModel.chatOpened()
                backStack.open(ChatKey(id))
            }
            ListingDetailScreen(
                state = state,
                onBack = { backStack.back() },
                onRetry = viewModel::refresh,
                onEdit = { backStack.open(FormKey(key.listingId)) },
                onDelete = viewModel::delete,
                onReserve = viewModel::reserve,
                onMessageShown = viewModel::messageShown,
                onTakePhoto = { backStack.open(CameraKey(key.listingId)) },
                onPickPhoto = { uri -> viewModel.addPhoto { preparePhoto(context, uri) } },
                onDeletePhoto = viewModel::deletePhoto,
                onToggleFavorite = viewModel::toggleFavorite,
                onOpenSeller = { backStack.open(SellerKey(it)) },
                onReport = { backStack.open(ReportKey(listingId = key.listingId)) },
                onChat = viewModel::openChat,
                onRetryPrice = viewModel::retryPrice,
                isGuest = session == null,
                onLogin = { backStack.open(LoginKey) }
            )
        }
        entry<ChatListKey> {
            val viewModel = viewModel { ChatListViewModel(container.chats) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            // Also when the app comes back from the background: there may be new messages
            LifecycleResumeEffect(Unit) {
                viewModel.refresh()
                onPauseOrDispose {}
            }
            ChatListScreen(
                state = state,
                onRetry = viewModel::refresh,
                onOpen = { backStack.open(ChatKey(it)) }
            )
        }
        entry<ChatKey> { key ->
            val viewModel = viewModel { ChatViewModel(container.chats, key.conversationId) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            val live = viewModel {
                LiveLocationViewModel(container.liveLocations, key.conversationId, container.appScope)
            }
            val liveState by live.state.collectAsStateWithLifecycle()
            val context = LocalContext.current.applicationContext
            // Only while this screen is visible: leaving it or the app stops the polling
            val owner = LocalLifecycleOwner.current
            LaunchedEffect(owner) {
                owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    launch { viewModel.poll() }
                    launch { live.watch() }
                    launch { live.sendPositions { currentLocation(context) } }
                }
            }
            // Leaving the chat or the app also stops sharing your location; turning the phone does not
            val activity = LocalActivity.current
            LifecycleStartEffect(live) {
                onStopOrDispose {
                    if (activity?.isChangingConfigurations != true) live.stop()
                }
            }
            val share = askingForLocation { live.start { currentLocation(context) } }
            ChatScreen(
                state = state,
                onBack = { backStack.back() },
                onRetry = viewModel::retry,
                onDraft = viewModel::onDraft,
                onSend = viewModel::send,
                onOpenListing = { backStack.open(DetailKey(it)) },
                onMessageShown = {
                    viewModel.messageShown()
                    live.messageShown()
                },
                locationMessage = liveState.message,
                location = { conversation ->
                    LiveLocationBar(
                        state = liveState,
                        otherName = conversation.otherName,
                        onShare = share,
                        onStop = live::stop,
                        map = { latitude, longitude ->
                            LocationMap(latitude, longitude, Modifier.fillMaxWidth().height(220.dp))
                        }
                    )
                }
            )
        }
        entry<CameraKey> { key ->
            val viewModel = viewModel { CameraViewModel(container.listings, key.listingId) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            val context = LocalContext.current.applicationContext
            LaunchedEffect(state.done) {
                if (state.done) backStack.back()
            }
            CameraScreen(
                state = state,
                onPhoto = { uri -> viewModel.upload { preparePhoto(context, uri) } },
                onFailed = viewModel::captureFailed,
                onBack = { backStack.back() },
                onMessageShown = viewModel::messageShown
            )
        }
        entry<SellerKey> { key ->
            val viewModel = viewModel { SellerViewModel(container.reviews, key.userId) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { viewModel.refresh() }
            SellerScreen(
                state = state,
                canReport = session != null && key.userId != session.userId,
                onBack = { backStack.back() },
                onRetry = viewModel::refresh,
                onReport = { backStack.open(ReportKey(userId = key.userId)) }
            )
        }
        entry<ReportKey> { key ->
            val viewModel = viewModel { ReportViewModel(container.reviews, key.listingId, key.userId) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            ReportScreen(
                state = state,
                isListing = key.listingId != null,
                onBack = { backStack.back() },
                onReason = viewModel::onReason,
                onDetails = viewModel::onDetails,
                onSend = viewModel::send
            )
        }
        entry<ReservationsKey> {
            val viewModel = viewModel { ReservationsViewModel(container.reservations) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            // Also when the app comes back from the background: the other side may have answered
            LifecycleResumeEffect(Unit) {
                viewModel.refresh()
                onPauseOrDispose {}
            }
            ReservationsScreen(
                state = state,
                onRole = viewModel::onRole,
                onRefresh = viewModel::refresh,
                onOpen = { backStack.open(ReservationKey(it)) }
            )
        }
        entry<ReservationKey> { key ->
            val viewModel = viewModel { ReservationDetailViewModel(container.reservations, key.reservationId) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            LifecycleResumeEffect(Unit) {
                viewModel.refresh()
                onPauseOrDispose {}
            }
            ReservationDetailScreen(
                state = state,
                onBack = { backStack.back() },
                onRetry = viewModel::refresh,
                onAction = viewModel::perform,
                onOpenListing = { backStack.open(DetailKey(it)) },
                onMessageShown = viewModel::messageShown,
                review = { reservation ->
                    val reviews = viewModel { ReviewViewModel(container.reviews, key.reservationId) }
                    val reviewState by reviews.state.collectAsStateWithLifecycle()
                    LaunchedEffect(Unit) { reviews.refresh() }
                    ReviewSection(
                        state = reviewState,
                        isBuyer = reservation.yourRole == Role.BUYER,
                        onRating = reviews::onRating,
                        onText = reviews::onText,
                        onSend = reviews::send,
                        onRetry = reviews::refresh
                    )
                }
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
                // Straight on to the form of that listing, on top of it
                if (state.changePrice) backStack.open(FormKey(id))
            }
            val context = LocalContext.current.applicationContext
            val useLocation = askingForLocation { viewModel.useLocation { currentLocation(context) } }
            ListingFormScreen(
                state = state,
                isNew = key.listingId == null,
                onBack = { backStack.back() },
                onRetry = viewModel::load,
                onChange = viewModel::onChange,
                onSave = viewModel::save,
                onMessageShown = viewModel::messageShown,
                onUseLocation = useLocation,
                onDone = viewModel::done,
                onRetryPrice = viewModel::loadPrice,
                onPlate = viewModel::onPlate,
                onLookUpPlate = viewModel::lookUpPlate
            )
        }
    }
