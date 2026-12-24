package nl.vlugverkoop

import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.*
import kotlinx.serialization.json.Json

fun Application.configureSerialization() {
    install(ContentNegotiation) {
        // Ktor accepts NaN and Infinity as numbers by default. They are not JSON, they pass checks
        // such as "price <= 0", and a stored NaN makes every list that contains it fail.
        json(Json(DefaultJson) { allowSpecialFloatingPointValues = false })
    }
}
