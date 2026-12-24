package nl.vlugverkoop.app.ui.photo

import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.ListingRepository
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.ui.common.messageRes

/** Reads and sends one photo. @return null when it worked, otherwise the string resource to show. */
suspend fun ListingRepository.uploadPhoto(listingId: Int, read: suspend () -> ByteArray?): Int? {
    val jpeg = read() ?: return R.string.error_photo_unreadable
    return try {
        addPhoto(listingId, jpeg)
        null
    } catch (e: ApiException) {
        e.messageRes()
    }
}
