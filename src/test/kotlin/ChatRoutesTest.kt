package nl.vlugverkoop

import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import nl.vlugverkoop.database.Conversations
import nl.vlugverkoop.dto.ConversationResponse
import nl.vlugverkoop.dto.ErrorCode
import nl.vlugverkoop.dto.MessageResponse
import nl.vlugverkoop.model.ListingStatus
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals

/** Demo listing 1 belongs to Sanne. */
class ChatRoutesTest {

    private suspend fun HttpClient.openChat(listingId: Int = 1): ConversationResponse =
        Json.decodeFromString(post("/listings/$listingId/conversations").bodyAsText())

    private suspend fun HttpClient.say(conversationId: Int, text: String) =
        postJson("/conversations/$conversationId/messages", """{"text":"$text"}""")

    private suspend fun HttpClient.messages(conversationId: Int, after: Int = 0): List<MessageResponse> =
        Json.decodeFromString(get("/conversations/$conversationId/messages?after=$after").bodyAsText())

    private suspend fun HttpClient.conversations(): List<ConversationResponse> =
        Json.decodeFromString(get("/me/conversations").bodyAsText())

    @Test
    fun `a buyer gets one conversation per listing`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureTestApp(url)
            val daan = authorizedClient("daan@example.com")

            val first = daan.post("/listings/1/conversations")
            val again = daan.post("/listings/1/conversations")

            assertEquals(HttpStatusCode.Created, first.status)
            assertEquals(HttpStatusCode.OK, again.status)
            assertEquals(1L, transaction(openDatabase(url)) { Conversations.selectAll().count() })
            val chat = daan.openChat()
            assertEquals("Sanne", chat.otherName)
            assertEquals(1, chat.listingId)
        }
    }

    @Test
    fun `buyer and seller see the same messages, each with their own side`() = testApplication {
        configureTestApp()
        val people = people()
        val chat = people.daan.openChat()

        assertEquals(HttpStatusCode.Created, people.daan.say(chat.id, "Is hij nog te koop?").status)
        assertEquals(HttpStatusCode.Created, people.sanne.say(chat.id, "Ja, kom maar kijken").status)

        val seen = people.sanne.messages(chat.id)
        assertEquals(listOf("Is hij nog te koop?", "Ja, kom maar kijken"), seen.map { it.text })
        assertEquals(listOf(false, true), seen.map { it.mine })
        assertEquals(listOf(true, false), people.daan.messages(chat.id).map { it.mine })
        // Polling: only what came after the last message the app has
        assertEquals(listOf("Ja, kom maar kijken"), people.daan.messages(chat.id, after = seen[0].id).map { it.text })
        assertEquals(emptyList(), people.daan.messages(chat.id, after = seen[1].id))
    }

    @Test
    fun `someone else cannot read or write in a conversation`() = testApplication {
        configureTestApp()
        val people = people()
        val chat = people.daan.openChat()
        people.daan.say(chat.id, "Alleen voor de verkoper")

        for (response in listOf(
            people.noor.get("/conversations/${chat.id}"),
            people.noor.get("/conversations/${chat.id}/messages"),
            people.noor.say(chat.id, "Ik ook"),
            people.noor.get("/conversations/999/messages")
        )) {
            assertEquals(HttpStatusCode.NotFound, response.status)
            assertFalse("Alleen voor de verkoper" in response.bodyAsText())
        }
        assertEquals(emptyList(), people.noor.conversations())
        assertEquals(1, people.daan.messages(chat.id).size)
        // Another buyer of the same listing gets a conversation of their own
        val noorsChat = people.noor.openChat()
        assertNotEquals(chat.id, noorsChat.id)
        assertEquals(emptyList(), people.noor.messages(noorsChat.id))
    }

    @Test
    fun `without logging in there is no chat`() = testApplication {
        configureTestApp()

        assertEquals(HttpStatusCode.Unauthorized, client.post("/listings/1/conversations").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/me/conversations").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/conversations/1/messages").status)
        assertEquals(HttpStatusCode.Unauthorized, client.postJson("/conversations/1/messages", "{}").status)
    }

    @Test
    fun `the list holds the conversations with messages, the newest first`() = testApplication {
        configureTestApp()
        val people = people()
        val older = people.daan.openChat(1)
        val newer = people.noor.openChat(4)
        val silent = people.noor.openChat(1)
        people.daan.say(older.id, "Eerste")
        people.noor.say(newer.id, "Tweede")

        val sellers = people.sanne.conversations()

        assertEquals(listOf(newer.id, older.id), sellers.map { it.id })
        assertEquals(listOf("Noor", "Daan"), sellers.map { it.otherName })
        assertEquals("Eerste", sellers[1].lastMessage?.text)
        assertEquals(listOf(older.id), people.daan.conversations().map { it.id })
        assertFalse(silent.id in people.noor.conversations().map { it.id })
    }

    @Test
    fun `empty, too long and unreadable messages are refused`() = testApplication {
        configureTestApp()
        val daan = authorizedClient("daan@example.com")
        val chat = daan.openChat()
        val path = "/conversations/${chat.id}/messages"

        for (body in listOf("""{"text":""}""", """{"text":"   "}""", """{"text":"${"a".repeat(1001)}"}""", "{}")) {
            assertEquals(HttpStatusCode.BadRequest, daan.postJson(path, body).status, body.take(30))
        }
        assertEquals(HttpStatusCode.Created, daan.say(chat.id, "a".repeat(1000)).status)
        assertEquals(HttpStatusCode.BadRequest, daan.get("$path?after=gisteren").status)
    }

    @Test
    fun `you cannot chat about your own or an unknown listing`() = testApplication {
        configureTestApp()
        val sanne = authorizedClient()

        val own = sanne.post("/listings/1/conversations")

        assertEquals(HttpStatusCode.Forbidden, own.status)
        assertEquals(ErrorCode.OWN_LISTING, own.code())
        assertEquals(HttpStatusCode.NotFound, sanne.post("/listings/999/conversations").status)
    }

    @Test
    fun `deleting a listing with messages only withdraws it, and the chat goes on`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureTestApp(url)
            val people = people()
            val chat = people.daan.openChat()
            people.daan.say(chat.id, "Nog te koop?")

            assertEquals(HttpStatusCode.NoContent, people.sanne.delete("/listings/1").status)

            assertEquals(ListingStatus.WITHDRAWN, storedListingStatus(openDatabase(url), 1))
            assertEquals(HttpStatusCode.Created, people.sanne.say(chat.id, "Nee, sorry").status)
            assertEquals(2, people.daan.messages(chat.id).size)
            // Nobody new can start a chat about it
            assertEquals(HttpStatusCode.NotFound, people.noor.post("/listings/1/conversations").status)
        }
    }

    @Test
    fun `a chat in which nothing was said does not keep a listing`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureTestApp(url)
            val people = people()
            people.daan.openChat()

            assertEquals(HttpStatusCode.NoContent, people.sanne.delete("/listings/1").status)

            assertEquals(0L, transaction(openDatabase(url)) { Conversations.selectAll().count() })
        }
    }
}
