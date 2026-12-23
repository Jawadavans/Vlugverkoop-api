package nl.vlugverkoop.dto

import kotlinx.serialization.Serializable
import nl.vlugverkoop.model.Conversation
import nl.vlugverkoop.model.LiveLocation
import nl.vlugverkoop.model.Message
import nl.vlugverkoop.model.Validatable
import java.time.Duration
import java.time.Instant

private const val MAX_MESSAGE_LENGTH = 1000

@Serializable
data class MessageRequest(val text: String) : Validatable {
    override fun validate(): List<String> =
        if (text.isBlank() || text.length > MAX_MESSAGE_LENGTH) {
            listOf("text must be 1 to $MAX_MESSAGE_LENGTH characters")
        } else {
            emptyList()
        }
}

/** @property mine whether the user who asks wrote it. */
@Serializable
data class MessageResponse(val id: Int, val mine: Boolean, val text: String, val sentAt: String)

/**
 * A conversation as one of the two sees it.
 *
 * @property lastMessage only in the list of conversations.
 */
@Serializable
data class ConversationResponse(
    val id: Int,
    val listingId: Int,
    val vehicleName: String,
    val otherUserId: Int,
    val otherName: String,
    val lastMessage: MessageResponse? = null
)

@Serializable
data class PositionRequest(val latitude: Double, val longitude: Double) : Validatable {
    override fun validate(): List<String> {
        val errors = mutableListOf<String>()
        if (!latitude.isFinite() || latitude !in -90.0..90.0) errors.add("latitude must be -90 to 90")
        if (!longitude.isFinite() || longitude !in -180.0..180.0) errors.add("longitude must be -180 to 180")
        return errors
    }
}

/**
 * A running share. The times are in seconds as the server counts them, so a wrong clock on a
 * phone does not matter.
 */
@Serializable
data class LiveLocationResponse(
    val mine: Boolean,
    val latitude: Double,
    val longitude: Double,
    val secondsAgo: Long,
    val secondsLeft: Long
)

fun LiveLocation.toResponse(userId: Int, now: Instant) = LiveLocationResponse(
    mine = this.userId == userId,
    latitude = latitude,
    longitude = longitude,
    secondsAgo = Duration.between(updatedAt, now).seconds,
    secondsLeft = Duration.between(now, expiresAt).seconds
)

fun Message.toResponse(userId: Int) = MessageResponse(id, senderId == userId, text, sentAt.toString())

fun Conversation.toResponse(userId: Int, lastMessage: Message? = null): ConversationResponse {
    val other = otherThan(userId)
    return ConversationResponse(id, listingId, vehicleName, other.id, other.displayName, lastMessage?.toResponse(userId))
}
