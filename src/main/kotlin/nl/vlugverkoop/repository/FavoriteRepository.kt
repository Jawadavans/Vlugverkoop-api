package nl.vlugverkoop.repository

import nl.vlugverkoop.database.Favorites
import nl.vlugverkoop.database.lockListing
import nl.vlugverkoop.database.query
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Which listings a user marked as favourite. */
class FavoriteRepository(private val database: Database) {

    /**
     * Marks a listing. Doing it again changes nothing. The row lock makes two taps take turns,
     * and stops the listing from being deleted in between.
     *
     * @return false when the listing does not exist.
     */
    suspend fun add(userId: Int, listingId: Int): Boolean = database.query {
        lockListing(listingId) ?: return@query false
        val exists = !Favorites.selectAll()
            .where { (Favorites.userId eq userId) and (Favorites.listingId eq listingId) }
            .empty()
        if (!exists) {
            Favorites.insert {
                it[Favorites.userId] = userId
                it[Favorites.listingId] = listingId
            }
        }
        true
    }

    /** Removing what is not there is fine. */
    suspend fun remove(userId: Int, listingId: Int): Unit = database.query {
        Favorites.deleteWhere { (Favorites.userId eq userId) and (Favorites.listingId eq listingId) }
    }

    /** The listing ids of a user, last added first. */
    suspend fun listingIds(userId: Int): List<Int> = database.query {
        Favorites.selectAll().where { Favorites.userId eq userId }
            .orderBy(Favorites.id, SortOrder.DESC)
            .map { it[Favorites.listingId].value }
    }
}
