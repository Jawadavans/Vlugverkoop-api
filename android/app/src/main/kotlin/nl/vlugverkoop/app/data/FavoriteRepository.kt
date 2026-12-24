package nl.vlugverkoop.app.data

import io.ktor.http.HttpMethod
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.model.Listing

/** The listings you marked. They belong to your account, so they are on the server. */
interface FavoriteRepository {
    suspend fun all(): List<Listing>
    suspend fun add(listingId: Int)
    suspend fun remove(listingId: Int)
}

class ApiFavoriteRepository(private val api: ApiClient) : FavoriteRepository {

    override suspend fun all(): List<Listing> = api.call(HttpMethod.Get, "me/favorites")

    override suspend fun add(listingId: Int) {
        api.send(HttpMethod.Put, "listings/$listingId/favorite")
    }

    override suspend fun remove(listingId: Int) {
        api.send(HttpMethod.Delete, "listings/$listingId/favorite")
    }
}
