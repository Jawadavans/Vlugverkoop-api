package nl.vlugverkoop

import io.ktor.client.HttpClient
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.config.ApplicationConfig
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.config.mergeWith
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.serialization.json.Json
import nl.vlugverkoop.database.DEMO_PASSWORD
import nl.vlugverkoop.dto.AuthResponse
import java.util.UUID
import kotlin.test.assertEquals

/** Made new for every test run, so no secret is written down anywhere. */
val testSecret: String = UUID.randomUUID().toString() + UUID.randomUUID()

/** A new, empty H2 database in memory, so tests never share data or touch the real file. */
fun newTestDatabaseUrl(): String = "jdbc:h2:mem:${UUID.randomUUID()};DB_CLOSE_DELAY=-1"

/**
 * The settings every test uses instead of those in application.yaml. The PDOK address points
 * to a closed port on this computer, so no test can ever reach the real service.
 */
fun testSettings(databaseUrl: String, reset: Boolean = false): MapApplicationConfig = MapApplicationConfig(
    "database.url" to databaseUrl,
    "database.reset" to reset.toString(),
    "jwt.secret" to testSecret,
    // The lowest cost bcrypt allows, so the tests stay fast
    "password.cost" to "4",
    "pdok.baseUrl" to "http://127.0.0.1:1",
    "pdok.referer" to "https://vlugverkoop.example/"
)

/** Loads the application from application.yaml, but with the test settings. */
fun ApplicationTestBuilder.configureTestApp(databaseUrl: String = newTestDatabaseUrl(), reset: Boolean = false) {
    environment {
        config = ApplicationConfig("application.yaml").mergeWith(testSettings(databaseUrl, reset))
    }
}

suspend fun HttpClient.postJson(path: String, json: String): HttpResponse = post(path) {
    contentType(ContentType.Application.Json)
    setBody(json)
}

/** Logs in and returns the token. The demo sellers are sanne, daan and noor. */
suspend fun ApplicationTestBuilder.tokenOf(email: String, password: String = DEMO_PASSWORD): String {
    val response = client.postJson("/auth/login", """{"email":"$email","password":"$password"}""")
    assertEquals(HttpStatusCode.OK, response.status, "login of $email")
    return Json.decodeFromString<AuthResponse>(response.bodyAsText()).token
}

/** A client that sends this token with every request. */
fun ApplicationTestBuilder.clientWithToken(token: String): HttpClient = createClient {
    defaultRequest { bearerAuth(token) }
}

/** A client that is logged in as the demo seller Sanne, or as [email]. */
suspend fun ApplicationTestBuilder.authorizedClient(email: String = "sanne@example.com"): HttpClient =
    clientWithToken(tokenOf(email))
