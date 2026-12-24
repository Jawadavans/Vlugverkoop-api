package nl.vlugverkoop.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import nl.vlugverkoop.dto.ErrorCode
import nl.vlugverkoop.dto.ReportRequest
import nl.vlugverkoop.dto.ReviewRequest
import nl.vlugverkoop.dto.SellerReviewsResponse
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.dto.toResponse
import nl.vlugverkoop.model.ReservationStatus
import nl.vlugverkoop.model.status
import nl.vlugverkoop.repository.ListingRepository
import nl.vlugverkoop.repository.ReportRepository
import nl.vlugverkoop.repository.ReservationRepository
import nl.vlugverkoop.repository.ReviewRepository
import nl.vlugverkoop.repository.UserRepository
import nl.vlugverkoop.security.AUTH_JWT
import nl.vlugverkoop.security.userId
import kotlin.math.round

private const val RESERVATION_NOT_FOUND = "Reservation not found"
private const val USER_NOT_FOUND = "User not found"
private const val INVALID_REVIEW = "request body must be a review with a rating and a text"
private const val INVALID_REPORT = "request body must be a report with a reason"

/**
 * Reviews of sellers, and reporting abuse.
 *
 * Error handling:
 * - 400 Bad Request: the id or the body is not correct.
 * - 401 Unauthorized: not logged in.
 * - 403 Forbidden: the seller cannot review their own sale; you cannot report yourself.
 * - 404 Not Found: no such user or listing, or a reservation that is not yours.
 * - 409 Conflict: the reservation is not completed, or it has a review already.
 */
fun Route.reviewRoutes(
    users: UserRepository,
    listings: ListingRepository,
    reservations: ReservationRepository,
    reviews: ReviewRepository,
    reports: ReportRepository
) {
    // GET /users/{id}/reviews → what buyers said about this seller; no account needed
    get("/users/{id}/reviews") {
        val id = call.idOrRespond() ?: return@get
        val user = users.findById(id)
            ?: return@get call.problem(HttpStatusCode.NotFound, USER_NOT_FOUND)
        val found = reviews.findBySeller(id)
        val average = if (found.isEmpty()) null else round(found.map { it.rating }.average() * 10) / 10
        // Only the display name: never the email address
        call.respond(
            SellerReviewsResponse(user.id, user.displayName, average, found.size, found.map { it.toResponse() })
        )
    }

    authenticate(AUTH_JWT) {
        // GET /reservations/{id}/review → the review of your reservation, or 404
        get("/reservations/{id}/review") {
            val id = call.idOrRespond() ?: return@get
            val review = reservations.findForUser(id, call.userId())?.let { reviews.findByReservation(id) }
                ?: return@get call.problem(HttpStatusCode.NotFound, RESERVATION_NOT_FOUND)
            call.respond(review.toResponse())
        }

        post("/reservations/{id}/review") {
            val id = call.idOrRespond() ?: return@post
            val request = call.receiveOrNull<ReviewRequest>()
                ?: return@post call.problem(HttpStatusCode.BadRequest, INVALID_REVIEW)
            val errors = request.validate()
            if (errors.isNotEmpty()) {
                return@post call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(errors))
            }

            val reservation = reservations.findForUser(id, call.userId())
                ?: return@post call.problem(HttpStatusCode.NotFound, RESERVATION_NOT_FOUND)
            if (reservation.buyer.id != call.userId()) {
                return@post call.problem(
                    HttpStatusCode.Forbidden, "only the buyer can review", ErrorCode.WRONG_ROLE
                )
            }
            // Completed is the end: it cannot change any more after this check
            if (reservation.reservation.state.status != ReservationStatus.COMPLETED) {
                return@post call.problem(
                    HttpStatusCode.Conflict, "the reservation is not completed", ErrorCode.INVALID_STATE
                )
            }
            if (!reviews.add(reservation.listing.id, id, request.rating, request.text.trim())) {
                return@post call.problem(
                    HttpStatusCode.Conflict, "you already reviewed this", ErrorCode.ALREADY_REVIEWED
                )
            }
            call.respond(HttpStatusCode.Created, checkNotNull(reviews.findByReservation(id)).toResponse())
        }

        post("/listings/{id}/reports") {
            val id = call.idOrRespond() ?: return@post
            val request = call.reportOrRespond() ?: return@post
            val listing = listings.getById(id)
            if (listing == null || (listing.isHiddenFrom(call.userId()) && !reservations.hasAsked(id, call.userId()))) {
                return@post call.problem(HttpStatusCode.NotFound, LISTING_NOT_FOUND)
            }
            if (listing.seller.id == call.userId()) {
                return@post call.problem(
                    HttpStatusCode.Forbidden, "you cannot report your own listing", ErrorCode.OWN_LISTING
                )
            }
            reports.add(call.userId(), id, null, request.reason, request.details)
            call.respond(HttpStatusCode.NoContent)
        }

        post("/users/{id}/reports") {
            val id = call.idOrRespond() ?: return@post
            val request = call.reportOrRespond() ?: return@post
            if (users.findById(id) == null) return@post call.problem(HttpStatusCode.NotFound, USER_NOT_FOUND)
            if (id == call.userId()) {
                return@post call.problem(HttpStatusCode.Forbidden, "you cannot report yourself")
            }
            reports.add(call.userId(), null, id, request.reason, request.details)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

private suspend fun ApplicationCall.problem(status: HttpStatusCode, message: String, code: ErrorCode? = null) =
    respond(status, ValidationErrorResponse(listOf(message), code))

private suspend fun ApplicationCall.idOrRespond(): Int? {
    val id = parameters["id"]?.toIntOrNull()
    if (id == null) problem(HttpStatusCode.BadRequest, INVALID_ID)
    return id
}

private suspend fun ApplicationCall.reportOrRespond(): ReportRequest? {
    val request = receiveOrNull<ReportRequest>()
    val errors = request?.validate() ?: listOf(INVALID_REPORT)
    if (errors.isNotEmpty()) {
        respond(HttpStatusCode.BadRequest, ValidationErrorResponse(errors))
        return null
    }
    return request
}
