package nl.vlugverkoop.dto

import kotlinx.serialization.Serializable
import nl.vlugverkoop.model.Listing
import nl.vlugverkoop.model.ListingStatus

/** The seller of a listing. No email address. */
@Serializable
data class SellerResponse(val id: Int, val displayName: String)

/**
 * The district of a listing. The coordinates are the centre of the district, the same for every
 * listing there. Never the address or the spot of the vehicle.
 */
@Serializable
data class DistrictResponse(
    val name: String,
    val city: String,
    val centerLatitude: Double,
    val centerLongitude: Double
)

/** A listing as it is sent to the Android app in JSON. */
@Serializable
data class ListingResponse(
    val id: Int,
    val status: ListingStatus,
    val version: Int,
    val price: Double,
    val seller: SellerResponse,
    val district: DistrictResponse,
    val vehicle: VehicleResponse,
    val photos: List<Int>,
    /** From the point you gave to the centre of the district; null when you gave none. */
    val distanceKm: Double? = null
)

/** Converts a Listing into a ListingResponse. */
fun Listing.toResponse(distanceKm: Double? = null): ListingResponse = ListingResponse(
    id = id,
    status = status,
    version = version,
    price = vehicle.price,
    seller = SellerResponse(seller.id, seller.displayName),
    district = DistrictResponse(district.name, district.city, district.centerLatitude, district.centerLongitude),
    vehicle = vehicle.toVehicleResponse(),
    photos = photoIds,
    distanceKm = distanceKm
)
