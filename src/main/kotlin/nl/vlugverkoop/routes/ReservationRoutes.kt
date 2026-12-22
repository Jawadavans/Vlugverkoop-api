package nl.vlugverkoop.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import nl.vlugverkoop.dto.ReservationActionRequest
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.dto.toResponse
import nl.vlugverkoop.model.ReservationAction
import nl.vlugverkoop.model.ReservationNotFoundException
import nl.vlugverkoop.model.Role
import nl.vlugverkoop.repository.ReservationRepository
import nl.vlugverkoop.reservation.ReservationService
import nl.vlugverkoop.security.AUTH_JWT
import nl.vlugverkoop.security.userId
import java.time.Clock

private const val INVALID_ACTION_BODY = """send the version of the reservation, for example {"version": 0}"""
private const val ROLE_REQUIRED = "role must be buyer or seller"

/**
 * Asking for a vehicle and answering such a request. All of it requires logging in.
 *
 * Error handling (the exceptions are turned into answers in StatusPages):
 * - 400 Bad Request: the id, the role or the version is missing or not correct.
 * - 401 Unauthorized: not logged in.
 * - 403 Forbidden: your own listing, or an action that belongs to the other side.
 * - 404 Not Found: no such listing or reservation; also when the reservation is not yours.
 * - 409 Conflict: not available, expired, already asked, not possible in this state, or changed
 *   in the meantime.
 */
fun Route.reservationRoutes(
    reservations: ReservationService,
    repository: ReservationRepository,
    clock: Clock
) {
    authenticate(AUTH_JWT) {
        // POST /listings/{id}/reservations → the logged-in user asks for the vehicle
        post("/listings/{id}/reservations") {
            val listingId = call.idOrRespond() ?: return@post
            val id = reservations.request(listingId, call.userId())
            call.respondReservation(id, repository, clock, HttpStatusCode.Created)
        }

        // GET /me/reservations?role=buyer or seller → your history, newest first
        get("/me/reservations") {
            val errors = mutableListOf<String>()
            val role = call.request.queryParameters.enumOrError<Role>("role", errors)
            if (role == null) {
                call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(ROLE_REQUIRED)))
                return@get
            }
            // Never show a reservation as open when its time has passed
            reservations.expireAllDue()
            val now = clock.instant()
            call.respond(repository.findByUser(call.userId(), role).map { it.toResponse(call.userId(), now) })
        }

        // GET /reservations/{id} → one reservation, only for its buyer and seller
        get("/reservations/{id}") {
            val id = call.idOrRespond() ?: return@get
            val found = repository.findForUser(id, call.userId()) ?: throw ReservationNotFoundException()
            reservations.expireDue(found.listing.id)
            call.respondReservation(id, repository, clock)
        }

        // POST /reservations/{id}/accept, /reject, /cancel and /complete
        for (action in ReservationAction.entries) {
            post("/reservations/{id}/${action.name.lowercase()}") {
                val id = call.idOrRespond() ?: return@post
                val request = call.receiveOrNull<ReservationActionRequest>()
                if (request == null) {
                    call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_ACTION_BODY)))
                    return@post
                }
                reservations.perform(action, id, call.userId(), request.version)
                call.respondReservation(id, repository, clock)
            }
        }
    }
}

/** The number in the URL, or null after answering 400. */
private suspend fun ApplicationCall.idOrRespond(): Int? {
    val id = parameters["id"]?.toIntOrNull()
    if (id == null) {
        respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_ID)))
    }
    return id
}

private suspend fun ApplicationCall.respondReservation(
    id: Int,
    repository: ReservationRepository,
    clock: Clock,
    status: HttpStatusCode = HttpStatusCode.OK
) {
    val details = repository.findForUser(id, userId()) ?: throw ReservationNotFoundException()
    respond(status, details.toResponse(userId(), clock.instant()))
}
