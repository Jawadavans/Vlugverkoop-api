package nl.vlugverkoop.app.ui.map

import nl.vlugverkoop.app.data.model.Listing

/** One point on the map: a district and the listings in it. */
data class DistrictPin(
    val name: String,
    val city: String,
    val latitude: Double,
    val longitude: Double,
    val listings: List<Listing>
)

/**
 * Groups listings per district. The app only knows the centre of each district, so all
 * listings of one district share their point on the map.
 */
fun List<Listing>.toDistrictPins(): List<DistrictPin> =
    groupBy { it.district.name to it.district.city }.map { (place, listings) ->
        val district = listings.first().district
        DistrictPin(place.first, place.second, district.centerLatitude, district.centerLongitude, listings)
    }
