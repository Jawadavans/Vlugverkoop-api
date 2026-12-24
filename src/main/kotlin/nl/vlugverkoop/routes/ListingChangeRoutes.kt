package nl.vlugverkoop.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import nl.vlugverkoop.dto.CreateListingRequest
import nl.vlugverkoop.dto.ErrorCode
import nl.vlugverkoop.dto.ListingConflictResponse
import nl.vlugverkoop.dto.UpdateListingRequest
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.dto.toResponse
import nl.vlugverkoop.dto.validated
import nl.vlugverkoop.location.LocationResolver
import nl.vlugverkoop.model.Listing
import nl.vlugverkoop.photo.PhotoStorage
import nl.vlugverkoop.model.ListingStatus
import nl.vlugverkoop.repository.ListingRepository
import nl.vlugverkoop.repository.RemoveResult
import nl.vlugverkoop.security.AUTH_JWT
import nl.vlugverkoop.security.userId

private const val INVALID_BODY = "request body must be valid listing JSON; unknown fields are not allowed"
private const val NOT_YOUR_LISTING = "only the seller can change or delete this listing"
private const val TYPE_CANNOT_CHANGE = "the type of the vehicle cannot change"
private const val CHANGED_MEANWHILE = "the listing was changed in the meantime, check the new data and try again"
private const val NOT_AVAILABLE = "only an available listing can be changed"
private const val CANNOT_REMOVE = "a reserved, sold or withdrawn listing cannot be deleted"

/**
 * Placing, changing and deleting listings. All of it requires logging in, and the seller is
 * always the logged-in user.
 *
 * Error handling:
 * - 400 Bad Request: the data in the request is not correct.
 * - 401 Unauthorized: not logged in.
 * - 403 Forbidden: logged in, but it is the listing of someone else.
 * - 404 Not Found: the listing does not exist.
 * - 409 Conflict: the listing changed in the meantime, or is reserved, sold or withdrawn.
 * - 422 Unprocessable Entity: the district could not be determined from the coordinates.
 */
fun Route.listingChangeRoutes(
    repository: ListingRepository,
    locations: LocationResolver,
    storage: PhotoStorage
) {
    authenticate(AUTH_JWT) {
        route("/listings") {

            // POST /listings → places a listing with its vehicle
            post {
                val request = call.receiveOrNull<CreateListingRequest>()
                if (request == null) {
                    call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_BODY)))
                    return@post
                }
                val (vehicle, vehicleErrors) = request.vehicle.validated()
                val errors = vehicleErrors + request.locationErrors(required = true)
                if (vehicle == null || errors.isNotEmpty()) {
                    call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(errors))
                    return@post
                }

                // May ask PDOK, so this happens before the database transaction
                val location = checkNotNull(
                    locations.resolve(request.districtCode, request.latitude, request.longitude)
                )
                val id = repository.add(call.userId(), vehicle, location)
                call.respond(HttpStatusCode.Created, checkNotNull(repository.getById(id)).toResponse())
            }

            // PUT /listings/{id} → changes your own listing, if it did not change since you read it
            put("/{id}") {
                val listing = call.ownListingOrRespond(repository) ?: return@put

                val request = call.receiveOrNull<UpdateListingRequest>()
                if (request == null) {
                    call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_BODY)))
                    return@put
                }
                val (vehicle, vehicleErrors) = request.vehicle.validated()
                val errors = vehicleErrors + request.locationErrors(required = false)
                if (vehicle == null || errors.isNotEmpty()) {
                    call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(errors))
                    return@put
                }
                if (vehicle::class != listing.vehicle::class) {
                    call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(TYPE_CANNOT_CHANGE)))
                    return@put
                }

                val location = locations.resolve(request.districtCode, request.latitude, request.longitude)
                val changed = repository.update(listing.id, request.version, vehicle, location)

                // Read again: after a conflict this shows what someone else did
                val current = repository.getById(listing.id)
                if (current == null) {
                    call.respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(LISTING_NOT_FOUND)))
                    return@put
                }
                if (!changed) {
                    val (reason, code) =
                        if (current.status == ListingStatus.AVAILABLE) CHANGED_MEANWHILE to ErrorCode.CHANGED
                        else NOT_AVAILABLE to ErrorCode.NOT_AVAILABLE
                    call.respond(
                        HttpStatusCode.Conflict,
                        ListingConflictResponse(listOf(reason), current.toResponse(), code)
                    )
                    return@put
                }
                call.respond(current.toResponse())
            }

            // DELETE /listings/{id} → removes your own listing; with reservations it is withdrawn
            delete("/{id}") {
                val listing = call.ownListingOrRespond(repository) ?: return@delete

                val removal = repository.remove(listing.id)
                // Only now that the rows are gone for good
                storage.delete(removal.deletedPhotoFiles)
                when (removal.result) {
                    RemoveResult.REMOVED -> call.respond(HttpStatusCode.NoContent)
                    RemoveResult.NOT_FOUND ->
                        call.respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(LISTING_NOT_FOUND)))
                    RemoveResult.NOT_AVAILABLE -> call.respond(
                        HttpStatusCode.Conflict,
                        ListingConflictResponse(
                            listOf(CANNOT_REMOVE),
                            checkNotNull(repository.getById(listing.id)).toResponse(),
                            ErrorCode.NOT_AVAILABLE
                        )
                    )
                }
            }
        }
    }
}

/**
 * The listing in the URL, when it belongs to the logged-in user. Otherwise the error is
 * already sent (400, 404 or 403) and this returns null.
 */
internal suspend fun ApplicationCall.ownListingOrRespond(repository: ListingRepository): Listing? {
    val id = parameters["id"]?.toIntOrNull()
    if (id == null) {
        respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_ID)))
        return null
    }
    val listing = repository.getById(id)
    if (listing == null || listing.isHiddenFrom(userId())) {
        respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(LISTING_NOT_FOUND)))
        return null
    }
    if (listing.seller.id != userId()) {
        respond(HttpStatusCode.Forbidden, ValidationErrorResponse(listOf(NOT_YOUR_LISTING)))
        return null
    }
    return listing
}
