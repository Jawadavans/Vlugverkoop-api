package nl.vlugverkoop.dto

import kotlinx.serialization.Serializable
import nl.vlugverkoop.model.ReservationAction
import nl.vlugverkoop.model.ReservationDetails
import nl.vlugverkoop.model.ReservationStatus
import nl.vlugverkoop.model.Role
import nl.vlugverkoop.model.allowedActions
import nl.vlugverkoop.model.status
import java.time.Duration
import java.time.Instant

@Serializable
data class BuyerResponse(val id: Int, val displayName: String)

/** @property version the version of the reservation the user was looking at. */
@Serializable
data class ReservationActionRequest(val version: Int)

/**
 * A reservation as its buyer or seller sees it.
 *
 * @property price the price when the buyer asked.
 * @property expiresAt null when the reservation is finished and can no longer expire.
 * @property secondsLeft the same, counted by the server, so a wrong clock on the phone does not matter.
 * @property yourRole whether you are the buyer or the seller here.
 * @property actions what you can do now.
 */
@Serializable
data class ReservationResponse(
    val id: Int,
    val status: ReservationStatus,
    val version: Int,
    val price: Double,
    val createdAt: String,
    val expiresAt: String?,
    val secondsLeft: Long?,
    val yourRole: Role,
    val actions: List<ReservationAction>,
    val buyer: BuyerResponse,
    val listing: ListingResponse
)

/** Converts the reservation for the user [userId], who is its buyer or its seller. */
fun ReservationDetails.toResponse(userId: Int, now: Instant): ReservationResponse {
    val role = if (buyer.id == userId) Role.BUYER else Role.SELLER
    val deadline = reservation.expiresAt.takeIf { reservation.state.canExpire }
    return ReservationResponse(
        id = id,
        status = reservation.state.status,
        version = version,
        price = price,
        createdAt = createdAt.toString(),
        expiresAt = deadline?.toString(),
        secondsLeft = deadline?.let { Duration.between(now, it).seconds.coerceAtLeast(0) },
        yourRole = role,
        actions = reservation.state.allowedActions(role),
        buyer = BuyerResponse(buyer.id, buyer.displayName),
        listing = listing.toResponse()
    )
}
