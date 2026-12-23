package nl.vlugverkoop.dto

import kotlinx.serialization.Serializable
import nl.vlugverkoop.model.Conversation
import nl.vlugverkoop.model.Message
import nl.vlugverkoop.model.Validatable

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

fun Message.toResponse(userId: Int) = MessageResponse(id, senderId == userId, text, sentAt.toString())

fun Conversation.toResponse(userId: Int, lastMessage: Message? = null): ConversationResponse {
    val other = otherThan(userId)
    return ConversationResponse(id, listingId, vehicleName, other.id, other.displayName, lastMessage?.toResponse(userId))
}
