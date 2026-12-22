package nl.vlugverkoop.repository

import nl.vlugverkoop.database.Listings
import nl.vlugverkoop.database.Reservations
import nl.vlugverkoop.database.Reviews
import nl.vlugverkoop.database.Users
import nl.vlugverkoop.database.lockListing
import nl.vlugverkoop.database.query
import nl.vlugverkoop.model.Review
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.time.Clock
import java.time.Instant

/**
 * Reviews. A review belongs to one reservation, so who wrote it and about whom follow from
 * the reservation and are not stored again.
 */
class ReviewRepository(private val database: Database, private val clock: Clock) {

    private val joined
        get() = Reviews
            .join(Reservations, JoinType.INNER, Reviews.reservationId, Reservations.id)
            .join(Users, JoinType.INNER, Reservations.buyerId, Users.id)
            .join(Listings, JoinType.INNER, Reservations.listingId, Listings.id)

    suspend fun findByReservation(reservationId: Int): Review? = database.query {
        joined.selectAll().where { Reviews.reservationId eq reservationId }.singleOrNull()?.toReview()
    }

    /** All reviews about a seller, newest first. */
    suspend fun findBySeller(sellerId: Int): List<Review> = database.query {
        joined.selectAll().where { Listings.sellerId eq sellerId }
            .orderBy(Reviews.createdAt to SortOrder.DESC, Reviews.id to SortOrder.DESC)
            .map { it.toReview() }
    }

    /**
     * Stores the review of a reservation. The caller checks that it is completed.
     *
     * @return false when there is one already. The row lock makes two requests take turns.
     */
    suspend fun add(listingId: Int, reservationId: Int, rating: Int, text: String): Boolean = database.query {
        lockListing(listingId)
        if (!Reviews.selectAll().where { Reviews.reservationId eq reservationId }.empty()) return@query false

        Reviews.insert {
            it[Reviews.reservationId] = reservationId
            it[Reviews.rating] = rating
            it[reviewText] = text
            it[createdAt] = clock.millis()
        }
        true
    }

    private fun ResultRow.toReview() = Review(
        rating = this[Reviews.rating],
        text = this[Reviews.reviewText],
        buyerName = this[Users.displayName],
        createdAt = Instant.ofEpochMilli(this[Reviews.createdAt])
    )
}
