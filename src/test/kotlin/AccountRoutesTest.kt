package nl.vlugverkoop

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.classic.spi.ThrowableProxyUtil
import ch.qos.logback.core.read.ListAppender
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import nl.vlugverkoop.dto.AuthResponse
import nl.vlugverkoop.dto.UserResponse
import nl.vlugverkoop.dto.ValidationErrorResponse
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.slf4j.LoggerFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private fun registration(email: String, password: String = "correct-horse", name: String = "Piet") =
    """{"email":"$email","password":"$password","displayName":"$name"}"""

private fun errorsOf(body: String) = Json.decodeFromString<ValidationErrorResponse>(body).errors

/** Registering, logging in and your own profile. */
class AccountRoutesTest {

    @Test
    fun `registering gives a token, and the email address is stored in lower case`() = testApplication {
        configureTestApp()

        val response = client.postJson("/auth/register", registration("  Piet@Example.COM ", name = " Piet "))
        assertEquals(HttpStatusCode.Created, response.status)
        val registered = Json.decodeFromString<AuthResponse>(response.bodyAsText())
        assertEquals("piet@example.com", registered.user.email)
        assertEquals("Piet", registered.user.displayName)

        val me = clientWithToken(registered.token).get("/me")
        assertEquals(HttpStatusCode.OK, me.status)
        assertEquals(registered.user, Json.decodeFromString<UserResponse>(me.bodyAsText()))

        // Logging in also works with capitals
        tokenOf("PIET@example.com", "correct-horse")

        val again = client.postJson("/auth/register", registration("PIET@EXAMPLE.COM"))
        assertEquals(HttpStatusCode.Conflict, again.status)
        assertEquals(listOf("this email address is already registered"), errorsOf(again.bodyAsText()))
    }

    @Test
    fun `invalid registrations give 400, and a password may be at most 72 bytes`() = testApplication {
        configureTestApp()

        val rejected = client.postJson("/auth/register", registration("no-at-sign", "short", " "))
        assertEquals(HttpStatusCode.BadRequest, rejected.status)
        assertEquals(
            listOf(
                "email is not a valid email address",
                "password must be at least 8 characters",
                "displayName must be 1 to 50 characters"
            ),
            errorsOf(rejected.bodyAsText())
        )

        // 37 times "é" is only 37 characters, but 74 bytes
        for (tooLong in listOf("a".repeat(73), "é".repeat(37))) {
            val response = client.postJson("/auth/register", registration("long@example.com", tooLong))
            assertEquals(listOf("password must be at most 72 bytes"), errorsOf(response.bodyAsText()))
        }
        val longest = registration("long@example.com", "a".repeat(72))
        assertEquals(HttpStatusCode.Created, client.postJson("/auth/register", longest).status)

        assertEquals(HttpStatusCode.BadRequest, client.postJson("/auth/register", "{}").status)
    }

    @Test
    fun `an unknown address and a wrong password get exactly the same answer`() = testApplication {
        configureTestApp()

        suspend fun login(email: String, password: String) =
            client.postJson("/auth/login", """{"email":"$email","password":"$password"}""")

        assertEquals(HttpStatusCode.OK, login("sanne@example.com", "demo-password").status)

        val answers = listOf(
            login("sanne@example.com", "wrong-password"),
            login("nobody@example.com", "demo-password"),
            // Longer than bcrypt can read: the same answer, not a server error
            login("sanne@example.com", "a".repeat(100))
        )
        for (answer in answers) {
            assertEquals(HttpStatusCode.Unauthorized, answer.status)
            assertEquals("""{"errors":["email address or password is wrong"]}""", answer.bodyAsText())
        }
    }

    @Test
    fun `after ten login attempts in a minute the answer is 429`() = testApplication {
        configureTestApp()

        val attempt = """{"email":"sanne@example.com","password":"wrong-password"}"""
        repeat(10) {
            assertEquals(HttpStatusCode.Unauthorized, client.postJson("/auth/login", attempt).status)
        }

        val blocked = client.postJson("/auth/login", attempt)
        assertEquals(HttpStatusCode.TooManyRequests, blocked.status)
        assertEquals(listOf("too many login attempts, try again in a minute"), errorsOf(blocked.bodyAsText()))
    }

    @Test
    fun `PUT me changes the display name and nothing else`() = testApplication {
        configureTestApp()
        val sanne = authorizedClient()

        suspend fun change(json: String) = sanne.put("/me") {
            contentType(ContentType.Application.Json)
            setBody(json)
        }

        val changed = change("""{"displayName":"Sanne de Vries"}""")
        assertEquals(HttpStatusCode.OK, changed.status)
        assertEquals("Sanne de Vries", Json.decodeFromString<UserResponse>(changed.bodyAsText()).displayName)

        assertEquals(HttpStatusCode.BadRequest, change("""{"displayName":""}""").status)
        assertEquals(HttpStatusCode.BadRequest, change("""{"displayName":"X","email":"x@y.nl"}""").status)

        val me = Json.decodeFromString<UserResponse>(sanne.get("/me").bodyAsText())
        assertEquals("Sanne de Vries", me.displayName)
        assertEquals("sanne@example.com", me.email)
    }

    @Test
    fun `no password or hash ends up in a response or in the log`() {
        val log = ListAppender<ILoggingEvent>().apply { start() }
        val rootLogger = LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME) as Logger
        rootLogger.addAppender(log)
        val url = newTestDatabaseUrl()
        val password = "very-secret-password-123"
        try {
            testApplication {
                configureTestApp(url)

                val answers = mutableListOf<String>()
                answers += client.postJson("/auth/register", registration("a@example.com", password)).bodyAsText()
                answers += client.postJson("/auth/register", registration("a@example.com", password)).bodyAsText()
                answers += client.postJson("/auth/login", """{"email":"a@example.com","password":"$password"}""")
                    .bodyAsText()
                // Broken JSON: the error of the parser quotes the input
                answers += client.postJson("/auth/login", """{"password":"$password" oops""").bodyAsText()

                // Make saving fail, so the database error holds the SQL with the hash
                transaction(Database.connect(url, driver = "org.h2.Driver")) {
                    exec("ALTER TABLE users ADD CONSTRAINT no_more_users CHECK (id <= 4)")
                }
                val failed = client.postJson("/auth/register", registration("b@example.com", password))
                assertEquals(HttpStatusCode.InternalServerError, failed.status)
                answers += failed.bodyAsText()

                for (answer in answers) {
                    assertFalse(password in answer, answer)
                    assertFalse("$2a$" in answer, answer)
                }
            }
        } finally {
            rootLogger.detachAppender(log)
        }

        val logged = log.list.joinToString("\n") { event ->
            event.formattedMessage + " " + event.throwableProxy?.let { ThrowableProxyUtil.asString(it) }
        }
        assertTrue("Database error with SQL state" in logged, "the failure itself is logged")
        assertFalse(password in logged, "the password is in the log")
        assertFalse("$2a$" in logged, "a hash is in the log")
    }
}
