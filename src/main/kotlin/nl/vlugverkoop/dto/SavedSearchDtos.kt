package nl.vlugverkoop.dto

import kotlinx.serialization.Serializable
import nl.vlugverkoop.model.SavedSearch
import nl.vlugverkoop.model.Validatable
import nl.vlugverkoop.model.VehicleType

private const val MAX_SEARCH_LENGTH = 100
private const val MAX_DISTANCE_KM = 500

/**
 * The filters of a search. The position of a phone is never part of it: a search by distance
 * stores a district, or nothing and then uses where you are when you run it.
 */
@Serializable
data class SavedSearchRequest(
    val type: VehicleType? = null,
    val minPrice: Double? = null,
    val maxPrice: Double? = null,
    val search: String? = null,
    val maxDistanceKm: Int? = null,
    val districtCode: String? = null
) : Validatable {

    override fun validate(): List<String> {
        val errors = mutableListOf<String>()
        if (listOf(minPrice, maxPrice).any { it != null && !(it >= 0 && it.isFinite()) }) {
            errors.add("prices must be 0 or higher")
        }
        if (search != null && search.length > MAX_SEARCH_LENGTH) {
            errors.add("search may be at most $MAX_SEARCH_LENGTH characters")
        }
        if (maxDistanceKm != null && maxDistanceKm !in 1..MAX_DISTANCE_KM) {
            errors.add("maxDistanceKm must be 1 to $MAX_DISTANCE_KM")
        }
        return errors
    }
}

@Serializable
data class SavedSearchResponse(
    val id: Int,
    val type: VehicleType?,
    val minPrice: Double?,
    val maxPrice: Double?,
    val search: String?,
    val maxDistanceKm: Int?,
    val districtCode: String?,
    val districtName: String?
)

fun SavedSearch.toResponse() = SavedSearchResponse(
    id, type, minPrice, maxPrice, search, maxDistanceKm, districtCode, districtName
)
