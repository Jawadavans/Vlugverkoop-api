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
import nl.vlugverkoop.app.data.SavedSearchRepository
import nl.vlugverkoop.app.data.SettingsStore
import nl.vlugverkoop.app.data.model.SavedSearch
import nl.vlugverkoop.app.data.model.SavedSearchRequest
import nl.vlugverkoop.app.ui.common.asInput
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
    val message: Int? = null,
    /** True when the list comes from the cache because there is no connection. */
    val offline: Boolean = false,
    /** A saved search by distance without a district needs the location first. */
    val needsLocation: Boolean = false
)

class ListingsViewModel(
    private val repository: ListingRepository,
    private val searches: SavedSearchRepository,
    private val settings: SettingsStore
) : ViewModel() {
    private val _state = MutableStateFlow(ListingsUiState())
    val state = _state.asStateFlow()

    private var loading: Job? = null

    init {
        viewModelScope.launch {
            val showMap = settings.showMap()
            _state.update { it.copy(showMap = showMap) }
        }
    }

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
            }
            // Also without a location: the other filters still count
            refresh()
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

    fun toggleMap() {
        val showMap = !state.value.showMap
        _state.update { it.copy(showMap = showMap, selectedDistrict = null) }
        viewModelScope.launch { settings.setShowMap(showMap) }
    }

    /** Back on the map. Not a toggle, so pressing back twice quickly cannot open the map again. */
    fun showList() {
        if (state.value.showMap) toggleMap()
    }

    /** Keeps the current filters. A position is not kept, only a district that was picked. */
    fun saveSearch() {
        val request = with(state.value) {
            SavedSearchRequest(
                type = type,
                minPrice = parseDecimal(minPrice),
                maxPrice = parseDecimal(maxPrice),
                search = search.trim().ifEmpty { null },
                maxDistanceKm = maxDistanceKm,
                districtCode = origin?.district?.code
            )
        }
        viewModelScope.launch {
            val result = try {
                searches.save(request)
                R.string.search_saved
            } catch (e: ApiException) {
                e.messageRes()
            }
            _state.update { it.copy(message = result) }
        }
    }

    /** Fills the filters with a saved search and runs it. */
    fun run(saved: SavedSearch) {
        val byDistance = saved.maxDistanceKm != null || saved.districtCode != null
        _state.update {
            it.copy(
                search = saved.search.orEmpty(),
                type = saved.type,
                minPrice = saved.minPrice?.asInput().orEmpty(),
                maxPrice = saved.maxPrice?.asInput().orEmpty(),
                showDistance = byDistance,
                origin = null,
                maxDistanceKm = saved.maxDistanceKm,
                showMap = false
            )
        }
        if (!byDistance) return refresh()
        viewModelScope.launch {
            try {
                val districts = repository.districts()
                _state.update { it.copy(districts = districts) }
                val district = districts.find { it.code == saved.districtCode }
                if (district != null) {
                    onDistrict(district)
                } else {
                    _state.update { it.copy(needsLocation = true) }
                }
            } catch (e: ApiException) {
                _state.update { it.copy(message = e.messageRes()) }
                refresh()
            }
        }
    }

    fun locationRequested() = _state.update { it.copy(needsLocation = false) }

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
            var offline = false
            val result = try {
                Loadable.Loaded(repository.search(filter))
            } catch (e: ApiException) {
                // Without a connection, show the list from last time, but only if nothing was
                // filtered: the app cannot filter it itself
                val cached =
                    if (e.status == null && filter == ListingFilter()) repository.cached() else emptyList()
                offline = cached.isNotEmpty()
                if (offline) Loadable.Loaded(cached) else Loadable.Failed(e.messageRes())
            }
            _state.update { it.copy(listings = result, offline = offline) }
        }
    }
}
