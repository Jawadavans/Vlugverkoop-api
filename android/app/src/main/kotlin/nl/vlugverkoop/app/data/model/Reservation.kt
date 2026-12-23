package nl.vlugverkoop.app.data.model

import kotlinx.serialization.Serializable

enum class ReservationStatus { REQUESTED, ACCEPTED, REJECTED, CANCELLED, EXPIRED, COMPLETED }

/** Which side of a reservation you are on. */
enum class Role { BUYER, SELLER }

enum class ReservationAction { ACCEPT, REJECT, CANCEL, COMPLETE }

/**
 * A reservation as the server describes it to you.
 *
 * The app does not know the rules: [actions] says what you may do now.
 *
 * @property price the price when the buyer asked.
 * @property secondsLeft how long until it expires, counted by the server; null when it cannot expire.
 */
@Serializable
data class Reservation(
    val id: Int,
    val status: ReservationStatus,
    val version: Int,
    val price: Double,
    val secondsLeft: Long? = null,
    val yourRole: Role,
    val actions: List<ReservationAction>,
    val buyer: Person,
    val listing: Listing
)

/** The version of the reservation you were looking at, so an old screen cannot change new data. */
@Serializable
class ReservationActionRequest(val version: Int)
