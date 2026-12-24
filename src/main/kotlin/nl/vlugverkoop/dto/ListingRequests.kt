package nl.vlugverkoop.dto

import kotlinx.serialization.Serializable

private val LATITUDES = -90.0..90.0
private val LONGITUDES = -180.0..180.0

/**
 * Where the vehicle is: either a district picked from GET /districts, or the coordinates of
 * the phone, from which the server finds the district.
 */
interface LocationRequest {
    val districtCode: String?
    val latitude: Double?
    val longitude: Double?

    /** @param required false when sending nothing means "keep the location as it is". */
    fun locationErrors(required: Boolean): List<String> {
        val hasCoordinates = latitude != null || longitude != null
        return when {
            districtCode != null && hasCoordinates ->
                listOf("send districtCode or latitude and longitude, not both")
            hasCoordinates && (latitude == null || longitude == null) ->
                listOf("latitude and longitude must be sent together")
            hasCoordinates && (latitude!! !in LATITUDES || longitude!! !in LONGITUDES) ->
                listOf("latitude or longitude is out of range")
            required && districtCode == null && !hasCoordinates ->
                listOf("send districtCode, or latitude and longitude")
            else -> emptyList()
        }
    }
}

// There is no sellerId in these requests: the seller is the logged-in user.
// They are not data classes, so the coordinates are not printed by accident.

@Serializable
class CreateListingRequest(
    val vehicle: CreateVehicleRequest,
    override val districtCode: String? = null,
    override val latitude: Double? = null,
    override val longitude: Double? = null
) : LocationRequest

/** @property version the version of the listing the seller was looking at. */
@Serializable
class UpdateListingRequest(
    val version: Int,
    val vehicle: CreateVehicleRequest,
    override val districtCode: String? = null,
    override val latitude: Double? = null,
    override val longitude: Double? = null
) : LocationRequest
