package nl.vlugverkoop

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import nl.vlugverkoop.dto.ErrorCode
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.model.DistrictNotFoundException
import nl.vlugverkoop.model.DuplicateRequestException
import nl.vlugverkoop.model.InvalidTransitionException
import nl.vlugverkoop.model.ListingNotAvailableException
import nl.vlugverkoop.model.ListingNotFoundException
import nl.vlugverkoop.model.OwnListingException
import nl.vlugverkoop.model.ReservationChangedException
import nl.vlugverkoop.model.ReservationExpiredException
import nl.vlugverkoop.model.ReservationNotFoundException
import nl.vlugverkoop.model.WrongRoleException
import nl.vlugverkoop.model.ListedVehicleException
import nl.vlugverkoop.model.UnknownDistrictException
import org.jetbrains.exposed.v1.exceptions.ExposedSQLException

private const val SERVER_ERROR = "500: Internal Server Error"
private const val TOO_MANY_ATTEMPTS = "too many login attempts, try again in a minute"
private const val TRY_AGAIN = "someone else was changing this at the same moment, try again"

/**
 * SQL states that mean another transaction got in the way: waited too long for a lock (HYT00),
 * deadlock (40001), the row changed (90131) or a unique rule was already taken (23505).
 */
private val CONCURRENCY_STATES = setOf("HYT00", "40001", "90131", "23505")

fun Application.configureStatusPages() {
    install(StatusPages) {
        exception<ListedVehicleException> { call, cause ->
            call.respond(HttpStatusCode.Conflict, ValidationErrorResponse(listOf(cause.message.orEmpty())))
        }
        exception<UnknownDistrictException> { call, cause ->
            call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(cause.message.orEmpty())))
        }
        exception<DistrictNotFoundException> { call, cause ->
            call.respond(HttpStatusCode.UnprocessableEntity, ValidationErrorResponse(listOf(cause.message.orEmpty())))
        }
        exception<ReservationNotFoundException> { call, cause -> call.refuse(HttpStatusCode.NotFound, cause) }
        exception<ListingNotFoundException> { call, cause -> call.refuse(HttpStatusCode.NotFound, cause) }
        exception<OwnListingException> { call, cause ->
            call.refuse(HttpStatusCode.Forbidden, cause, ErrorCode.OWN_LISTING)
        }
        exception<WrongRoleException> { call, cause ->
            call.refuse(HttpStatusCode.Forbidden, cause, ErrorCode.WRONG_ROLE)
        }
        exception<InvalidTransitionException> { call, cause ->
            call.refuse(HttpStatusCode.Conflict, cause, ErrorCode.INVALID_STATE)
        }
        exception<ReservationExpiredException> { call, cause ->
            call.refuse(HttpStatusCode.Conflict, cause, ErrorCode.EXPIRED)
        }
        exception<ReservationChangedException> { call, cause ->
            call.refuse(HttpStatusCode.Conflict, cause, ErrorCode.CHANGED)
        }
        exception<ListingNotAvailableException> { call, cause ->
            call.refuse(HttpStatusCode.Conflict, cause, ErrorCode.NOT_AVAILABLE)
        }
        exception<DuplicateRequestException> { call, cause ->
            call.refuse(HttpStatusCode.Conflict, cause, ErrorCode.ALREADY_REQUESTED)
        }
        exception<ExposedSQLException> { call, cause ->
            if (cause.sqlState in CONCURRENCY_STATES) {
                call.respond(HttpStatusCode.Conflict, ValidationErrorResponse(listOf(TRY_AGAIN), ErrorCode.BUSY))
                return@exception
            }
            // Not the message: it holds the SQL with its values, such as a password hash or coordinates
            call.application.environment.log.error(
                "Database error with SQL state ${cause.sqlState}\n" + cause.stackTrace.joinToString("\n")
            )
            call.respondText(text = SERVER_ERROR, status = HttpStatusCode.InternalServerError)
        }
        // The rate limit answers 429 without a body; give it the same format as other errors
        status(HttpStatusCode.TooManyRequests) { call, status ->
            call.respond(status, ValidationErrorResponse(listOf(TOO_MANY_ATTEMPTS)))
        }
        exception<Throwable> { call, cause ->
            // The details go to the log only: they must not reach the client.
            call.application.environment.log.error("Unhandled exception", cause)
            call.respondText(text = SERVER_ERROR, status = HttpStatusCode.InternalServerError)
        }
    }
}

private suspend fun ApplicationCall.refuse(
    status: HttpStatusCode,
    cause: RuntimeException,
    code: ErrorCode? = null
) {
    respond(status, ValidationErrorResponse(listOf(cause.message.orEmpty()), code))
}
