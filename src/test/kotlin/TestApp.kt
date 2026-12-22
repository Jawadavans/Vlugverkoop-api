package nl.vlugverkoop

import io.ktor.server.config.ApplicationConfig
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.config.mergeWith
import io.ktor.server.testing.ApplicationTestBuilder
import java.util.UUID

/** A new, empty H2 database in memory, so tests never share data or touch the real file. */
fun newTestDatabaseUrl(): String = "jdbc:h2:mem:${UUID.randomUUID()};DB_CLOSE_DELAY=-1"

/** Loads the application from application.yaml, but with [databaseUrl] instead of the file. */
fun ApplicationTestBuilder.configureTestApp(databaseUrl: String = newTestDatabaseUrl(), reset: Boolean = false) {
    environment {
        config = ApplicationConfig("application.yaml").mergeWith(
            MapApplicationConfig("database.url" to databaseUrl, "database.reset" to reset.toString())
        )
    }
}
