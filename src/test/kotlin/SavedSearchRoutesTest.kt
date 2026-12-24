package nl.vlugverkoop

import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import nl.vlugverkoop.dto.ErrorCode
import nl.vlugverkoop.dto.SavedSearchResponse
import nl.vlugverkoop.model.VehicleType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val SCOOTERS_NEAR_TILBURG =
    """{"type":"SCOOTER","maxPrice":2000,"search":" vespa ","maxDistanceKm":10,"districtCode":"WK085510"}"""

class SavedSearchRoutesTest {

    private suspend fun HttpClient.searches(): List<SavedSearchResponse> =
        Json.decodeFromString(get("/me/searches").bodyAsText())

    @Test
    fun `a search can be kept, read back and removed`() = testApplication {
        configureTestApp()
        val daan = authorizedClient("daan@example.com")

        assertEquals(HttpStatusCode.Created, daan.postJson("/me/searches", SCOOTERS_NEAR_TILBURG).status)

        val saved = daan.searches().single()
        assertEquals(VehicleType.SCOOTER, saved.type)
        assertEquals(2000.0, saved.maxPrice)
        assertNull(saved.minPrice)
        assertEquals("vespa", saved.search)
        assertEquals(10, saved.maxDistanceKm)
        assertEquals("WK085510", saved.districtCode)

        assertEquals(HttpStatusCode.NoContent, daan.delete("/me/searches/${saved.id}").status)
        assertEquals(emptyList(), daan.searches())
    }

    @Test
    fun `nobody else sees or removes your search`() = testApplication {
        configureTestApp()
        val daan = authorizedClient("daan@example.com")
        val noor = authorizedClient("noor@example.com")
        daan.postJson("/me/searches", "{}")
        val id = daan.searches().single().id

        assertEquals(emptyList(), noor.searches())
        assertEquals(HttpStatusCode.NotFound, noor.delete("/me/searches/$id").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/me/searches").status)
        assertEquals(1, daan.searches().size)
    }

    @Test
    fun `a search that makes no sense is refused`() = testApplication {
        configureTestApp()
        val daan = authorizedClient("daan@example.com")

        val wrong = listOf(
            """{"maxPrice":-1}""",
            """{"maxDistanceKm":0}""",
            """{"districtCode":"WK000000"}""",
            """{"type":"BOAT"}""",
            // The position of a phone is never stored
            """{"latitude":51.5,"longitude":5.0}"""
        )
        for (body in wrong) {
            assertEquals(HttpStatusCode.BadRequest, daan.postJson("/me/searches", body).status, body)
        }
        assertEquals(emptyList(), daan.searches())
    }

    @Test
    fun `there is a maximum, also when saving at the same moment`() = testApplication {
        configureTestApp()
        val daan = authorizedClient("daan@example.com")

        val statuses = coroutineScope {
            List(25) { async { daan.postJson("/me/searches", "{}").status } }.awaitAll()
        }

        assertEquals(20, statuses.count { it == HttpStatusCode.Created })
        assertEquals(5, statuses.count { it == HttpStatusCode.Conflict })
        assertEquals(20, daan.searches().size)
        assertEquals(ErrorCode.TOO_MANY_SEARCHES, daan.postJson("/me/searches", "{}").code())
    }

    @Test
    fun `a search text fits up to 100 characters`() = testApplication {
        configureTestApp()
        val daan = authorizedClient("daan@example.com")

        val fits = daan.postJson("/me/searches", """{"search":"${"a".repeat(100)}"}""")
        val tooLong = daan.postJson("/me/searches", """{"search":"${"a".repeat(101)}"}""")

        assertEquals(HttpStatusCode.Created, fits.status)
        assertEquals(HttpStatusCode.BadRequest, tooLong.status)
    }
}
