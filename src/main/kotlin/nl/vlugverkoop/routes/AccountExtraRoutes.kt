package nl.vlugverkoop.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import nl.vlugverkoop.dto.ErrorCode
import nl.vlugverkoop.dto.SavedSearchRequest
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.dto.toResponse
import nl.vlugverkoop.model.Listing
import nl.vlugverkoop.repository.DistrictRepository
import nl.vlugverkoop.repository.FavoriteRepository
import nl.vlugverkoop.repository.ListingRepository
import nl.vlugverkoop.repository.MAX_SAVED_SEARCHES
import nl.vlugverkoop.repository.ReservationRepository
import nl.vlugverkoop.repository.SavedSearchRepository
import nl.vlugverkoop.security.AUTH_JWT
import nl.vlugverkoop.security.userId

private const val SEARCH_NOT_FOUND = "Saved search not found"
private const val INVALID_SEARCH = "request body must be a saved search; unknown fields are not allowed"
private const val UNKNOWN_DISTRICT = "unknown districtCode"
private const val TOO_MANY_SEARCHES = "you can keep at most $MAX_SAVED_SEARCHES searches"

/**
 * Favourites and saved searches: what belongs to your own account. All of it requires logging
 * in, and it is always about the logged-in user.
 *
 * Error handling:
 * - 400 Bad Request: the id or the search is not correct.
 * - 401 Unauthorized: not logged in.
 * - 404 Not Found: no such listing, or no saved search of yours with that id.
 * - 409 Conflict: you already keep the maximum number of searches.
 */
fun Route.accountExtraRoutes(
    listings: ListingRepository,
    reservations: ReservationRepository,
    favorites: FavoriteRepository,
    searches: SavedSearchRepository,
    districts: DistrictRepository
) {
    authenticate(AUTH_JWT) {
        // GET /me/favorites → the listings you marked, last marked first
        get("/me/favorites") {
            val userId = call.userId()
            val ids = favorites.listingIds(userId)
            val found = listings.findByIds(ids)
            val visible = ids.mapNotNull { found[it] }.filter { it.isVisibleTo(userId, reservations) }
            call.respond(visible.map { it.toResponse() })
        }

        // PUT and DELETE /listings/{id}/favorite → marking twice or removing twice is fine
        put("/listings/{id}/favorite") {
            val id = call.intParameterOrRespond("id") ?: return@put
            val listing = listings.getById(id)
            if (listing == null || !listing.isVisibleTo(call.userId(), reservations) ||
                !favorites.add(call.userId(), id)
            ) {
                return@put call.respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(LISTING_NOT_FOUND)))
            }
            call.respond(HttpStatusCode.NoContent)
        }

        delete("/listings/{id}/favorite") {
            val id = call.intParameterOrRespond("id") ?: return@delete
            favorites.remove(call.userId(), id)
            call.respond(HttpStatusCode.NoContent)
        }

        get("/me/searches") {
            call.respond(searches.findByUser(call.userId()).map { it.toResponse() })
        }

        post("/me/searches") {
            val request = call.receiveOrNull<SavedSearchRequest>()
                ?: return@post call.badRequest(listOf(INVALID_SEARCH))
            val errors = request.validate().toMutableList()
            if (request.districtCode != null && districts.find(request.districtCode) == null) {
                errors.add(UNKNOWN_DISTRICT)
            }
            if (errors.isNotEmpty()) return@post call.badRequest(errors)

            val id = searches.add(call.userId(), request)
                ?: return@post call.respond(HttpStatusCode.Conflict, ValidationErrorResponse(listOf(TOO_MANY_SEARCHES), ErrorCode.TOO_MANY_SEARCHES))
            val saved = searches.findByUser(call.userId()).first { it.id == id }
            call.respond(HttpStatusCode.Created, saved.toResponse())
        }

        delete("/me/searches/{id}") {
            val id = call.intParameterOrRespond("id") ?: return@delete
            if (!searches.remove(call.userId(), id)) {
                return@delete call.respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(SEARCH_NOT_FOUND)))
            }
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

private suspend fun Listing.isVisibleTo(userId: Int, reservations: ReservationRepository): Boolean =
    !isHiddenFrom(userId) || reservations.hasAsked(id, userId)

private suspend fun ApplicationCall.badRequest(errors: List<String>) =
    respond(HttpStatusCode.BadRequest, ValidationErrorResponse(errors))

private suspend fun ApplicationCall.intParameterOrRespond(name: String): Int? {
    val value = parameters[name]?.toIntOrNull()
    if (value == null) badRequest(listOf(INVALID_ID))
    return value
}
