package nl.vlugverkoop.app.data

import io.ktor.http.HttpMethod
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.model.SavedSearch
import nl.vlugverkoop.app.data.model.SavedSearchRequest

/** Your saved searches, also on the server. */
interface SavedSearchRepository {
    suspend fun all(): List<SavedSearch>
    suspend fun save(search: SavedSearchRequest)
    suspend fun delete(id: Int)
}

class ApiSavedSearchRepository(private val api: ApiClient) : SavedSearchRepository {

    override suspend fun all(): List<SavedSearch> = api.call(HttpMethod.Get, "me/searches")

    override suspend fun save(search: SavedSearchRequest) {
        api.call<SavedSearchRequest, SavedSearch>(HttpMethod.Post, "me/searches", search)
    }

    override suspend fun delete(id: Int) {
        api.send(HttpMethod.Delete, "me/searches/$id")
    }
}
