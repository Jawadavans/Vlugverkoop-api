package nl.vlugverkoop.app.data.cache

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.serialization.SerializationException
import nl.vlugverkoop.app.data.api.appJson
import nl.vlugverkoop.app.data.model.Listing

/** The public list as it was last seen, to show when there is no connection. */
interface ListingCache {
    suspend fun save(listings: List<Listing>)
    suspend fun load(): List<Listing>
}

/**
 * One row per listing, holding its JSON. The cache is only read as a whole, so there is
 * nothing to search in and no reason for a column per field.
 */
@Entity(tableName = "cached_listings")
data class CachedListing(@PrimaryKey val id: Int, val position: Int, val json: String)

@Dao
interface CachedListingDao {
    @Query("SELECT * FROM cached_listings ORDER BY position")
    suspend fun all(): List<CachedListing>

    @Query("DELETE FROM cached_listings")
    suspend fun clear()

    @Insert
    suspend fun insert(rows: List<CachedListing>)

    /** In one transaction, so the cache is never half empty. */
    @Transaction
    suspend fun replace(rows: List<CachedListing>) {
        clear()
        insert(rows)
    }
}

@Database(entities = [CachedListing::class], version = 1, exportSchema = false)
abstract class CacheDatabase : RoomDatabase() {
    abstract fun listings(): CachedListingDao
}

class RoomListingCache(private val dao: CachedListingDao) : ListingCache {

    override suspend fun save(listings: List<Listing>) = dao.replace(
        listings.mapIndexed { position, listing ->
            CachedListing(listing.id, position, appJson.encodeToString(Listing.serializer(), listing))
        }
    )

    override suspend fun load(): List<Listing> = dao.all().mapNotNull {
        try {
            appJson.decodeFromString(Listing.serializer(), it.json)
        } catch (e: SerializationException) {
            // Written by an older version of the app; the next successful search replaces it
            null
        }
    }
}
