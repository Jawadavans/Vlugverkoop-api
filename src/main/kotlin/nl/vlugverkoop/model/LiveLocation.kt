package nl.vlugverkoop.model

import java.time.Duration
import java.time.Instant

/** Sharing stops by itself after this time. */
val MAX_SHARE: Duration = Duration.ofMinutes(30)

/**
 * The app sends its position every few seconds while it is open. When nothing arrived for this
 * long, the app was closed or lost its connection, and the sharing ends.
 */
val MAX_SILENCE: Duration = Duration.ofSeconds(60)

/** Where [userId] is, shared in one conversation. */
data class LiveLocation(
    val userId: Int,
    val latitude: Double,
    val longitude: Double,
    val updatedAt: Instant,
    val expiresAt: Instant
)
