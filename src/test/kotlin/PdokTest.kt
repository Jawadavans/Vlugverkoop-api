package nl.vlugverkoop

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import nl.vlugverkoop.dto.DistrictChoiceResponse
import nl.vlugverkoop.dto.ListingResponse
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.pdok.PdokClient
import java.io.IOException
import java.net.ServerSocket
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val CAR =
    """{"type":"CAR","brand":"Audi","model":"A3","year":2019,"price":17500.0,"mileage":60000,"doors":5}"""
private const val BY_COORDINATES = """{"vehicle":$CAR,"latitude":51.5901347,"longitude":4.7791238}"""
private const val BY_HAND = """{"vehicle":$CAR,"districtCode":"WK075800"}"""
private const val NO_DISTRICT =
    "the district could not be determined, choose a place yourself and send its districtCode"

private fun answer(doc: String) = """{"response":{"numFound":1,"docs":[$doc]}}"""

/** Starts the application with a fake PDOK. The real service is never used. */
private fun ApplicationTestBuilder.appWithFakePdok(
    fake: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
) {
    environment { config = testSettings(newTestDatabaseUrl()) }
    application {
        configureSerialization()
        configureStatusPages()
        configureRoutes(PdokClient(HttpClient(MockEngine(fake)), "http://pdok.test", "https://vlugverkoop.example/"))
    }
}

/** Finding the district of a spot. */
class PdokTest {

    @Test
    fun `coordinates give the district of PDOK, which is only asked for details when it is new`() {
        val requests = mutableListOf<HttpRequestData>()
        var districtCode = "WK075800"
        testApplication {
            appWithFakePdok { request ->
                requests += request
                if (request.url.encodedPath.endsWith("/reverse")) {
                    respond(answer("""{"wijkcode":"$districtCode","afstand":12.5}"""))
                } else {
                    respond(
                        answer(
                            """{"wijknaam":"Wijk 01 Oost","gemeentenaam":"Utrecht",
                                "centroide_ll":"POINT(5.135 52.092)"}"""
                        )
                    )
                }
            }
            val sanne = authorizedClient()

            val known = sanne.postJson("/listings", BY_COORDINATES)
            assertEquals(HttpStatusCode.Created, known.status)
            assertEquals("Breda centrum", Json.decodeFromString<ListingResponse>(known.bodyAsText()).district.name)
            assertEquals(1, requests.size)
            assertEquals("https://vlugverkoop.example/", requests[0].headers[HttpHeaders.Referrer])
            assertEquals("51.5901347", requests[0].url.parameters["lat"])
            assertFalse("51.59" in known.bodyAsText(), "the exact spot is private")

            districtCode = "WK034401"
            val new = sanne.postJson("/listings", BY_COORDINATES)
            assertEquals(HttpStatusCode.Created, new.status)
            assertEquals("Utrecht", Json.decodeFromString<ListingResponse>(new.bodyAsText()).district.city)
            assertEquals(3, requests.size)
            assertEquals(listOf("type:wijk", "wijkcode:WK034401"), requests[2].url.parameters.getAll("fq"))

            val choices = Json.decodeFromString<List<DistrictChoiceResponse>>(client.get("/districts").bodyAsText())
            assertEquals(31, choices.size, "the new district is stored")
        }
    }

    @Test
    fun `when PDOK gives no usable answer the seller is asked to choose, and that works`() {
        val fakes: Map<String, suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData> = mapOf(
            "unreachable" to { _ -> throw IOException("no internet") },
            "server error" to { _ -> respond("oops", HttpStatusCode.InternalServerError) },
            "not JSON" to { _ -> respond("<html>maintenance</html>") },
            "nothing found" to { _ -> respond("""{"response":{"numFound":0,"docs":[]}}""") },
            // PDOK answers with the nearest address, even for a spot in Paris
            "far abroad" to { _ -> respond(answer("""{"wijkcode":"WK171401","afstand":277530.0}""")) }
        )
        for ((situation, fake) in fakes) {
            testApplication {
                appWithFakePdok(fake)
                val sanne = authorizedClient()

                val failed = sanne.postJson("/listings", BY_COORDINATES)
                assertEquals(HttpStatusCode.UnprocessableEntity, failed.status, situation)
                assertEquals(
                    listOf(NO_DISTRICT),
                    Json.decodeFromString<ValidationErrorResponse>(failed.bodyAsText()).errors
                )

                assertEquals(HttpStatusCode.Created, sanne.postJson("/listings", BY_HAND).status, situation)
            }
        }
    }

    @Test
    fun `a PDOK that never answers is given up on after a few seconds`() {
        // Accepts the connection, but never sends anything back
        ServerSocket(0).use { silentServer ->
            testApplication {
                environment { config = testSettings(newTestDatabaseUrl()) }
                application {
                    configureSerialization()
                    configureStatusPages()
                    configureRoutes(PdokClient.create("http://127.0.0.1:${silentServer.localPort}", "test"))
                }
                val sanne = authorizedClient()

                val start = System.currentTimeMillis()
                val response = sanne.postJson("/listings", BY_COORDINATES)

                assertEquals(HttpStatusCode.UnprocessableEntity, response.status)
                assertTrue(System.currentTimeMillis() - start < 6_000)
            }
        }
    }
}
