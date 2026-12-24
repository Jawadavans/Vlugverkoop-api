package nl.vlugverkoop.model

import java.time.Instant

/** Who asked for the vehicle, as far as the seller may know. */
data class Buyer(val id: Int, val displayName: String)

/**
 * A stored reservation with everything its buyer and seller may see.
 *
 * @property price the price when the buyer asked, even when the listing now costs more or less.
 * @property version goes up with every change; the app sends it back with an action.
 */
data class ReservationDetails(
    val id: Int,
    val reservation: Reservation,
    val version: Int,
    val price: Double,
    val createdAt: Instant,
    val buyer: Buyer,
    val listing: Listing
)
