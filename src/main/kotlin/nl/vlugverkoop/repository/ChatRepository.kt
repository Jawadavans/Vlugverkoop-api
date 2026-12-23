package nl.vlugverkoop.repository

import nl.vlugverkoop.database.Conversations
import nl.vlugverkoop.database.Listings
import nl.vlugverkoop.database.Messages
import nl.vlugverkoop.database.Users
import nl.vlugverkoop.database.Vehicles
import nl.vlugverkoop.database.lockListing
import nl.vlugverkoop.database.query
import nl.vlugverkoop.model.ChatMember
import nl.vlugverkoop.model.Conversation
import nl.vlugverkoop.model.Message
import nl.vlugverkoop.reservation.TRANSACTION_ATTEMPTS
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.time.Clock
import java.time.Instant

/** At most this many messages per request; the app asks again for the rest. */
const val MESSAGES_PER_REQUEST = 100

class ChatRepository(private val database: Database, private val clock: Clock) {

    /**
     * The conversation of this buyer about this listing, made when there is none yet.
     * The listing lock keeps two taps at once from making two.
     *
     * @return its id and whether it is new, or null when the listing is gone.
     */
    suspend fun findOrCreate(listingId: Int, buyerId: Int): Pair<Int, Boolean>? = database.query {
        maxAttempts = TRANSACTION_ATTEMPTS
        if (lockListing(listingId) == null) return@query null
        val found = Conversations.select(Conversations.id)
            .where { (Conversations.listingId eq listingId) and (Conversations.buyerId eq buyerId) }
            .singleOrNull()
        if (found != null) {
            found[Conversations.id].value to false
        } else {
            Conversations.insertAndGetId {
                it[Conversations.listingId] = listingId
                it[Conversations.buyerId] = buyerId
                it[createdAt] = clock.millis()
            }.value to true
        }
    }

    /** The conversation, or null when it does not exist or [userId] takes no part in it. */
    suspend fun findForUser(id: Int, userId: Int): Conversation? = database.query {
        conversations(Conversations.id eq id).singleOrNull()?.takeIf { it.isMember(userId) }
    }

    /**
     * Every conversation of [userId] with at least one message, with that last message,
     * the newest first.
     */
    suspend fun findByUser(userId: Int): List<Pair<Conversation, Message>> = database.query {
        conversations((Conversations.buyerId eq userId) or (Listings.sellerId eq userId))
            .mapNotNull { conversation ->
                Messages.selectAll().where { Messages.conversationId eq conversation.id }
                    .orderBy(Messages.id, SortOrder.DESC).limit(1)
                    .singleOrNull()?.let { conversation to it.toMessage() }
            }
            .sortedByDescending { (_, last) -> last.id }
    }

    /** The messages after the message with id [after], oldest first. */
    suspend fun messages(conversationId: Int, after: Int): List<Message> = database.query {
        Messages.selectAll()
            .where { (Messages.conversationId eq conversationId) and (Messages.id greater after) }
            .orderBy(Messages.id)
            .limit(MESSAGES_PER_REQUEST)
            .map { it.toMessage() }
    }

    /**
     * Stores a message. The listing lock makes messages of one conversation get their ids in
     * the order in which they become visible, so a reader that asks "after id X" misses none.
     */
    suspend fun addMessage(conversation: Conversation, senderId: Int, text: String): Message = database.query {
        maxAttempts = TRANSACTION_ATTEMPTS
        checkNotNull(lockListing(conversation.listingId))
        val sentAt = clock.millis()
        val id = Messages.insertAndGetId {
            it[conversationId] = conversation.id
            it[Messages.senderId] = senderId
            it[messageText] = text
            it[Messages.sentAt] = sentAt
        }.value
        Message(id, senderId, text, Instant.ofEpochMilli(sentAt))
    }

    /** Must be called inside a transaction. */
    private fun conversations(condition: Op<Boolean>): List<Conversation> {
        val rows = Conversations
            .join(Listings, JoinType.INNER, Conversations.listingId, Listings.id)
            .join(Vehicles, JoinType.INNER, Listings.vehicleId, Vehicles.id)
            .select(
                Conversations.id, Conversations.listingId, Conversations.buyerId, Listings.sellerId,
                Vehicles.brand, Vehicles.model
            )
            .where { condition }
            .toList()
        return rows.map {
            Conversation(
                id = it[Conversations.id].value,
                listingId = it[Conversations.listingId].value,
                vehicleName = "${it[Vehicles.brand]} ${it[Vehicles.model]}",
                buyer = member(it[Conversations.buyerId].value),
                seller = member(it[Listings.sellerId].value)
            )
        }
    }

    /** Only the id and the display name are read. */
    private fun member(userId: Int): ChatMember = Users.select(Users.id, Users.displayName)
        .where { Users.id eq userId }
        .single()
        .let { ChatMember(userId, it[Users.displayName]) }

    private fun ResultRow.toMessage() = Message(
        id = this[Messages.id].value,
        senderId = this[Messages.senderId].value,
        text = this[Messages.messageText],
        sentAt = Instant.ofEpochMilli(this[Messages.sentAt])
    )
}
