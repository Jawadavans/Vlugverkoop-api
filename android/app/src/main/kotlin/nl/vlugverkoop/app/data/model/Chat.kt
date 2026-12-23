package nl.vlugverkoop.app.data.model

import kotlinx.serialization.Serializable

/** @property mine whether you wrote it. */
@Serializable
data class ChatMessage(val id: Int, val mine: Boolean, val text: String, val sentAt: String)

/** A chat with one other person about one listing. */
@Serializable
data class Conversation(
    val id: Int,
    val listingId: Int,
    val vehicleName: String,
    val otherUserId: Int,
    val otherName: String,
    val lastMessage: ChatMessage? = null
)

@Serializable
data class MessageRequest(val text: String)
