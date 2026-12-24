package nl.vlugverkoop.app.ui.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/* Every screen of the app is a key on the back stack. Serializable, so it survives rotation. */

@Serializable
data object LoginKey : NavKey

@Serializable
data object RegisterKey : NavKey

@Serializable
data object BrowseKey : NavKey

@Serializable
data object MyListingsKey : NavKey

@Serializable
data object ProfileKey : NavKey

@Serializable
data object ReservationsKey : NavKey

@Serializable
data object ChatListKey : NavKey

@Serializable
data class ChatKey(val conversationId: Int) : NavKey

@Serializable
data object FavoritesKey : NavKey

@Serializable
data object SearchesKey : NavKey

@Serializable
data class ReservationKey(val reservationId: Int) : NavKey

@Serializable
data class SellerKey(val userId: Int) : NavKey

/** Exactly one of the two is filled. */
@Serializable
data class ReportKey(val listingId: Int? = null, val userId: Int? = null) : NavKey

@Serializable
data class DetailKey(val listingId: Int) : NavKey

@Serializable
data class CameraKey(val listingId: Int) : NavKey

/** @property listingId null to place a new listing. */
@Serializable
data class FormKey(val listingId: Int? = null) : NavKey

/** Goes back, but never removes the last screen: a quick double tap must not empty the stack. */
fun NavBackStack<NavKey>.back() {
    if (size > 1) removeLastOrNull()
}

/** Opens a screen, unless it is already on top (a double tap). */
fun NavBackStack<NavKey>.open(key: NavKey) {
    if (lastOrNull() != key) add(key)
}
