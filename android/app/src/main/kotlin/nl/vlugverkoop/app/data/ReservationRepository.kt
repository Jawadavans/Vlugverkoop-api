package nl.vlugverkoop.app.data

import io.ktor.http.HttpMethod
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.model.Reservation
import nl.vlugverkoop.app.data.model.ReservationAction
import nl.vlugverkoop.app.data.model.ReservationActionRequest
import nl.vlugverkoop.app.data.model.Role

/** Reservations: what the screens need. */
interface ReservationRepository {
    suspend fun request(listingId: Int): Reservation
    suspend fun history(role: Role): List<Reservation>
    suspend fun get(id: Int): Reservation
    suspend fun perform(id: Int, action: ReservationAction, version: Int): Reservation
}

class ApiReservationRepository(private val api: ApiClient) : ReservationRepository {

    override suspend fun request(listingId: Int): Reservation =
        api.call(HttpMethod.Post, "listings/$listingId/reservations")

    override suspend fun history(role: Role): List<Reservation> =
        api.call(HttpMethod.Get, "me/reservations") { url.parameters.append("role", role.name.lowercase()) }

    override suspend fun get(id: Int): Reservation = api.call(HttpMethod.Get, "reservations/$id")

    override suspend fun perform(id: Int, action: ReservationAction, version: Int): Reservation =
        api.call(HttpMethod.Post, "reservations/$id/${action.name.lowercase()}", ReservationActionRequest(version))
}
