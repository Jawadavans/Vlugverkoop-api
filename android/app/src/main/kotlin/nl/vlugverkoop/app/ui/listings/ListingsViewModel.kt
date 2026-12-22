package nl.vlugverkoop.app.ui.listings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.data.ListingRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.ListingFilter
import nl.vlugverkoop.app.data.model.VehicleType
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.messageRes
import nl.vlugverkoop.app.ui.common.parseDecimal

/** What is typed in the filters, and the result. */
data class ListingsUiState(
    val search: String = "",
    val type: VehicleType? = null,
    val minPrice: String = "",
    val maxPrice: String = "",
    val listings: Loadable<List<Listing>> = Loadable.Loading
)

class ListingsViewModel(private val repository: ListingRepository) : ViewModel() {
    private val _state = MutableStateFlow(ListingsUiState())
    val state = _state.asStateFlow()

    private var loading: Job? = null

    fun onSearch(value: String) = _state.update { it.copy(search = value) }
    fun onMinPrice(value: String) = _state.update { it.copy(minPrice = value) }
    fun onMaxPrice(value: String) = _state.update { it.copy(maxPrice = value) }

    fun onType(type: VehicleType?) {
        _state.update { it.copy(type = type) }
        refresh()
    }

    /** Asks the server again with the current filters. An older, slower answer is thrown away. */
    fun refresh() {
        loading?.cancel()
        val filter = with(state.value) {
            ListingFilter(search, type, parseDecimal(minPrice), parseDecimal(maxPrice))
        }
        // Keep showing the old list while refreshing; a spinner only when there is nothing yet
        if (state.value.listings !is Loadable.Loaded) {
            _state.update { it.copy(listings = Loadable.Loading) }
        }
        loading = viewModelScope.launch {
            val result = try {
                Loadable.Loaded(repository.search(filter))
            } catch (e: ApiException) {
                Loadable.Failed(e.messageRes())
            }
            _state.update { it.copy(listings = result) }
        }
    }
}
