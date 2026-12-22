package nl.vlugverkoop.database

import nl.vlugverkoop.model.ListingStatus
import nl.vlugverkoop.model.Reservation
import nl.vlugverkoop.model.ReservationState
import nl.vlugverkoop.model.ReservationStatus
import nl.vlugverkoop.model.Role
import nl.vlugverkoop.model.status
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Clock
import java.time.Instant

/*
 * Reading and writing reservations. Every function here must run inside a transaction.
 *
 * One rule for everything that writes: first lock the listing row, then read the reservations
 * again, then change them. Two transactions about the same listing therefore take turns, and
 * because everyone locks in the same order there is no deadlock between them.
 */

/** The columns of a listing that the reservation rules need. */
data class LockedListing(
    val id: Int,
    val sellerId: Int,
    val vehicleId: Int,
    val status: ListingStatus,
    val version: Int
)

data class StoredReservation(
    val id: Int,
    val listingId: Int,
    val buyerId: Int,
    val reservation: Reservation,
    val version: Int
)

/**
 * Reads a listing with `SELECT ... FOR UPDATE`: until this transaction ends, any other
 * transaction that wants this row has to wait. Returns null when the listing is gone.
 */
fun lockListing(listingId: Int): LockedListing? = Listings
    .select(Listings.id, Listings.sellerId, Listings.vehicleId, Listings.status, Listings.version)
    .where { Listings.id eq listingId }
    .forUpdate()
    .singleOrNull()
    ?.let {
        LockedListing(
            id = it[Listings.id].value,
            sellerId = it[Listings.sellerId].value,
            vehicleId = it[Listings.vehicleId].value,
            status = it[Listings.status],
            version = it[Listings.version]
        )
    }

/**
 * Gives a locked listing a new status, only when it still has the status and version that
 * were read. Returns the changed listing, or null when nothing was changed.
 */
fun changeListingStatus(listing: LockedListing, to: ListingStatus): LockedListing? {
    val changedRows = Listings.update({
        (Listings.id eq listing.id) and
            (Listings.status eq listing.status) and
            (Listings.version eq listing.version)
    }) {
        it[status] = to
        it[version] = listing.version + 1
    }
    return if (changedRows == 1) listing.copy(status = to, version = listing.version + 1) else null
}

fun findReservation(id: Int): StoredReservation? =
    Reservations.selectAll().where { Reservations.id eq id }.singleOrNull()?.toStoredReservation()

fun findReservationsOfListing(listingId: Int): List<StoredReservation> =
    Reservations.selectAll().where { Reservations.listingId eq listingId }
        .orderBy(Reservations.id)
        .map { it.toStoredReservation() }

fun insertReservation(listingId: Int, buyerId: Int, price: Double, reservation: Reservation, now: Instant): Int =
    Reservations.insertAndGetId {
        it[Reservations.listingId] = listingId
        it[Reservations.buyerId] = buyerId
        it[Reservations.price] = price
        it[createdAt] = now.toEpochMilli()
        it.setReservation(reservation, listingId, buyerId)
    }.value

/**
 * Saves the new state, only when the row still has [expectedVersion] and the old state.
 * The check and the change are one UPDATE statement.
 *
 * @return false when someone else changed it first; then nothing is changed.
 */
fun saveReservation(
    old: StoredReservation,
    new: Reservation,
    expectedVersion: Int = old.version
): Boolean = Reservations.update({
    (Reservations.id eq old.id) and
        (Reservations.version eq expectedVersion) and
        (Reservations.status eq old.reservation.state.status)
}) {
    it[version] = expectedVersion + 1
    it.setReservation(new, old.listingId, old.buyerId)
} == 1

/** The state and the two columns that guard the unique rules, always written together. */
private fun UpdateBuilder<*>.setReservation(reservation: Reservation, listingId: Int, buyerId: Int) {
    val state = reservation.state
    this[Reservations.status] = state.status
    this[Reservations.expiresAt] = reservation.expiresAt.toEpochMilli()
    this[Reservations.acceptedListingId] = listingId.takeIf { state == ReservationState.Accepted }
    this[Reservations.openBuyerId] = buyerId.takeIf { state == ReservationState.Requested }
}

/**
 * Sets every reservation of this listing that has passed its deadline to EXPIRED. When the
 * accepted one expires, the listing becomes available again.
 *
 * @return the listing as it is now.
 */
fun expireDueReservations(listing: LockedListing, clock: Clock): LockedListing {
    var current = listing
    for (stored in findReservationsOfListing(listing.id)) {
        val after = stored.reservation.expireIfDue(clock)
        if (after == stored.reservation) continue

        // Cannot fail while we hold the lock; if it ever does, roll back instead of guessing
        check(saveReservation(stored, after)) { "reservation ${stored.id} changed under a lock" }
        if (stored.reservation.state == ReservationState.Accepted) {
            current = checkNotNull(changeListingStatus(current, ListingStatus.AVAILABLE))
        }
    }
    return current
}

/** Says no to every request that is still open, when the listing gets another destination. */
fun rejectOpenRequests(listingId: Int) {
    findReservationsOfListing(listingId)
        .filter { it.reservation.state == ReservationState.Requested }
        .forEach { stored ->
            // The state directly, without a time check: expired requests are handled before this
            val rejected = stored.reservation.copy(state = stored.reservation.state.reject(Role.SELLER))
            check(saveReservation(stored, rejected)) { "reservation ${stored.id} changed under a lock" }
        }
}

private fun ResultRow.toStoredReservation() = StoredReservation(
    id = this[Reservations.id].value,
    listingId = this[Reservations.listingId].value,
    buyerId = this[Reservations.buyerId].value,
    reservation = Reservation(
        state = this[Reservations.status].state,
        expiresAt = Instant.ofEpochMilli(this[Reservations.expiresAt])
    ),
    version = this[Reservations.version]
)

/** The statuses that have a deadline. */
val OPEN_STATUSES = ReservationStatus.entries.filter { it.state.canExpire }
