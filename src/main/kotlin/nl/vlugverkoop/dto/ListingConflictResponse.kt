package nl.vlugverkoop.dto

import kotlinx.serialization.Serializable

/**
 * Sent with 409 Conflict: the reason, and the listing as it is now, so the app can show
 * the new data.
 */
@Serializable
data class ListingConflictResponse(
    val errors: List<String>,
    val listing: ListingResponse,
    val code: ErrorCode
)
