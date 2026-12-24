package nl.vlugverkoop.reservation

import kotlinx.coroutines.CancellationException
import nl.vlugverkoop.database.LockedListing
import nl.vlugverkoop.database.OPEN_STATUSES
import nl.vlugverkoop.database.Reservations
import nl.vlugverkoop.database.Vehicles
import nl.vlugverkoop.database.changeListingStatus
import nl.vlugverkoop.database.expireDueReservations
import nl.vlugverkoop.database.findReservation
import nl.vlugverkoop.database.findReservationsOfListing
import nl.vlugverkoop.database.insertReservation
import nl.vlugverkoop.database.lockListing
import nl.vlugverkoop.database.query
import nl.vlugverkoop.database.rejectOpenRequests
import nl.vlugverkoop.database.saveReservation
import nl.vlugverkoop.model.DuplicateRequestException
import nl.vlugverkoop.model.ListingNotAvailableException
import nl.vlugverkoop.model.ListingNotFoundException
import nl.vlugverkoop.model.ListingStatus
import nl.vlugverkoop.model.OwnListingException
import nl.vlugverkoop.model.Reservation
import nl.vlugverkoop.model.ReservationAction
import nl.vlugverkoop.model.ReservationChangedException
import nl.vlugverkoop.model.ReservationExpiredException
import nl.vlugverkoop.model.ReservationNotFoundException
import nl.vlugverkoop.model.ReservationState
import nl.vlugverkoop.model.Role
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.ZoneOffset

/**
 * How often Exposed runs a transaction again after a database error, such as waiting too long
 * for a lock. Running again is safe here: every attempt locks the listing, reads everything
 * again and checks all rules again, and nothing happens outside the database.
 */
const val TRANSACTION_ATTEMPTS = 3

private val log = LoggerFactory.getLogger(ReservationService::class.java)

/**
 * Everything that changes a reservation. Each function is one database transaction that
 * follows the rule of ReservationStorage.kt: lock the listing first.
 */
class ReservationService(private val database: Database, private val clock: Clock) {

    /** A buyer asks for the vehicle. Returns the id of the new reservation. */
    suspend fun request(listingId: Int, buyerId: Int): Int = inTransaction {
        val listing = lockListing(listingId) ?: throw ListingNotFoundException()
        val now = momentNow()
        if (listing.sellerId == buyerId) throw OwnListingException()
        if (listing.status == ListingStatus.WITHDRAWN) throw ListingNotFoundException()

        // An accepted reservation that ran out must not block a new buyer
        val current = expireDueReservations(listing, now)
        if (current.status != ListingStatus.AVAILABLE) throw ListingNotAvailableException()

        val alreadyAsked = findReservationsOfListing(listingId).any {
            it.buyerId == buyerId && it.reservation.state == ReservationState.Requested
        }
        if (alreadyAsked) throw DuplicateRequestException()

        insertReservation(listingId, buyerId, priceOf(current), Reservation.request(now), now.instant())
    }

    /**
     * Accept, reject, cancel or complete.
     *
     * @param expectedVersion the version of the reservation the user was looking at.
     */
    suspend fun perform(action: ReservationAction, reservationId: Int, userId: Int, expectedVersion: Int) {
        // True means: it had expired. That is saved, so it must not be an exception in the transaction
        val expired = inTransaction {
            // Only to know which listing to lock
            val listingId = findReservation(reservationId)?.listingId ?: throw ReservationNotFoundException()
            val listing = lockListing(listingId) ?: throw ReservationNotFoundException()
            val now = momentNow()
            val before = findReservation(reservationId) ?: throw ReservationNotFoundException()
            val role = when (userId) {
                before.buyerId -> Role.BUYER
                listing.sellerId -> Role.SELLER
                else -> throw ReservationNotFoundException()
            }

            val current = expireDueReservations(listing, now)
            val stored = checkNotNull(findReservation(reservationId))
            if (stored.reservation.state == ReservationState.Expired &&
                before.reservation.state != ReservationState.Expired
            ) {
                return@inTransaction true
            }

            // Throws when this person may not do this in this state
            val next = stored.reservation.perform(action, role, now)

            changeListingFor(current, stored.reservation.state, next.state)
            if (!saveReservation(stored, next, expectedVersion)) throw ReservationChangedException()
            if (next.state == ReservationState.Accepted) rejectOpenRequests(listingId)
            false
        }
        if (expired) throw ReservationExpiredException()
    }

    /** Sets everything of one listing that has passed its deadline to EXPIRED. */
    suspend fun expireDue(listingId: Int) = inTransaction {
        lockListing(listingId)?.let { expireDueReservations(it, momentNow()) }
        Unit
    }

    /**
     * Does the same for all listings, one transaction each, so one failure does not stop the
     * others. The background task calls this every minute.
     */
    suspend fun expireAllDue() {
        val now = clock.instant().toEpochMilli()
        val listingIds = database.query {
            Reservations.select(Reservations.listingId)
                .where { (Reservations.status inList OPEN_STATUSES) and (Reservations.expiresAt lessEq now) }
                .map { it[Reservations.listingId].value }
                .distinct()
        }
        for (listingId in listingIds) {
            try {
                expireDue(listingId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Only the type: a database message can hold values. The next round tries again
                log.warn("Could not expire reservations of listing {}: {}", listingId, e.javaClass.simpleName)
            }
        }
    }

    /** What an accepted, cancelled or completed reservation means for the listing. */
    private fun changeListingFor(listing: LockedListing, from: ReservationState, to: ReservationState) {
        val newStatus = when {
            to == ReservationState.Accepted -> ListingStatus.RESERVED
            to == ReservationState.Completed -> ListingStatus.SOLD
            from == ReservationState.Accepted -> ListingStatus.AVAILABLE
            else -> return
        }
        val expected =
            if (to == ReservationState.Accepted) ListingStatus.AVAILABLE else ListingStatus.RESERVED
        if (listing.status != expected || changeListingStatus(listing, newStatus) == null) {
            throw ListingNotAvailableException()
        }
    }

    private fun priceOf(listing: LockedListing): Double =
        Vehicles.select(Vehicles.price).where { Vehicles.id eq listing.vehicleId }.single()[Vehicles.price]

    /**
     * One moment in time for one transaction: every rule inside it sees the same "now", so a
     * reservation cannot expire halfway. Call it after [lockListing]: waiting for the lock can
     * take a while, and what counts is the moment the action really happens.
     */
    private fun momentNow(): Clock = Clock.fixed(clock.instant(), ZoneOffset.UTC)

    private suspend fun <T> inTransaction(block: JdbcTransaction.() -> T): T = database.query {
        maxAttempts = TRANSACTION_ATTEMPTS
        block()
    }
}
