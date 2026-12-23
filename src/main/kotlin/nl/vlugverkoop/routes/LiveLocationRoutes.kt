package nl.vlugverkoop.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import nl.vlugverkoop.dto.ErrorCode
import nl.vlugverkoop.dto.PositionRequest
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.dto.toResponse
import nl.vlugverkoop.repository.ChatRepository
import nl.vlugverkoop.repository.LiveLocationRepository
import nl.vlugverkoop.security.AUTH_JWT
import nl.vlugverkoop.security.userId
import java.time.Clock

private const val INVALID_POSITION = "request body must be a latitude and a longitude"

/**
 * Sharing where you are, inside one conversation. This is the only place where an exact
 * position goes to another user, and only because the sender asked for it.
 *
 * - POST starts sharing, for at most 30 minutes.
 * - PUT sends a new position; it cannot start or lengthen a share.
 * - DELETE stops.
 * - GET shows the running shares of the conversation.
 *
 * Positions are only in the body, never in the address, because addresses are logged.
 */
fun Route.liveLocationRoutes(chats: ChatRepository, locations: LiveLocationRepository, clock: Clock) {
    authenticate(AUTH_JWT) {
        get("/conversations/{id}/location") {
            val conversation = call.conversationOrRespond(chats) ?: return@get
            val userId = call.userId()
            val now = clock.instant()
            call.respond(locations.find(conversation.id).map { it.toResponse(userId, now) })
        }

        post("/conversations/{id}/location") {
            val conversation = call.conversationOrRespond(chats) ?: return@post
            val position = call.positionOrRespond() ?: return@post
            locations.start(conversation.id, call.userId(), position.latitude, position.longitude)
            call.respond(HttpStatusCode.NoContent)
        }

        put("/conversations/{id}/location") {
            val conversation = call.conversationOrRespond(chats) ?: return@put
            val position = call.positionOrRespond() ?: return@put
            if (!locations.update(conversation.id, call.userId(), position.latitude, position.longitude)) {
                return@put call.respond(
                    HttpStatusCode.Conflict,
                    ValidationErrorResponse(listOf("you are not sharing your location"), ErrorCode.NOT_SHARING)
                )
            }
            call.respond(HttpStatusCode.NoContent)
        }

        // Also fine when you were not sharing: the result is the same
        delete("/conversations/{id}/location") {
            val conversation = call.conversationOrRespond(chats) ?: return@delete
            locations.stop(conversation.id, call.userId())
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

private suspend fun ApplicationCall.positionOrRespond(): PositionRequest? {
    val position = receiveOrNull<PositionRequest>()
    val errors = position?.validate() ?: listOf(INVALID_POSITION)
    if (errors.isNotEmpty()) {
        respond(HttpStatusCode.BadRequest, ValidationErrorResponse(errors))
        return null
    }
    return position
}
