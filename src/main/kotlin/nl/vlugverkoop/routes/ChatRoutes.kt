package nl.vlugverkoop.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import nl.vlugverkoop.dto.ErrorCode
import nl.vlugverkoop.dto.MessageRequest
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.dto.toResponse
import nl.vlugverkoop.model.Conversation
import nl.vlugverkoop.repository.ChatRepository
import nl.vlugverkoop.repository.ListingRepository
import nl.vlugverkoop.repository.ReservationRepository
import nl.vlugverkoop.security.AUTH_JWT
import nl.vlugverkoop.security.userId

private const val CONVERSATION_NOT_FOUND = "Conversation not found"
private const val INVALID_MESSAGE = "request body must be a message with a text"
private const val INVALID_AFTER = "after must be the id of a message"

/**
 * Chat between a buyer and a seller about one listing. Everything requires logging in. The app
 * asks every few seconds for new messages (polling).
 *
 * Error handling:
 * - 400 Bad Request: the id, "after" or the body is not correct.
 * - 401 Unauthorized: not logged in.
 * - 403 Forbidden: a chat about your own listing.
 * - 404 Not Found: no such listing, or a conversation that is not yours.
 */
fun Route.chatRoutes(
    chats: ChatRepository,
    listings: ListingRepository,
    reservations: ReservationRepository
) {
    authenticate(AUTH_JWT) {
        // POST /listings/{id}/conversations → your chat with the seller; 201 when it is new
        post("/listings/{id}/conversations") {
            val listingId = call.intParameter("id") ?: return@post
            val userId = call.userId()
            val listing = listings.getById(listingId)
            // The same rule as for looking at it: a withdrawn listing does not exist for others
            if (listing == null || (listing.isHiddenFrom(userId) && !reservations.hasAsked(listingId, userId))) {
                return@post call.problem(HttpStatusCode.NotFound, LISTING_NOT_FOUND)
            }
            if (listing.seller.id == userId) {
                return@post call.problem(
                    HttpStatusCode.Forbidden, "you cannot start a chat about your own listing", ErrorCode.OWN_LISTING
                )
            }
            val (id, isNew) = chats.findOrCreate(listingId, userId)
                ?: return@post call.problem(HttpStatusCode.NotFound, LISTING_NOT_FOUND)
            val conversation = checkNotNull(chats.findForUser(id, userId))
            call.respond(
                if (isNew) HttpStatusCode.Created else HttpStatusCode.OK,
                conversation.toResponse(userId)
            )
        }

        // GET /me/conversations → your chats as buyer and as seller, newest message first
        get("/me/conversations") {
            val userId = call.userId()
            call.respond(chats.findByUser(userId).map { (conversation, last) -> conversation.toResponse(userId, last) })
        }

        get("/conversations/{id}") {
            val conversation = call.conversationOrRespond(chats) ?: return@get
            call.respond(conversation.toResponse(call.userId()))
        }

        // GET /conversations/{id}/messages?after=12 → the messages after message 12
        get("/conversations/{id}/messages") {
            val conversation = call.conversationOrRespond(chats) ?: return@get
            val parameter = call.request.queryParameters["after"]
            val after = if (parameter == null) 0 else parameter.toIntOrNull()
                ?: return@get call.problem(HttpStatusCode.BadRequest, INVALID_AFTER)
            val userId = call.userId()
            call.respond(chats.messages(conversation.id, after).map { it.toResponse(userId) })
        }

        post("/conversations/{id}/messages") {
            val conversation = call.conversationOrRespond(chats) ?: return@post
            val request = call.receiveOrNull<MessageRequest>()
                ?: return@post call.problem(HttpStatusCode.BadRequest, INVALID_MESSAGE)
            val errors = request.validate()
            if (errors.isNotEmpty()) {
                return@post call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(errors))
            }
            val userId = call.userId()
            val message = chats.addMessage(conversation, userId, request.text.trim())
            call.respond(HttpStatusCode.Created, message.toResponse(userId))
        }
    }
}

/**
 * The conversation in the URL if the logged-in user takes part in it, or null after answering.
 * Every route of a conversation goes through here. An outsider gets the same 404 as for a
 * conversation that does not exist.
 */
suspend fun ApplicationCall.conversationOrRespond(chats: ChatRepository): Conversation? {
    val id = intParameter("id") ?: return null
    val conversation = chats.findForUser(id, userId())
    if (conversation == null) problem(HttpStatusCode.NotFound, CONVERSATION_NOT_FOUND)
    return conversation
}

private suspend fun ApplicationCall.intParameter(name: String): Int? {
    val value = parameters[name]?.toIntOrNull()
    if (value == null) problem(HttpStatusCode.BadRequest, INVALID_ID)
    return value
}

private suspend fun ApplicationCall.problem(status: HttpStatusCode, message: String, code: ErrorCode? = null) =
    respond(status, ValidationErrorResponse(listOf(message), code))
