package nl.vlugverkoop.app.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.data.ListingRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.messageRes

/**
 * @property isOwn whether this is your own listing; then you can change and delete it.
 * @property deleted true once the listing is gone, so the screen can close.
 */
data class ListingDetailUiState(
    val listing: Loadable<Listing> = Loadable.Loading,
    val isOwn: Boolean = false,
    val busy: Boolean = false,
    val message: Int? = null,
    val deleted: Boolean = false
)

class ListingDetailViewModel(
    private val listings: ListingRepository,
    private val listingId: Int,
    private val userId: Int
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

    fun messageShown() = _state.update { it.copy(message = null) }

    private suspend fun load() {
        try {
            val listing = listings.get(listingId)
            _state.update { it.copy(listing = Loadable.Loaded(listing), isOwn = listing.seller.id == userId) }
        } catch (e: ApiException) {
            _state.update { it.copy(listing = Loadable.Failed(e.messageRes())) }
        }
    }
}
