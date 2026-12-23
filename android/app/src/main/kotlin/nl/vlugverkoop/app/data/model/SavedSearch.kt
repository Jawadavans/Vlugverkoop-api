package nl.vlugverkoop.app.data.model

import kotlinx.serialization.Serializable

/** A search kept on the server. Never holds where a phone was, at most a district. */
@Serializable
data class SavedSearch(
    val id: Int,
    val type: VehicleType? = null,
    val minPrice: Double? = null,
    val maxPrice: Double? = null,
    val search: String? = null,
    val maxDistanceKm: Int? = null,
    val districtCode: String? = null,
    val districtName: String? = null
)

@Serializable
data class SavedSearchRequest(
    val type: VehicleType? = null,
    val minPrice: Double? = null,
    val maxPrice: Double? = null,
    val search: String? = null,
    val maxDistanceKm: Int? = null,
    val districtCode: String? = null
)
