package nl.vlugverkoop.model

import java.time.Instant

/** The chat of one buyer with the seller of one listing. */
data class Conversation(
    val id: Int,
    val listingId: Int,
    /** Brand and model, so the chat can still be named when the listing is withdrawn. */
    val vehicleName: String,
    val buyer: ChatMember,
    val seller: ChatMember
) {
    fun isMember(userId: Int) = userId == buyer.id || userId == seller.id

    /** The one [userId] is talking to. */
    fun otherThan(userId: Int): ChatMember = if (userId == buyer.id) seller else buyer
}

/** Only what the other person may know: never the email address. */
data class ChatMember(val id: Int, val displayName: String)

data class Message(val id: Int, val senderId: Int, val text: String, val sentAt: Instant)
