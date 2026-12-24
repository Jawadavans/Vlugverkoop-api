package nl.vlugverkoop

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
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
import nl.vlugverkoop.pdok.PdokClient
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.nio.file.Files
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours

/** Made new for every test run, so no secret is written down anywhere. */
val testSecret: String = UUID.randomUUID().toString() + UUID.randomUUID()

/** A new, empty H2 database in memory, so tests never share data or touch the real file. */
fun newTestDatabaseUrl(): String = "jdbc:h2:mem:${UUID.randomUUID()};DB_CLOSE_DELAY=-1"

/**
 * The settings every test uses instead of those in application.yaml. The PDOK address points
 * to a closed port on this computer, so no test can ever reach the real service.
 */
fun testSettings(
    databaseUrl: String,
    reset: Boolean = false,
    photoDirectory: String = Files.createTempDirectory("vlugverkoop-photos").toString()
): MapApplicationConfig = MapApplicationConfig(
    "database.url" to databaseUrl,
    "database.reset" to reset.toString(),
    "photos.directory" to photoDirectory,
    "jwt.secret" to testSecret,
    // The lowest cost bcrypt allows, so the tests stay fast
    "password.cost" to "4",
    "pdok.baseUrl" to "http://127.0.0.1:1",
    "pdok.referer" to "https://vlugverkoop.example/"
)

/** Loads the application from application.yaml, but with the test settings. */
fun ApplicationTestBuilder.configureTestApp(
    databaseUrl: String = newTestDatabaseUrl(),
    reset: Boolean = false,
    photoDirectory: String? = null
) {
    val settings =
        if (photoDirectory == null) testSettings(databaseUrl, reset)
        else testSettings(databaseUrl, reset, photoDirectory)
    environment {
        config = ApplicationConfig("application.yaml").mergeWith(settings)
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

/** A clock that only moves when a test says so. */
class MutableClock(@Volatile private var now: Instant = Instant.parse("2027-01-04T12:00:00Z")) : Clock() {
    override fun instant(): Instant = now
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId): Clock = this

    fun advance(time: Duration) {
        now += time
    }
}

/**
 * Like [configureTestApp], but with a clock the test controls. PDOK points to a closed port, so
 * the real service is never used.
 *
 * @param expiryInterval long by default, so only the first round of the task runs by itself.
 */
fun ApplicationTestBuilder.configureClockApp(
    clock: Clock,
    databaseUrl: String = newTestDatabaseUrl(),
    expiryInterval: kotlin.time.Duration = 1.hours
) {
    environment { config = testSettings(databaseUrl) }
    application {
        configureSerialization()
        configureStatusPages()
        configureRoutes(
            PdokClient(HttpClient(CIO), "http://127.0.0.1:1", "https://vlugverkoop.example/"),
            clock,
            expiryInterval
        )
    }
}
