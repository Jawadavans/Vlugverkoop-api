package nl.vlugverkoop.app.ui.common

import androidx.annotation.StringRes
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.api.ApiException

/**
 * The text for a failed request, in the language of the phone. The server's own English
 * sentences are never shown.
 */
@StringRes
fun ApiException.messageRes(): Int = when (code) {
    "NOT_AVAILABLE" -> R.string.error_not_available
    "ALREADY_REQUESTED" -> R.string.error_already_requested
    "EXPIRED" -> R.string.error_expired
    "CHANGED" -> R.string.error_changed
    "INVALID_STATE" -> R.string.error_invalid_state
    "BUSY" -> R.string.error_busy
    "OWN_LISTING" -> R.string.error_own_listing
    "WRONG_ROLE" -> R.string.error_forbidden
    "ALREADY_REVIEWED" -> R.string.error_already_reviewed
    "TOO_MANY_PHOTOS" -> R.string.error_too_many_photos
    "TOO_MANY_SEARCHES" -> R.string.error_too_many_searches
    "NOT_SHARING" -> R.string.location_ended
    "PLATE_INVALID" -> R.string.error_plate_invalid
    "PLATE_NOT_FOUND" -> R.string.error_plate_not_found
    "UNSUPPORTED_VEHICLE" -> R.string.error_plate_unsupported
    "RDW_UNAVAILABLE" -> R.string.error_rdw_unavailable
    else -> when (status) {
        null -> R.string.error_no_connection
        400 -> R.string.error_invalid
        403 -> R.string.error_forbidden
        404 -> R.string.error_not_found
        409 -> R.string.error_changed
        413 -> R.string.error_photo_too_large
        415 -> R.string.error_photo_type
        422 -> R.string.error_district_not_found
        429 -> R.string.error_too_many_attempts
        else -> R.string.error_server
    }
}
