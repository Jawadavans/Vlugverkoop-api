package nl.vlugverkoop.model

/** A district with its code and its centre, as it is stored. */
data class DistrictDetails(
    val code: String,
    val name: String,
    val city: String,
    val centerLatitude: Double,
    val centerLongitude: Double
)

/**
 * Where a listing is. The coordinates are private and are empty when the seller picked a place
 * by hand. Not a data class, so they are not printed by accident.
 */
class Location(val district: DistrictDetails, val latitude: Double?, val longitude: Double?)

/** Thrown when a district code is sent that is not in the list of GET /districts. */
class UnknownDistrictException :
    RuntimeException("unknown districtCode, choose one from GET /districts")

/** Thrown when PDOK cannot tell the district of a spot, or cannot be reached. */
class DistrictNotFoundException :
    RuntimeException("the district could not be determined, choose a place yourself and send its districtCode")
