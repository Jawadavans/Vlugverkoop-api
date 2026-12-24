package nl.vlugverkoop.repository

import nl.vlugverkoop.database.Listings
import nl.vlugverkoop.database.Reservations
import nl.vlugverkoop.database.Users
import nl.vlugverkoop.database.query
import nl.vlugverkoop.model.Buyer
import nl.vlugverkoop.model.Listing
import nl.vlugverkoop.model.Reservation
import nl.vlugverkoop.model.ReservationDetails
import nl.vlugverkoop.model.Role
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.select
import java.time.Instant

/** Reads reservations. Changing them is the job of ReservationService. */
class ReservationRepository(private val database: Database, private val listings: ListingRepository) {

    /** The reservations in which this user is the buyer, or the seller. Newest first. */
    suspend fun findByUser(userId: Int, role: Role): List<ReservationDetails> = find(
        when (role) {
            Role.BUYER -> Reservations.buyerId eq userId
            Role.SELLER -> Listings.sellerId eq userId
        }
    )

    /** The reservation, only for its buyer and its seller; null for anyone else. */
    suspend fun findForUser(id: Int, userId: Int): ReservationDetails? = find(
        (Reservations.id eq id) and ((Reservations.buyerId eq userId) or (Listings.sellerId eq userId))
    ).singleOrNull()

    /** True when this user once asked for this listing, so the history stays visible to them. */
    suspend fun hasAsked(listingId: Int, userId: Int): Boolean = database.query {
        !Reservations.select(Reservations.id)
            .where { (Reservations.listingId eq listingId) and (Reservations.buyerId eq userId) }
            .empty()
    }

    private suspend fun find(condition: Op<Boolean>): List<ReservationDetails> {
        val rows = database.query {
            Reservations
                .join(Listings, JoinType.INNER, Reservations.listingId, Listings.id)
                .join(Users, JoinType.INNER, Reservations.buyerId, Users.id)
                .select(Reservations.columns + Users.id + Users.displayName)
                .where { condition }
                .orderBy(Reservations.createdAt to SortOrder.DESC, Reservations.id to SortOrder.DESC)
                .toList()
        }
        val listingById = listings.findByIds(rows.map { it[Reservations.listingId].value })
        return rows.map { it.toDetails(listingById.getValue(it[Reservations.listingId].value)) }
    }

    private fun ResultRow.toDetails(listing: Listing) = ReservationDetails(
        id = this[Reservations.id].value,
        reservation = Reservation(
            state = this[Reservations.status].state,
            expiresAt = Instant.ofEpochMilli(this[Reservations.expiresAt])
        ),
        version = this[Reservations.version],
        price = this[Reservations.price],
        createdAt = Instant.ofEpochMilli(this[Reservations.createdAt]),
        buyer = Buyer(this[Users.id].value, this[Users.displayName]),
        listing = listing
    )
}
