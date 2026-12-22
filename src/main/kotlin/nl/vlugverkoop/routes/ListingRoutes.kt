package nl.vlugverkoop.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.dto.toResponse
import nl.vlugverkoop.model.VehicleType
import nl.vlugverkoop.repository.ListingRepository

private const val LISTING_NOT_FOUND = "Listing not found"

/**
 * Reading listings. Placing, changing and removing them follows in phase 2, after logging in.
 *
 * Error handling:
 * - 404 Not Found: the listing does not exist.
 * - 400 Bad Request: the id or a filter is not correct.
 */
fun Route.listingRoutes(repository: ListingRepository) {
    route("/listings") {

        // GET /listings → the available listings, optionally filtered
        // Example: /listings?type=SCOOTER&minPrice=1000&maxPrice=2000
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

            call.respond(repository.findAvailable(type, minPrice, maxPrice).map { it.toResponse() })
        }

        // GET /listings/{id} → one listing
        get("/{id}") {
            val id = call.parameters["id"]?.toIntOrNull()
            if (id == null) {
                call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_ID)))
                return@get
            }

            val listing = repository.getById(id)
            if (listing == null) {
                call.respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(LISTING_NOT_FOUND)))
                return@get
            }
            call.respond(listing.toResponse())
        }
    }
}
