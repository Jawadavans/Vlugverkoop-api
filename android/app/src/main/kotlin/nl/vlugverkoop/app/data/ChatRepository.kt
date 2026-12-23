package nl.vlugverkoop.app.data

import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.model.ChatMessage
import nl.vlugverkoop.app.data.model.Conversation
import nl.vlugverkoop.app.data.model.MessageRequest

/** Chats between a buyer and a seller. Nothing of it is kept on the phone. */
interface ChatRepository {
    /** Your chat with the seller of this listing; made when there is none. */
    suspend fun open(listingId: Int): Conversation
    suspend fun all(): List<Conversation>
    suspend fun get(conversationId: Int): Conversation

    /** The messages after the message with id [after], oldest first; at most [PAGE] of them. */
    suspend fun messages(conversationId: Int, after: Int): List<ChatMessage>
    suspend fun send(conversationId: Int, text: String)

    companion object {
        /** How many messages the server gives at most in one answer. */
        const val PAGE = 100
    }
}

class ApiChatRepository(private val api: ApiClient) : ChatRepository {

    override suspend fun open(listingId: Int): Conversation =
        api.call(HttpMethod.Post, "listings/$listingId/conversations")

    override suspend fun all(): List<Conversation> = api.call(HttpMethod.Get, "me/conversations")

    override suspend fun get(conversationId: Int): Conversation =
        api.call(HttpMethod.Get, "conversations/$conversationId")

    override suspend fun messages(conversationId: Int, after: Int): List<ChatMessage> =
        api.call(HttpMethod.Get, "conversations/$conversationId/messages") {
            url.parameters.append("after", after.toString())
        }

    override suspend fun send(conversationId: Int, text: String) {
        api.send(HttpMethod.Post, "conversations/$conversationId/messages") {
            contentType(ContentType.Application.Json)
            setBody(MessageRequest(text))
        }
    }
}
