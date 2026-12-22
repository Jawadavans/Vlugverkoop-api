package nl.vlugverkoop

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import nl.vlugverkoop.database.Users
import nl.vlugverkoop.security.TokenService
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** What a token holds and which tokens are refused. */
class TokenTest {

    private fun token(
        secret: String = testSecret,
        issuer: String = "vlugverkoop",
        subject: String = "1",
        expiresAt: Instant = Instant.now().plusSeconds(60)
    ): String = JWT.create()
        .withIssuer(issuer)
        .withSubject(subject)
        .withExpiresAt(expiresAt)
        .sign(Algorithm.HMAC256(secret))

    @Test
    fun `every protected route answers 401 without a token`() = testApplication {
        configureTestApp()

        val answers = listOf(
            client.get("/me"),
            client.put("/me"),
            client.get("/me/listings"),
            client.post("/listings"),
            client.put("/listings/1"),
            client.delete("/listings/1")
        ) + listOf("cars", "scooters", "motorcycles").flatMap {
            listOf(client.post("/$it"), client.put("/$it/1"), client.delete("/$it/1"))
        }

        for (answer in answers) {
            val request = answer.call.request
            assertEquals(HttpStatusCode.Unauthorized, answer.status, "${request.method.value} ${request.url}")
            assertEquals("""{"errors":["log in to do this"]}""", answer.bodyAsText())
        }
        assertTrue(answers.any { it.call.request.method == HttpMethod.Delete })

        // Nothing was deleted, and reading still works without logging in
        for (path in listOf("/cars/1", "/scooters/1", "/motorcycles/1", "/listings/1")) {
            assertEquals(HttpStatusCode.OK, client.get(path).status, path)
        }
    }

    @Test
    fun `an expired, forged or changed token answers 401`() = testApplication {
        configureTestApp()

        // The same way of making a token is accepted when everything is right
        assertEquals(HttpStatusCode.OK, clientWithToken(token()).get("/me").status)

        val valid = token()
        val refused = mapOf(
            "expired" to token(expiresAt = Instant.now().minusSeconds(60)),
            "signed with another secret" to token(secret = "x".repeat(40)),
            "of another issuer" to token(issuer = "someone-else"),
            "payload changed" to valid.split(".").let { (header, _, signature) ->
                "$header.${token(subject = "2").split(".")[1]}.$signature"
            },
            "not a token" to "hello"
        )
        for ((reason, refusedToken) in refused) {
            val client = clientWithToken(refusedToken)
            assertEquals(HttpStatusCode.Unauthorized, client.get("/me").status, reason)
            // Also on the route where logging in is optional: a bad token is not ignored
            assertEquals(HttpStatusCode.Unauthorized, client.get("/listings/1").status, reason)
        }
    }

    @Test
    fun `the token of a user who no longer exists answers 401`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureTestApp(url)
            val registered = client.postJson(
                "/auth/register",
                """{"email":"gone@example.com","password":"correct-horse","displayName":"Gone"}"""
            )
            assertEquals(HttpStatusCode.Created, registered.status)
            val gone = authorizedClient("sanne@example.com")
            val token = tokenOf("gone@example.com", "correct-horse")
            assertEquals(HttpStatusCode.OK, clientWithToken(token).get("/me").status)

            transaction(Database.connect(url, driver = "org.h2.Driver")) {
                Users.deleteWhere { email eq "gone@example.com" }
            }

            assertEquals(HttpStatusCode.Unauthorized, clientWithToken(token).get("/me").status)
            assertEquals(HttpStatusCode.OK, gone.get("/me").status, "others are not affected")
        }
    }

    @Test
    fun `a token holds only the user id, the issuer and an expiry date 24 hours ahead`() = testApplication {
        configureTestApp()

        val decoded = JWT.decode(tokenOf("sanne@example.com"))

        assertEquals(setOf("iss", "sub", "exp"), decoded.claims.keys)
        assertEquals("1", decoded.subject)
        val lifetime = Duration.between(Instant.now(), decoded.expiresAtAsInstant)
        assertTrue(lifetime > Duration.ofMinutes(1439) && lifetime <= Duration.ofHours(24), "$lifetime")
    }

    @Test
    fun `without a secret of at least 32 characters the server does not start`() {
        for (secret in listOf("", "too-short")) {
            val error = assertFailsWith<IllegalArgumentException> { TokenService(secret) }
            assertTrue("JWT_SECRET" in error.message.orEmpty())
        }
    }
}
