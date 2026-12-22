package nl.vlugverkoop

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.model.ListedVehicleException

fun Application.configureStatusPages() {
    install(StatusPages) {
        exception<ListedVehicleException> { call, cause ->
            call.respond(HttpStatusCode.Conflict, ValidationErrorResponse(listOf(cause.message.orEmpty())))
        }
        exception<Throwable> { call, cause ->
            // The details go to the log only: they must not reach the client.
            call.application.environment.log.error("Unhandled exception", cause)
            call.respondText(text = "500: Internal Server Error", status = HttpStatusCode.InternalServerError)
        }
    }
}
