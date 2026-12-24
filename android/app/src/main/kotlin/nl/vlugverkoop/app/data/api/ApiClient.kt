package nl.vlugverkoop.app.data.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import nl.vlugverkoop.app.data.session.SessionStore

/** Unknown fields in an answer are fine; null fields are left out of a request. */
val appJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

private const val TIMEOUT_MILLIS = 15_000L

/**
 * The only place that talks HTTP.
 *
 * It adds the token of the logged-in user. When the server answers 401 to a request with a
 * token, the token is no longer valid: it is removed, and the app then shows the login screen.
 * Every failure comes out as an [ApiException].
 */
class ApiClient(baseUrl: String, private val session: SessionStore, engine: HttpClientEngine) {

    private val base = baseUrl.trimEnd('/')

    private val http = HttpClient(engine) {
        install(ContentNegotiation) { json(appJson) }
        install(HttpTimeout) { requestTimeoutMillis = TIMEOUT_MILLIS }
    }

    /**
     * For loading pictures. The token goes along, so your own sold listing still shows its
     * photos, but only to our own server.
     */
    val imageClient: HttpClient = HttpClient(engine) {
        install(createClientPlugin("Token") {
            onRequest { request, _ ->
                if (request.url.buildString().startsWith("$base/")) {
                    session.current()?.token?.let { request.bearerAuth(it) }
                }
            }
        })
    }

    /** Sends a request and reads the answer as [T]. */
    suspend inline fun <reified T> call(
        method: HttpMethod,
        path: String,
        noinline configure: HttpRequestBuilder.() -> Unit = {}
    ): T {
        val response = send(method, path, configure)
        return read { response.body<T>() }
    }

    /** The same with a JSON body. */
    suspend inline fun <reified B : Any, reified T> call(method: HttpMethod, path: String, body: B): T =
        call(method, path) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    /** [configure] adds to the request. Not called "build": HttpRequestBuilder has its own build(). */
    suspend fun send(
        method: HttpMethod,
        path: String,
        configure: HttpRequestBuilder.() -> Unit = {}
    ): HttpResponse {
        val token = session.current()?.token
        val response = read {
            http.request("$base/$path") {
                this.method = method
                token?.let { bearerAuth(it) }
                configure()
            }
        }
        // Only when a token was sent: a wrong password at login is not an expired session
        if (response.status == HttpStatusCode.Unauthorized && token != null) {
            session.clear()
        }
        if (!response.status.isSuccess()) {
            throw ApiException(response.status.value, codeOf(response))
        }
        return response
    }

    /** No connection, a time-out or an answer that cannot be read: all become an [ApiException]. */
    suspend fun <T> read(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: java.io.IOException) {
        throw ApiException(status = null)
    } catch (e: Exception) {
        throw ApiException(status = 0)
    }

    /** Some errors have no JSON body (a 500, or a 401 without a reason). */
    private suspend fun codeOf(response: HttpResponse): String? = try {
        response.body<ErrorBody>().code
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}
