package nl.vlugverkoop.app

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import nl.vlugverkoop.app.data.ApiChatRepository
import nl.vlugverkoop.app.data.ChatRepository
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.ChatMessage
import nl.vlugverkoop.app.data.model.Conversation
import nl.vlugverkoop.app.data.session.Session
import nl.vlugverkoop.app.ui.chat.CHAT_POLL_MILLIS
import nl.vlugverkoop.app.ui.chat.ChatViewModel
import nl.vlugverkoop.app.ui.common.Loadable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A chat that lives in a list. [broken] makes every request fail. */
class FakeChats : ChatRepository {
    val stored = mutableListOf<ChatMessage>()
    var broken = false

    fun say(text: String, mine: Boolean = false) {
        stored.add(ChatMessage(stored.size + 1, mine, text, "2027-01-04T12:00:00Z"))
    }

    private fun check() {
        if (broken) throw ApiException(status = null)
    }

    private val conversation = Conversation(5, 1, "Opel Corsa", 7, "Sam")

    override suspend fun open(listingId: Int) = conversation.also { check() }
    override suspend fun all() = listOf(conversation).also { check() }
    override suspend fun get(conversationId: Int) = conversation.also { check() }

    override suspend fun messages(conversationId: Int, after: Int): List<ChatMessage> {
        check()
        return stored.filter { it.id > after }.take(ChatRepository.PAGE)
    }

    override suspend fun send(conversationId: Int, text: String) {
        check()
        say(text, mine = true)
    }
}

class ChatTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private fun ChatViewModel.texts() = state.value.messages.map { it.text }

    @Test
    fun `polling adds only new messages, until it is stopped`() = runTest {
        val chats = FakeChats().apply { say("Hallo") }
        val viewModel = ChatViewModel(chats, conversationId = 5)
        val polling = launch { viewModel.poll() }
        runCurrent()
        assertEquals(listOf("Hallo"), viewModel.texts())

        chats.say("Nog te koop?")
        advanceTimeBy(CHAT_POLL_MILLIS + 1)
        assertEquals(listOf("Hallo", "Nog te koop?"), viewModel.texts())

        polling.cancel()
        chats.say("Te laat")
        advanceTimeBy(CHAT_POLL_MILLIS * 3)
        assertEquals(2, viewModel.texts().size)
    }

    @Test
    fun `a message that came in just before yours is not skipped`() = runTest {
        val chats = FakeChats()
        val viewModel = ChatViewModel(chats, conversationId = 5)
        val polling = launch { viewModel.poll() }
        runCurrent()

        chats.say("Van de ander")
        viewModel.onDraft(" Van mij ")
        viewModel.send()
        runCurrent()

        assertEquals(listOf("Van de ander", "Van mij"), viewModel.texts())
        assertEquals("", viewModel.state.value.draft)
        polling.cancel()
    }

    @Test
    fun `more than one page is fetched at once`() = runTest {
        val chats = FakeChats().apply { repeat(ChatRepository.PAGE + 5) { say("bericht $it") } }
        val viewModel = ChatViewModel(chats, conversationId = 5)

        val polling = launch { viewModel.poll() }
        runCurrent()

        assertEquals(ChatRepository.PAGE + 5, viewModel.texts().size)
        polling.cancel()
    }

    @Test
    fun `without a connection the text stays, and it comes back by itself`() = runTest {
        val chats = FakeChats().apply { broken = true }
        val viewModel = ChatViewModel(chats, conversationId = 5)
        val polling = launch { viewModel.poll() }
        runCurrent()
        assertEquals(Loadable.Failed(R.string.error_no_connection), viewModel.state.value.conversation)

        chats.broken = false
        advanceTimeBy(CHAT_POLL_MILLIS + 1)
        assertTrue(viewModel.state.value.conversation is Loadable.Loaded)

        chats.broken = true
        viewModel.onDraft("Hallo?")
        viewModel.send()
        advanceTimeBy(CHAT_POLL_MILLIS + 1)

        assertEquals("Hallo?", viewModel.state.value.draft)
        assertEquals(R.string.error_no_connection, viewModel.state.value.message)
        assertTrue(viewModel.state.value.offline)
        chats.broken = false
        advanceTimeBy(CHAT_POLL_MILLIS)
        assertFalse(viewModel.state.value.offline)
        polling.cancel()
    }

    @Test
    fun `the app sends the message in the body and asks for messages after an id`() = runTest {
        val seen = mutableListOf<String>()
        val engine = MockEngine { request ->
            seen.add("${request.method.value} ${request.url.encodedPathAndQuery()} " +
                request.body.toByteArray().decodeToString())
            respond("[]", HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
        }
        val api = ApiClient("http://server", InMemorySessionStore(Session("token", 1, "Daan")), engine)
        val repository = ApiChatRepository(api)

        repository.messages(5, after = 12)
        repository.send(5, "Hoi")

        assertEquals("GET /conversations/5/messages?after=12 ", seen[0])
        assertEquals("""POST /conversations/5/messages {"text":"Hoi"}""", seen[1])
    }
}

private fun io.ktor.http.Url.encodedPathAndQuery() =
    if (encodedQuery.isEmpty()) encodedPath else "$encodedPath?$encodedQuery"
