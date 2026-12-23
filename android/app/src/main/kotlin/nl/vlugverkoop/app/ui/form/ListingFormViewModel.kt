package nl.vlugverkoop.app.ui.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.ListingRepository
import nl.vlugverkoop.app.data.location.GeoPoint
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.DistrictChoice
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.ListingChange
import nl.vlugverkoop.app.data.model.NewListing
import nl.vlugverkoop.app.data.model.PriceIndication
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.messageRes
import java.time.Year

/**
 * What the form needs before it can be shown.
 *
 * @property current the listing being changed, or null for a new one.
 */
data class FormData(val districts: List<DistrictChoice>, val current: Listing?)

data class ListingFormUiState(
    val data: Loadable<FormData> = Loadable.Loading,
    val form: ListingForm = ListingForm(),
    val errors: Map<Field, Int> = emptyMap(),
    val busy: Boolean = false,
    /** The licence plate typed to fill in the form; optional, and not stored with the listing. */
    val plate: String = "",
    val checkingPlate: Boolean = false,
    /** What the last lookup of the plate came to. */
    val plateMessage: Int? = null,
    val locating: Boolean = false,
    val message: Int? = null,
    /** A new listing that is online now: the form then shows its price indication. */
    val placed: Listing? = null,
    val price: Loadable<PriceIndication> = Loadable.Loading,
    /** The seller wants to change the price of what was just placed. */
    val changePrice: Boolean = false,
    /** The id of the saved listing, once the form is done. */
    val savedId: Int? = null
)

/** @param listingId the listing to change, or null to place a new one. */
class ListingFormViewModel(
    private val listings: ListingRepository,
    private val listingId: Int?,
    private val currentYear: Int = Year.now().value
) : ViewModel() {
    private val _state = MutableStateFlow(ListingFormUiState())
    val state = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(data = Loadable.Loading) }
        viewModelScope.launch {
            try {
                val districts = listings.districts()
                val current = listingId?.let { listings.get(it) }
                _state.update {
                    it.copy(
                        data = Loadable.Loaded(FormData(districts, current)),
                        form = current?.toForm() ?: it.form
                    )
                }
            } catch (e: ApiException) {
                _state.update { it.copy(data = Loadable.Failed(e.messageRes())) }
            }
        }
    }

    /** Every field reports its change here. Errors disappear until the next time you save. */
    fun onChange(form: ListingForm) = _state.update { it.copy(form = form, errors = emptyMap()) }

    fun onPlate(plate: String) = _state.update { it.copy(plate = plate, plateMessage = null) }

    /** Fills in the form with what RDW knows. Filling it in by hand keeps working. */
    fun lookUpPlate() {
        if (state.value.checkingPlate) return
        val plate = state.value.plate.filter { it.isLetterOrDigit() }
        if (plate.isEmpty()) {
            _state.update { it.copy(plateMessage = R.string.error_plate_invalid) }
            return
        }
        _state.update { it.copy(checkingPlate = true, plateMessage = null) }
        viewModelScope.launch {
            try {
                val found = listings.checkPlate(plate)
                // RDW often lacks the top speed; without saying so, 25 km/h would look looked up
                val speedUnknown = found.scooterForm != null && found.scooterForm.maxSpeedKmh == null
                _state.update {
                    it.copy(
                        checkingPlate = false,
                        form = it.form.filledWith(found),
                        errors = emptyMap(),
                        plateMessage = if (speedUnknown) R.string.plate_filled_no_speed else R.string.plate_filled
                    )
                }
            } catch (e: ApiException) {
                _state.update { it.copy(checkingPlate = false, plateMessage = e.messageRes()) }
            }
        }
    }

    /** @param find asks the phone where it is; gives null when that is not allowed or possible. */
    fun useLocation(find: suspend () -> GeoPoint?) {
        if (state.value.locating) return
        _state.update { it.copy(locating = true, message = null) }
        viewModelScope.launch {
            val point = find()
            _state.update {
                if (point == null) {
                    it.copy(locating = false, message = R.string.error_no_location)
                } else {
                    it.copy(
                        locating = false,
                        form = it.form.copy(location = point, districtCode = null),
                        errors = it.errors - Field.LOCATION
                    )
                }
            }
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }

    /**
     * The price indication of what was just placed. The server can only give one for a stored
     * vehicle. When this fails, the listing is placed all the same.
     */
    fun loadPrice() {
        val placed = state.value.placed ?: return
        _state.update { it.copy(price = Loadable.Loading) }
        viewModelScope.launch {
            val price = try {
                Loadable.Loaded(listings.priceIndication(placed.vehicle))
            } catch (e: ApiException) {
                Loadable.Failed(e.messageRes())
            }
            _state.update { it.copy(price = price) }
        }
    }

    /** Leaves the form after placing. */
    fun done(changePrice: Boolean = false) =
        _state.update { it.copy(savedId = it.placed?.id, changePrice = changePrice) }

    fun save() {
        val state = state.value
        val data = (state.data as? Loadable.Loaded)?.value ?: return
        // Placed already: saving again would place the vehicle twice
        if (state.busy || state.placed != null) return
        val errors = state.form.errors(currentYear, locationRequired = data.current == null)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            return
        }

        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                val vehicle = state.form.toVehicle()
                val saved = if (data.current == null) {
                    listings.create(
                        NewListing(
                            vehicle,
                            districtCode = state.form.districtCode,
                            latitude = state.form.location?.latitude,
                            longitude = state.form.location?.longitude
                        )
                    )
                } else {
                    listings.update(
                        data.current.id,
                        ListingChange(
                            data.current.version,
                            vehicle,
                            districtCode = state.form.districtCode,
                            latitude = state.form.location?.latitude,
                            longitude = state.form.location?.longitude
                        )
                    )
                }
                if (data.current == null) {
                    _state.update { it.copy(busy = false, placed = saved) }
                    loadPrice()
                } else {
                    _state.update { it.copy(busy = false, savedId = saved.id) }
                }
            } catch (e: ApiException) {
                _state.update { it.copy(busy = false, message = e.messageRes()) }
                // Someone changed it in the meantime: show the new data before saving again.
                // With BUSY nothing changed, so what was typed stays
                if (e.status == 409 && e.code != "BUSY") load()
            }
        }
    }
}
