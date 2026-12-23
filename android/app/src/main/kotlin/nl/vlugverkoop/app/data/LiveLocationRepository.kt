package nl.vlugverkoop.app.data

import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.location.GeoPoint
import nl.vlugverkoop.app.data.model.PositionRequest
import nl.vlugverkoop.app.data.model.SharedLocation

/** Live location inside a conversation. Nothing of it is kept on the phone. */
interface LiveLocationRepository {
    /** The running shares of this conversation, yours and the other's. */
    suspend fun all(conversationId: Int): List<SharedLocation>
    suspend fun start(conversationId: Int, point: GeoPoint)

    /** Fails with the code NOT_SHARING when the sharing has ended. */
    suspend fun update(conversationId: Int, point: GeoPoint)
    suspend fun stop(conversationId: Int)
}

class ApiLiveLocationRepository(private val api: ApiClient) : LiveLocationRepository {

    override suspend fun all(conversationId: Int): List<SharedLocation> =
        api.call(HttpMethod.Get, path(conversationId))

    override suspend fun start(conversationId: Int, point: GeoPoint) = send(HttpMethod.Post, conversationId, point)

    override suspend fun update(conversationId: Int, point: GeoPoint) = send(HttpMethod.Put, conversationId, point)

    override suspend fun stop(conversationId: Int) {
        api.send(HttpMethod.Delete, path(conversationId))
    }

    private fun path(conversationId: Int) = "conversations/$conversationId/location"

    /** The position goes in the body, never in the address, because addresses are logged. */
    private suspend fun send(method: HttpMethod, conversationId: Int, point: GeoPoint) {
        api.send(method, path(conversationId)) {
            contentType(ContentType.Application.Json)
            setBody(PositionRequest(point.latitude, point.longitude))
        }
    }
}
