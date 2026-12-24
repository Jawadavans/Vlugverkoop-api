package nl.vlugverkoop.model

/** A search a user keeps, to run again. See SavedSearchRequest for what it may hold. */
data class SavedSearch(
    val id: Int,
    val type: VehicleType?,
    val minPrice: Double?,
    val maxPrice: Double?,
    val search: String?,
    val maxDistanceKm: Int?,
    val districtCode: String?,
    val districtName: String?
)
