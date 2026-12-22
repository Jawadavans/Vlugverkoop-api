package nl.vlugverkoop

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.model.DistrictNotFoundException
import nl.vlugverkoop.model.ListedVehicleException
import nl.vlugverkoop.model.UnknownDistrictException
import org.jetbrains.exposed.v1.exceptions.ExposedSQLException

private const val SERVER_ERROR = "500: Internal Server Error"
private const val TOO_MANY_ATTEMPTS = "too many login attempts, try again in a minute"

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
        exception<ExposedSQLException> { call, cause ->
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
