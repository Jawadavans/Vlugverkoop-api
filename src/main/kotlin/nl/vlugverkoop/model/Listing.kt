package nl.vlugverkoop.model

/** The district a vehicle is in. This is all other users learn about the location. */
data class District(val name: String, val city: String)

/** Who sells a vehicle, as far as other users may know. */
data class Seller(val id: Int, val displayName: String)

/**
 * A vehicle offered for sale.
 *
 * This domain object deliberately has no exact location, so no response can contain it by accident.
 *
 * @property version goes up with every change; the app sends it back when it changes the listing.
 */
data class Listing(
    val id: Int,
    val status: ListingStatus,
    val version: Int,
    val seller: Seller,
    val district: District,
    val vehicle: Vehicle
)
