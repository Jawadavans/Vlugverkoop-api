package nl.vlugverkoop.repository

import nl.vlugverkoop.database.ListingPhotos
import nl.vlugverkoop.database.lockListing
import nl.vlugverkoop.database.query
import nl.vlugverkoop.model.ListingStatus
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.time.Clock

const val MAX_PHOTOS_PER_LISTING = 6

data class StoredPhoto(val listingId: Int, val fileName: String)

/** What happened when adding or removing a photo. */
enum class PhotoChange { DONE, LISTING_NOT_AVAILABLE, TOO_MANY, NOT_FOUND }

/** Which photo files belong to which listing. */
class PhotoRepository(private val database: Database, private val clock: Clock) {

    /**
     * Adds a stored file to a listing. The row lock makes two uploads take turns, so the
     * maximum holds, and the listing cannot be reserved or removed halfway.
     */
    suspend fun add(listingId: Int, fileName: String): PhotoChange = database.query {
        val listing = lockListing(listingId) ?: return@query PhotoChange.NOT_FOUND
        if (listing.status != ListingStatus.AVAILABLE) return@query PhotoChange.LISTING_NOT_AVAILABLE
        val count = ListingPhotos.selectAll().where { ListingPhotos.listingId eq listingId }.count()
        if (count >= MAX_PHOTOS_PER_LISTING) return@query PhotoChange.TOO_MANY

        ListingPhotos.insertAndGetId {
            it[ListingPhotos.listingId] = listingId
            it[ListingPhotos.fileName] = fileName
            it[createdAt] = clock.millis()
        }
        PhotoChange.DONE
    }

    suspend fun find(photoId: Int): StoredPhoto? = database.query {
        ListingPhotos.selectAll().where { ListingPhotos.id eq photoId }.singleOrNull()
            ?.let { StoredPhoto(it[ListingPhotos.listingId].value, it[ListingPhotos.fileName]) }
    }

    /** Removes the row. The caller deletes the file when this returns [PhotoChange.DONE]. */
    suspend fun remove(listingId: Int, photoId: Int): PhotoChange = database.query {
        val listing = lockListing(listingId) ?: return@query PhotoChange.NOT_FOUND
        if (listing.status != ListingStatus.AVAILABLE) return@query PhotoChange.LISTING_NOT_AVAILABLE
        val removed = ListingPhotos.deleteWhere {
            (ListingPhotos.id eq photoId) and (ListingPhotos.listingId eq listingId)
        }
        if (removed == 0) PhotoChange.NOT_FOUND else PhotoChange.DONE
    }
}
