package nl.vlugverkoop.app.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.data.ChatRepository
import nl.vlugverkoop.app.data.FavoriteRepository
import nl.vlugverkoop.app.data.ListingRepository
import nl.vlugverkoop.app.data.ReservationRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.PriceIndication
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.messageRes
import nl.vlugverkoop.app.ui.photo.uploadPhoto

/**
 * @property isOwn whether this is your own listing; then you can change and delete it.
 * @property price the price indication, loaded after the listing itself.
 * @property deleted true once the listing is gone, so the screen can close.
 * @property reservationId set after asking to reserve, so the screen can show the request.
 * @property conversationId set after "chat with seller", so the screen can show the chat.
 */
data class ListingDetailUiState(
    val listing: Loadable<Listing> = Loadable.Loading,
    val price: Loadable<PriceIndication> = Loadable.Loading,
    val isOwn: Boolean = false,
    val busy: Boolean = false,
    val message: Int? = null,
    val deleted: Boolean = false,
    val reservationId: Int? = null,
    val conversationId: Int? = null,
    /** Whether it is one of your favourites; null while that is not known. */
    val favorite: Boolean? = null
)

/** @param userId who is logged in; null for a guest, who has no listings and no favourites. */
class ListingDetailViewModel(
    private val listings: ListingRepository,
    private val reservations: ReservationRepository,
    private val favorites: FavoriteRepository,
    private val chats: ChatRepository,
    private val listingId: Int,
    private val userId: Int?
) : ViewModel() {
    private val _state = MutableStateFlow(ListingDetailUiState())
    val state = _state.asStateFlow()

    fun refresh() {
        // After an error, show the spinner again, so "Try again" visibly does something
        if (_state.value.listing is Loadable.Failed) {
            _state.update { it.copy(listing = Loadable.Loading) }
        }
        viewModelScope.launch { load() }
    }

    fun delete() {
        if (state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                listings.delete(listingId)
                _state.update { it.copy(busy = false, deleted = true) }
            } catch (e: ApiException) {
                _state.update { it.copy(busy = false, message = e.messageRes()) }
                // Show what the listing is like now, for example reserved
                load()
            }
        }
    }

    /** Asks the seller to reserve this vehicle for you. */
    fun reserve() {
        if (state.value.busy) return
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                val reservation = reservations.request(listingId)
                _state.update { it.copy(busy = false, reservationId = reservation.id) }
            } catch (e: ApiException) {
                // For example: you already asked, or someone else was accepted first
                _state.update { it.copy(busy = false, message = e.messageRes()) }
                load()
            }
        }
    }

    /** Opens your chat with the seller, starting one when there is none. */
    fun openChat() {
        if (state.value.busy) return
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                val conversation = chats.open(listingId)
                _state.update { it.copy(busy = false, conversationId = conversation.id) }
            } catch (e: ApiException) {
                _state.update { it.copy(busy = false, message = e.messageRes()) }
                load()
            }
        }
    }

    fun chatOpened() = _state.update { it.copy(conversationId = null) }

    /** @param read reads the chosen picture; done here, so it survives a rotation. */
    fun addPhoto(read: suspend () -> ByteArray?) {
        if (state.value.busy) return
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            val problem = listings.uploadPhoto(listingId, read)
            load()
            _state.update { it.copy(busy = false, message = problem) }
        }
    }

    fun deletePhoto(photoId: Int) {
        if (state.value.busy) return
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            val problem = try {
                listings.deletePhoto(listingId, photoId)
                null
            } catch (e: ApiException) {
                e.messageRes()
            }
            load()
            _state.update { it.copy(busy = false, message = problem) }
        }
    }

    fun toggleFavorite() {
        val favorite = state.value.favorite ?: return
        // Change the heart at once, and put it back when the server says no
        _state.update { it.copy(favorite = !favorite) }
        viewModelScope.launch {
            try {
                if (favorite) favorites.remove(listingId) else favorites.add(listingId)
            } catch (e: ApiException) {
                _state.update { it.copy(favorite = favorite, message = e.messageRes()) }
            }
        }
    }

    fun retryPrice() {
        val listing = (state.value.listing as? Loadable.Loaded)?.value ?: return
        _state.update { it.copy(price = Loadable.Loading) }
        viewModelScope.launch { loadPrice(listing) }
    }

    fun reservationOpened() = _state.update { it.copy(reservationId = null) }

    fun messageShown() = _state.update { it.copy(message = null) }

    private suspend fun load() {
        try {
            val listing = listings.get(listingId)
            _state.update { it.copy(listing = Loadable.Loaded(listing), isOwn = listing.seller.id == userId) }
            if (userId != null && listing.seller.id != userId) loadFavorite()
            loadPrice(listing)
        } catch (e: ApiException) {
            _state.update { it.copy(listing = Loadable.Failed(e.messageRes())) }
        }
    }

    private suspend fun loadPrice(listing: Listing) {
        val price = try {
            Loadable.Loaded(listings.priceIndication(listing.vehicle))
        } catch (e: ApiException) {
            Loadable.Failed(e.messageRes())
        }
        _state.update { it.copy(price = price) }
    }

    /** Only the heart depends on this, so when it fails the heart is simply not shown. */
    private suspend fun loadFavorite() {
        val favorite = try {
            favorites.all().any { it.id == listingId }
        } catch (e: ApiException) {
            null
        }
        _state.update { it.copy(favorite = favorite) }
    }
}
