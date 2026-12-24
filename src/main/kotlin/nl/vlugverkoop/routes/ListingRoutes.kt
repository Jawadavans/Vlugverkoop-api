package nl.vlugverkoop.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.dto.toResponse
import nl.vlugverkoop.location.distanceKm
import nl.vlugverkoop.model.Listing
import kotlin.math.round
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
        // With latitude and longitude, listings get a distance and the nearest come first;
        // maxDistanceKm then leaves out what is further away
        get {
            val query = call.request.queryParameters
            val errors = mutableListOf<String>()
            val type = query.enumOrError<VehicleType>("type", errors)
            val minPrice = query.doubleOrError("minPrice", errors)
            val maxPrice = query.doubleOrError("maxPrice", errors)
            val latitude = query.doubleOrError("latitude", errors)
            val longitude = query.doubleOrError("longitude", errors)
            val maxDistance = query.doubleOrError("maxDistanceKm", errors)
            errors.addAll(originErrors(latitude, longitude, maxDistance))

            if (errors.isNotEmpty()) {
                call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(errors))
                return@get
            }

            val listings = repository.findAvailable(type, minPrice, maxPrice, query["search"])
            if (latitude == null || longitude == null) {
                call.respond(listings.map { it.toResponse() })
                return@get
            }
            // To the centre of the district, never to the vehicle: otherwise asking from three
            // places would give away where the seller lives
            val nearest = listings
                .map { it to distanceKm(latitude, longitude, it.district.centerLatitude, it.district.centerLongitude) }
                .filter { (_, distance) -> maxDistance == null || distance <= maxDistance }
                .sortedBy { (_, distance) -> distance }
            call.respond(nearest.map { (listing, distance) -> listing.toResponse(round(distance * 10) / 10) })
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

/** The point to measure from: both numbers or neither, and only then a maximum distance. */
private fun originErrors(latitude: Double?, longitude: Double?, maxDistance: Double?): List<String> {
    val errors = mutableListOf<String>()
    if ((latitude == null) != (longitude == null)) {
        errors.add("latitude and longitude must be sent together")
    }
    // "NaN" and "Infinity" are read as numbers, and pass a range check written the other way round
    if ((latitude != null && !(latitude >= -90 && latitude <= 90)) ||
        (longitude != null && !(longitude >= -180 && longitude <= 180))
    ) {
        errors.add("latitude or longitude is out of range")
    }
    if (maxDistance != null) {
        if (latitude == null || longitude == null) errors.add("maxDistanceKm needs latitude and longitude")
        if (!(maxDistance > 0 && maxDistance.isFinite())) errors.add("maxDistanceKm must be above 0")
    }
    return errors
}

/** A withdrawn listing does not exist for others. */
internal fun Listing.isHiddenFrom(userId: Int?): Boolean =
    status == ListingStatus.WITHDRAWN && seller.id != userId
