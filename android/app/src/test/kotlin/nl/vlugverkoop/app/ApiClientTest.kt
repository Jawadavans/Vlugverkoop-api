package nl.vlugverkoop.app

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import nl.vlugverkoop.app.data.ApiAccountRepository
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.api.ApiException
import nl.vlugverkoop.app.data.model.User
import nl.vlugverkoop.app.data.session.Session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class ApiClientTest {
    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val requests = mutableListOf<HttpRequestData>()

    private fun client(
        store: InMemorySessionStore,
        answer: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
    ) = ApiClient("http://10.0.2.2:8080", store, MockEngine { request ->
        requests.add(request)
        answer(request)
    })

    private fun loggedIn() = InMemorySessionStore(Session("the-token", 7, "Sam"))

    private suspend fun failureOf(block: suspend () -> Unit): ApiException = try {
        block()
        throw AssertionError("The call should have failed")
    } catch (e: ApiException) {
        e
    }

    @Test
    fun `calls the configured server and sends the token`() = runTest {
        val api = client(loggedIn()) {
            respond("""{"id":7,"email":"sam@example.com","displayName":"Sam"}""", headers = json)
        }

        val user = api.call<User>(HttpMethod.Get, "me")

        assertEquals("Sam", user.displayName)
        assertEquals("http://10.0.2.2:8080/me", requests.single().url.toString())
        assertEquals("Bearer the-token", requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun `a path with a slash and a query keeps the server address`() = runTest {
        val api = client(InMemorySessionStore()) { respond("[]", headers = json) }

        api.send(HttpMethod.Get, "auth/login")

        assertEquals("http://10.0.2.2:8080/auth/login", requests.single().url.toString())
    }

    @Test
    fun `registering sends the typed fields as JSON`() = runTest {
        val store = InMemorySessionStore()
        val api = client(store) {
            respond(
                """{"token":"t","user":{"id":7,"email":"sam@example.com","displayName":"Sam"}}""",
                HttpStatusCode.Created,
                json
            )
        }

        ApiAccountRepository(api, store).register("sam@example.com", "a-long-password", "Sam")

        val body = requests.single().body as TextContent
        assertEquals(
            """{"email":"sam@example.com","password":"a-long-password","displayName":"Sam"}""",
            body.text
        )
        assertEquals("application/json", body.contentType.withoutParameters().toString())
        assertEquals("t", store.current()?.token)
    }

    @Test
    fun `401 with a token logs out`() = runTest {
        val store = loggedIn()
        val api = client(store) { respond("", HttpStatusCode.Unauthorized) }

        val failure = failureOf { api.send(HttpMethod.Get, "me") }

        assertEquals(401, failure.status)
        assertNull(store.current())
    }

    @Test
    fun `401 without a token, a wrong password, keeps things as they are`() = runTest {
        val api = client(InMemorySessionStore()) { respond("", HttpStatusCode.Unauthorized) }

        val failure = failureOf { api.send(HttpMethod.Post, "auth/login") }

        assertEquals(401, failure.status)
        assertNull(requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun `the code of a refusal is kept`() = runTest {
        val store = loggedIn()
        val api = client(store) {
            respond("""{"errors":["no"],"code":"CHANGED"}""", HttpStatusCode.Conflict, json)
        }

        val failure = failureOf { api.send(HttpMethod.Put, "listings/1") }

        assertEquals(409, failure.status)
        assertEquals("CHANGED", failure.code)
        assertNotNull(store.current())
    }

    @Test
    fun `no connection is an ApiException without a status`() = runTest {
        val api = client(loggedIn()) { throw IOException("unreachable") }

        assertNull(failureOf { api.send(HttpMethod.Get, "me") }.status)
    }
}
