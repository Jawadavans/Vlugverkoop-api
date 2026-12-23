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

/**
 * A running share of a live location.
 *
 * @property secondsAgo how old the position is, and [secondsLeft] how long the sharing still
 *   runs, both as the server counts.
 */
@Serializable
data class SharedLocation(
    val mine: Boolean,
    val latitude: Double,
    val longitude: Double,
    val secondsAgo: Long,
    val secondsLeft: Long
)

@Serializable
data class PositionRequest(val latitude: Double, val longitude: Double)

@Serializable
data class MessageRequest(val text: String)
