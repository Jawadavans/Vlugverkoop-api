package nl.vlugverkoop.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.dto.toResponse
import nl.vlugverkoop.model.Listing
import nl.vlugverkoop.model.ListingStatus
import nl.vlugverkoop.model.VehicleType
import nl.vlugverkoop.repository.DistrictRepository
import nl.vlugverkoop.repository.ListingRepository
import nl.vlugverkoop.repository.ReservationRepository
import nl.vlugverkoop.security.AUTH_JWT
import nl.vlugverkoop.security.userId
import nl.vlugverkoop.security.userIdOrNull

internal const val LISTING_NOT_FOUND = "Listing not found"

/**
 * Reading listings, and the districts to pick a place from.
 * Placing, changing and removing listings is in [listingChangeRoutes].
 *
 * Error handling:
 * - 404 Not Found: the listing does not exist, or it is withdrawn and you are not the seller
 *   and never asked for it.
 * - 400 Bad Request: the id or a filter is not correct.
 * - 401 Unauthorized: /me/listings without logging in, or a token that is not valid.
 */
fun Route.listingRoutes(
    repository: ListingRepository,
    districts: DistrictRepository,
    reservations: ReservationRepository
) {
    // GET /districts → the places a seller can pick by hand
    get("/districts") {
        call.respond(districts.getAll().map { it.toResponse() })
    }

    // GET /me/listings → your own listings, whatever their status
    authenticate(AUTH_JWT) {
        get("/me/listings") {
            call.respond(repository.findBySeller(call.userId()).map { it.toResponse() })
        }
    }

    route("/listings") {

        // GET /listings → the available listings, optionally filtered
        // Example: /listings?type=SCOOTER&minPrice=1000&maxPrice=2000&search=vespa
        get {
            val query = call.request.queryParameters
            val errors = mutableListOf<String>()
            val type = query.enumOrError<VehicleType>("type", errors)
            val minPrice = query.doubleOrError("minPrice", errors)
            val maxPrice = query.doubleOrError("maxPrice", errors)

            if (errors.isNotEmpty()) {
                call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(errors))
                return@get
            }

            val listings = repository.findAvailable(type, minPrice, maxPrice, query["search"])
            call.respond(listings.map { it.toResponse() })
        }

        // GET /listings/{id} → one listing. Logging in is optional: it only matters for a withdrawn one.
        authenticate(AUTH_JWT, optional = true) {
            get("/{id}") {
                val id = call.parameters["id"]?.toIntOrNull()
                if (id == null) {
                    call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_ID)))
                    return@get
                }

                val listing = repository.getById(id)
                val userId = call.userIdOrNull()
                // Someone who asked for it before can still look it up in their history
                val hidden = listing != null && listing.isHiddenFrom(userId) &&
                    (userId == null || !reservations.hasAsked(listing.id, userId))
                if (listing == null || hidden) {
                    call.respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(LISTING_NOT_FOUND)))
                    return@get
                }
                call.respond(listing.toResponse())
            }
        }
    }
}

/** A withdrawn listing does not exist for others. */
internal fun Listing.isHiddenFrom(userId: Int?): Boolean =
    status == ListingStatus.WITHDRAWN && seller.id != userId
