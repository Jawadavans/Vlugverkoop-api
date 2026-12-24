package nl.vlugverkoop.repository

import nl.vlugverkoop.database.LiveLocations
import nl.vlugverkoop.database.query
import nl.vlugverkoop.model.LiveLocation
import nl.vlugverkoop.model.MAX_SHARE
import nl.vlugverkoop.model.MAX_SILENCE
import nl.vlugverkoop.reservation.TRANSACTION_ATTEMPTS
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Clock
import java.time.Instant

/**
 * The shared positions. An ended share is removed from the table, not just hidden: every read
 * and write here first removes what has ended.
 */
class LiveLocationRepository(private val database: Database, private val clock: Clock) {

    /** Starts sharing, or starts again, for at most [MAX_SHARE]. */
    suspend fun start(conversationId: Int, userId: Int, latitude: Double, longitude: Double) = database.query {
        maxAttempts = TRANSACTION_ATTEMPTS
        LiveLocations.deleteWhere { own(conversationId, userId) }
        val now = clock.millis()
        LiveLocations.insert {
            it[LiveLocations.conversationId] = conversationId
            it[LiveLocations.userId] = userId
            it[LiveLocations.latitude] = latitude
            it[LiveLocations.longitude] = longitude
            it[updatedAt] = now
            it[expiresAt] = now + MAX_SHARE.toMillis()
        }
        Unit
    }

    /**
     * Overwrites the position of a running share. It never starts one: a late update after
     * "stop" must not share again.
     *
     * @return false when you are not sharing in this conversation.
     */
    suspend fun update(conversationId: Int, userId: Int, latitude: Double, longitude: Double): Boolean =
        database.query {
            removeEndedShares()
            LiveLocations.update({ own(conversationId, userId) }) {
                it[LiveLocations.latitude] = latitude
                it[LiveLocations.longitude] = longitude
                it[updatedAt] = clock.millis()
            } > 0
        }

    suspend fun stop(conversationId: Int, userId: Int) = database.query {
        LiveLocations.deleteWhere { own(conversationId, userId) }
        Unit
    }

    /** The running shares of this conversation. */
    suspend fun find(conversationId: Int): List<LiveLocation> = database.query {
        removeEndedShares()
        LiveLocations.selectAll().where { LiveLocations.conversationId eq conversationId }
            .orderBy(LiveLocations.userId)
            .map {
                LiveLocation(
                    userId = it[LiveLocations.userId].value,
                    latitude = it[LiveLocations.latitude],
                    longitude = it[LiveLocations.longitude],
                    updatedAt = Instant.ofEpochMilli(it[LiveLocations.updatedAt]),
                    expiresAt = Instant.ofEpochMilli(it[LiveLocations.expiresAt])
                )
            }
    }

    /** Also run by the background task, for shares that nobody looks at any more. */
    suspend fun removeEnded() = database.query { removeEndedShares() }

    /** Must be called inside a transaction. */
    private fun removeEndedShares() {
        val now = clock.millis()
        LiveLocations.deleteWhere {
            (expiresAt lessEq now) or (updatedAt lessEq now - MAX_SILENCE.toMillis())
        }
    }

    private fun own(conversationId: Int, userId: Int): Op<Boolean> =
        (LiveLocations.conversationId eq conversationId) and (LiveLocations.userId eq userId)
}
