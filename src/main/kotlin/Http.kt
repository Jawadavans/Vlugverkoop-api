package nl.vlugverkoop

import io.ktor.openapi.OpenApiInfo
import io.ktor.server.application.*
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.swagger.*
import io.ktor.server.routing.*
import org.slf4j.event.Level

fun Application.configureHttp() {
    install(CallLogging) {
        level = Level.INFO
    }

    routing {
        // Ktor builds the API description from the routes themselves, so it cannot get out of date
        swaggerUI(path = "openapi") {
            info = OpenApiInfo(title = "VlugVerkoop API", version = "1.0.0")
        }
    }
}
