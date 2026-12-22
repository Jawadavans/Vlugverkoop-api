package nl.vlugverkoop.routes

import io.ktor.http.CacheControl
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.cacheControl
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.readByteArray
import nl.vlugverkoop.dto.ErrorCode
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.dto.toResponse
import nl.vlugverkoop.model.ListingStatus
import nl.vlugverkoop.photo.MAX_PHOTO_BYTES
import nl.vlugverkoop.photo.PhotoResult
import nl.vlugverkoop.photo.PhotoStorage
import nl.vlugverkoop.photo.processPhoto
import nl.vlugverkoop.repository.ListingRepository
import nl.vlugverkoop.repository.MAX_PHOTOS_PER_LISTING
import nl.vlugverkoop.repository.PhotoChange
import nl.vlugverkoop.repository.PhotoRepository
import nl.vlugverkoop.repository.ReservationRepository
import nl.vlugverkoop.security.AUTH_JWT
import nl.vlugverkoop.security.userId
import nl.vlugverkoop.security.userIdOrNull

private const val PHOTO_NOT_FOUND = "Photo not found"
private const val TOO_LARGE = "a photo may be at most 10 MB and 50 megapixels"
private const val NOT_AN_IMAGE = "send a JPEG or PNG picture as the request body"
private const val ONLY_AVAILABLE = "photos can only be changed while the listing is available"
private const val FULL = "a listing has at most $MAX_PHOTOS_PER_LISTING photos"
private const val CACHE_SECONDS = 3600

/**
 * The photos of a listing.
 *
 * Error handling:
 * - 401 Unauthorized: changing without logging in.
 * - 403 Forbidden: the listing of someone else.
 * - 404 Not Found: no such listing or photo.
 * - 409 Conflict: the listing is not available, or already has the maximum number of photos.
 * - 413 Payload Too Large: too many bytes or pixels.
 * - 415 Unsupported Media Type: not a JPEG or PNG picture, whatever it calls itself.
 */
fun Route.photoRoutes(
    listings: ListingRepository,
    photos: PhotoRepository,
    storage: PhotoStorage,
    reservations: ReservationRepository
) {
    // GET /photos/{id} → the picture. Visible to whoever may see the listing.
    authenticate(AUTH_JWT, optional = true) {
        get("/photos/{id}") {
            val id = call.parameters["id"]?.toIntOrNull()
            val photo = id?.let { photos.find(it) }
            val listing = photo?.let { listings.getById(it.listingId) }
            val userId = call.userIdOrNull()
            val hidden = listing == null || (listing.isHiddenFrom(userId) &&
                (userId == null || !reservations.hasAsked(listing.id, userId)))
            val bytes = if (photo == null || hidden) null else storage.read(photo.fileName)
            if (bytes == null) {
                call.respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(PHOTO_NOT_FOUND)))
                return@get
            }
            call.response.cacheControl(CacheControl.MaxAge(CACHE_SECONDS, visibility = CacheControl.Visibility.Private))
            call.respondBytes(bytes, ContentType.Image.JPEG)
        }
    }

    authenticate(AUTH_JWT) {
        // POST /listings/{id}/photos → the request body is the picture itself
        post("/listings/{id}/photos") {
            // Owner and status first, so nobody else makes the server process pictures
            val listing = call.ownListingOrRespond(listings) ?: return@post
            if (listing.status != ListingStatus.AVAILABLE) {
                return@post call.respondPhotoChange(PhotoChange.LISTING_NOT_AVAILABLE)
            }
            if (listing.photoIds.size >= MAX_PHOTOS_PER_LISTING) {
                return@post call.respondPhotoChange(PhotoChange.TOO_MANY)
            }

            val upload = call.readAtMost(MAX_PHOTO_BYTES)
                ?: return@post call.respondError(HttpStatusCode.PayloadTooLarge, TOO_LARGE)
            val jpeg = when (val result = withContext(Dispatchers.Default) { processPhoto(upload) }) {
                is PhotoResult.Ok -> result.jpeg
                PhotoResult.NotAnImage ->
                    return@post call.respondError(HttpStatusCode.UnsupportedMediaType, NOT_AN_IMAGE)
                PhotoResult.TooManyPixels ->
                    return@post call.respondError(HttpStatusCode.PayloadTooLarge, TOO_LARGE)
            }

            // The file first, then the row; a row never points to a missing file
            val fileName = storage.save(jpeg)
            var change: PhotoChange? = null
            try {
                change = photos.add(listing.id, fileName)
            } finally {
                if (change != PhotoChange.DONE) storage.delete(listOf(fileName))
            }
            if (change != PhotoChange.DONE) return@post call.respondPhotoChange(checkNotNull(change))

            call.respond(HttpStatusCode.Created, checkNotNull(listings.getById(listing.id)).toResponse())
        }

        // DELETE /listings/{id}/photos/{photoId}
        delete("/listings/{id}/photos/{photoId}") {
            val listing = call.ownListingOrRespond(listings) ?: return@delete
            val photoId = call.parameters["photoId"]?.toIntOrNull()
                ?: return@delete call.respondError(HttpStatusCode.BadRequest, INVALID_ID)

            val photo = photos.find(photoId)
            val change = photos.remove(listing.id, photoId)
            if (change != PhotoChange.DONE) return@delete call.respondPhotoChange(change)

            storage.delete(listOfNotNull(photo?.fileName))
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

/** The body, or null when it is longer than [limit]. The Content-Length header is not trusted. */
private suspend fun ApplicationCall.readAtMost(limit: Int): ByteArray? {
    val bytes = receiveChannel().readRemaining(limit + 1L).readByteArray()
    return bytes.takeIf { it.size <= limit }
}

private suspend fun ApplicationCall.respondError(status: HttpStatusCode, message: String) =
    respond(status, ValidationErrorResponse(listOf(message)))

private suspend fun ApplicationCall.respondPhotoChange(change: PhotoChange) = when (change) {
    PhotoChange.LISTING_NOT_AVAILABLE ->
        respond(HttpStatusCode.Conflict, ValidationErrorResponse(listOf(ONLY_AVAILABLE), ErrorCode.NOT_AVAILABLE))
    PhotoChange.TOO_MANY ->
        respond(HttpStatusCode.Conflict, ValidationErrorResponse(listOf(FULL), ErrorCode.TOO_MANY_PHOTOS))
    PhotoChange.NOT_FOUND -> respondError(HttpStatusCode.NotFound, PHOTO_NOT_FOUND)
    PhotoChange.DONE -> error("Nothing to report")
}
