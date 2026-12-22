package nl.vlugverkoop

import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import nl.vlugverkoop.dto.ListingResponse
import kotlin.test.Test
import kotlin.test.assertEquals

/** Demo listings 1, 4, 7 and 10 belong to Sanne. */
class FavoriteRoutesTest {

    private suspend fun HttpClient.favorites(): List<Int> =
        Json.decodeFromString<List<ListingResponse>>(get("/me/favorites").bodyAsText()).map { it.id }

    @Test
    fun `favourites belong to your account, last marked first`() = testApplication {
        configureTestApp()
        val daan = authorizedClient("daan@example.com")
        val noor = authorizedClient("noor@example.com")

        daan.put("/listings/1/favorite")
        daan.put("/listings/4/favorite")

        assertEquals(listOf(4, 1), daan.favorites())
        assertEquals(emptyList(), noor.favorites())

        assertEquals(HttpStatusCode.NoContent, daan.delete("/listings/4/favorite").status)
        assertEquals(listOf(1), daan.favorites())
    }

    @Test
    fun `marking and removing twice is fine, also at the same moment`() = testApplication {
        configureTestApp()
        val daan = authorizedClient("daan@example.com")

        val statuses = coroutineScope {
            List(8) { async { daan.put("/listings/1/favorite").status } }.awaitAll()
        }

        assertEquals(setOf(HttpStatusCode.NoContent), statuses.toSet())
        assertEquals(listOf(1), daan.favorites())
        assertEquals(HttpStatusCode.NoContent, daan.delete("/listings/1/favorite").status)
        assertEquals(HttpStatusCode.NoContent, daan.delete("/listings/1/favorite").status)
    }

    @Test
    fun `you need an account and an existing listing`() = testApplication {
        configureTestApp()
        val daan = authorizedClient("daan@example.com")

        assertEquals(HttpStatusCode.Unauthorized, client.put("/listings/1/favorite").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/me/favorites").status)
        assertEquals(HttpStatusCode.NotFound, daan.put("/listings/999/favorite").status)
        assertEquals(HttpStatusCode.BadRequest, daan.put("/listings/abc/favorite").status)
    }

    @Test
    fun `a deleted listing with a photo and a favourite is gone completely`() = testApplication {
        configureTestApp()
        val sanne = authorizedClient()
        val daan = authorizedClient("daan@example.com")
        sanne.post("/listings/1/photos") {
            contentType(ContentType.Image.JPEG)
            setBody(encode(redBlueImage(4, 4), "jpg"))
        }
        daan.put("/listings/1/favorite")

        assertEquals(HttpStatusCode.NoContent, sanne.delete("/listings/1").status)

        assertEquals(emptyList(), daan.favorites())
        assertEquals(HttpStatusCode.NotFound, client.get("/listings/1").status)
    }

    @Test
    fun `a favourite that others may no longer see disappears from the list`() = testApplication {
        configureTestApp()
        val sanne = authorizedClient()
        val daan = authorizedClient("daan@example.com")
        val noor = authorizedClient("noor@example.com")
        noor.put("/listings/1/favorite")
        // Daan asked for it, so deleting only withdraws it
        daan.reserve(1)

        sanne.delete("/listings/1")

        assertEquals(emptyList(), noor.favorites())
        assertEquals(HttpStatusCode.NotFound, noor.put("/listings/1/favorite").status)
    }
}
