package nl.vlugverkoop

import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import nl.vlugverkoop.database.LiveLocations
import nl.vlugverkoop.dto.ConversationResponse
import nl.vlugverkoop.dto.ErrorCode
import nl.vlugverkoop.dto.LiveLocationResponse
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

private const val HERE = """{"latitude":51.589,"longitude":4.776}"""
private const val THERE = """{"latitude":51.5555,"longitude":5.0913}"""

/** Demo listing 1 belongs to Sanne; Daan is the buyer in these tests. */
class LiveLocationRoutesTest {

    private val clock = MutableClock()

    private suspend fun HttpClient.openChat(): Int =
        Json.decodeFromString<ConversationResponse>(post("/listings/1/conversations").bodyAsText()).id

    private suspend fun HttpClient.share(chat: Int, position: String = HERE): HttpResponse =
        postJson("/conversations/$chat/location", position)

    private suspend fun HttpClient.move(chat: Int, position: String = THERE): HttpResponse =
        put("/conversations/$chat/location") {
            contentType(ContentType.Application.Json)
            setBody(position)
        }

    private suspend fun HttpClient.shares(chat: Int): List<LiveLocationResponse> =
        Json.decodeFromString(get("/conversations/$chat/location").bodyAsText())

    private fun storedShares(url: String): Long =
        transaction(openDatabase(url)) { LiveLocations.selectAll().count() }

    private fun test(block: suspend ApplicationTestBuilder.(url: String) -> Unit) {
        val url = newTestDatabaseUrl()
        testApplication {
            configureClockApp(clock, url)
            block(url)
        }
    }

    @Test
    fun `the other one sees where you are, and only the last position is kept`() = test { url ->
        val people = people()
        val chat = people.daan.openChat()

        assertEquals(HttpStatusCode.NoContent, people.daan.share(chat).status)
        clock.advance(Duration.ofSeconds(10))
        assertEquals(HttpStatusCode.NoContent, people.daan.move(chat).status)
        clock.advance(Duration.ofSeconds(5))

        val seen = people.sanne.shares(chat).single()
        assertFalse(seen.mine)
        assertEquals(51.5555, seen.latitude)
        assertEquals(5.0913, seen.longitude)
        assertEquals(5, seen.secondsAgo)
        assertEquals(30 * 60 - 15, seen.secondsLeft)
        assertTrue(people.daan.shares(chat).single().mine)
        assertEquals(1, storedShares(url))
    }

    @Test
    fun `stopping removes the position, and a late update does not share again`() = test { url ->
        val people = people()
        val chat = people.daan.openChat()
        people.daan.share(chat)

        assertEquals(HttpStatusCode.NoContent, people.daan.delete("/conversations/$chat/location").status)

        assertEquals(0, storedShares(url))
        val late = people.daan.move(chat)
        assertEquals(HttpStatusCode.Conflict, late.status)
        assertEquals(ErrorCode.NOT_SHARING, late.code())
        assertEquals(emptyList(), people.sanne.shares(chat))
        assertEquals(HttpStatusCode.NoContent, people.daan.delete("/conversations/$chat/location").status)
    }

    @Test
    fun `sharing ends after 30 minutes, however often the app sends a position`() = test { url ->
        val people = people()
        val chat = people.daan.openChat()
        people.daan.share(chat)
        repeat(59) {
            clock.advance(Duration.ofSeconds(30))
            assertEquals(HttpStatusCode.NoContent, people.daan.move(chat).status)
        }
        clock.advance(Duration.ofSeconds(29))
        assertEquals(1, people.sanne.shares(chat).single().secondsLeft)

        clock.advance(Duration.ofSeconds(1))

        assertEquals(emptyList(), people.sanne.shares(chat))
        assertEquals(0, storedShares(url))
        assertEquals(HttpStatusCode.Conflict, people.daan.move(chat).status)
    }

    @Test
    fun `sharing ends when the app has been silent for a minute`() = test { url ->
        val people = people()
        val chat = people.daan.openChat()
        people.daan.share(chat)

        clock.advance(Duration.ofSeconds(59))
        assertEquals(1, people.sanne.shares(chat).size)
        clock.advance(Duration.ofSeconds(1))

        assertEquals(emptyList(), people.sanne.shares(chat))
        assertEquals(0, storedShares(url))
        assertEquals(HttpStatusCode.Conflict, people.daan.move(chat).status)
    }

    @Test
    fun `the background task removes a position nobody looks at`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureClockApp(clock, url, expiryInterval = 20.milliseconds)
            val people = people()
            people.daan.share(people.daan.openChat())
            assertEquals(1, storedShares(url))

            clock.advance(Duration.ofMinutes(2))

            // Without any request: the task alone removes it
            for (attempt in 1..200) {
                if (storedShares(url) == 0L) break
                delay(20)
            }
            assertEquals(0, storedShares(url))
        }
    }

    @Test
    fun `someone outside the conversation can do nothing with it`() = test { url ->
        val people = people()
        val chat = people.daan.openChat()
        people.daan.share(chat)

        for (response in listOf(
            people.noor.get("/conversations/$chat/location"),
            people.noor.share(chat),
            people.noor.move(chat),
            people.noor.delete("/conversations/$chat/location")
        )) {
            assertEquals(HttpStatusCode.NotFound, response.status)
            assertFalse("51.589" in response.bodyAsText())
        }
        assertEquals(HttpStatusCode.Unauthorized, client.get("/conversations/$chat/location").status)
        assertEquals(1, storedShares(url))
    }

    @Test
    fun `both can share at the same time, and stopping only stops your own`() = test { _ ->
        val people = people()
        val chat = people.daan.openChat()
        people.daan.share(chat)
        people.sanne.share(chat, THERE)

        people.daan.delete("/conversations/$chat/location")

        val left = people.daan.shares(chat).single()
        assertFalse(left.mine)
        assertEquals(51.5555, left.latitude)
    }

    @Test
    fun `positions that do not exist are refused`() = test { url ->
        val daan = authorizedClient("daan@example.com")
        val chat = daan.openChat()

        for (body in listOf("""{"latitude":91,"longitude":4}""", """{"latitude":51,"longitude":181}""",
            """{"latitude":51}""", "{}", """{"latitude":NaN,"longitude":4}""")) {
            assertEquals(HttpStatusCode.BadRequest, daan.share(chat, body).status, body)
        }
        assertEquals(0, storedShares(url))
    }
}
