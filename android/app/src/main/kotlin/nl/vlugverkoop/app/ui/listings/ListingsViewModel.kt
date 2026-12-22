package nl.vlugverkoop.app.ui.listings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.ListingRepository
import nl.vlugverkoop.app.data.location.GeoPoint
import nl.vlugverkoop.app.data.model.DistrictChoice
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.ListingFilter
import nl.vlugverkoop.app.data.model.VehicleType
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.messageRes
import nl.vlugverkoop.app.ui.common.parseDecimal

/** Where distances are measured from: the phone, or the centre of a district. */
data class Origin(val point: GeoPoint, val district: DistrictChoice? = null)

/** What is typed in the filters, and the result. */
data class ListingsUiState(
    val search: String = "",
    val type: VehicleType? = null,
    val minPrice: String = "",
    val maxPrice: String = "",
    val listings: Loadable<List<Listing>> = Loadable.Loading,
    val showDistance: Boolean = false,
    val origin: Origin? = null,
    val maxDistanceKm: Int? = null,
    /** To pick from when there is no location; loaded when the distance filter opens. */
    val districts: List<DistrictChoice> = emptyList(),
    val locating: Boolean = false,
    val showMap: Boolean = false,
    /** The district tapped on the map. */
    val selectedDistrict: Pair<String, String>? = null,
    val message: Int? = null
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

    /** Opens the distance filter, or closes it and stops filtering on distance. */
    fun toggleDistance() {
        val open = !state.value.showDistance
        _state.update { it.copy(showDistance = open, origin = null, maxDistanceKm = null) }
        if (open) loadDistricts() else refresh()
    }

    private fun loadDistricts() {
        viewModelScope.launch {
            try {
                val districts = repository.districts()
                _state.update { it.copy(districts = districts) }
            } catch (e: ApiException) {
                _state.update { it.copy(message = e.messageRes()) }
            }
        }
    }

    /** @param find asks the phone where it is; gives null when that is not allowed or possible. */
    fun useMyLocation(find: suspend () -> GeoPoint?) {
        if (state.value.locating) return
        _state.update { it.copy(locating = true, message = null) }
        viewModelScope.launch {
            val point = find()
            if (point == null) {
                _state.update { it.copy(locating = false, message = R.string.error_no_location) }
            } else {
                _state.update { it.copy(locating = false, origin = Origin(point)) }
                refresh()
            }
        }
    }

    fun onDistrict(district: DistrictChoice) {
        val centre = GeoPoint(district.centerLatitude, district.centerLongitude)
        _state.update { it.copy(origin = Origin(centre, district)) }
        refresh()
    }

    fun onMaxDistance(km: Int?) {
        _state.update { it.copy(maxDistanceKm = km) }
        refresh()
    }

    fun toggleMap() = _state.update { it.copy(showMap = !it.showMap, selectedDistrict = null) }

    fun onSelectDistrict(name: String, city: String) = _state.update { it.copy(selectedDistrict = name to city) }

    fun messageShown() = _state.update { it.copy(message = null) }

    /** Asks the server again with the current filters. An older, slower answer is thrown away. */
    fun refresh() {
        loading?.cancel()
        val filter = with(state.value) {
            ListingFilter(
                search, type, parseDecimal(minPrice), parseDecimal(maxPrice), origin?.point, maxDistanceKm
            )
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
