package nl.vlugverkoop

import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import nl.vlugverkoop.database.Listings
import nl.vlugverkoop.dto.DistrictChoiceResponse
import nl.vlugverkoop.dto.ListingResponse
import nl.vlugverkoop.location.distanceKm
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Demo listings 3, 7 and 11 are in the district WK085510. */
class DistanceRoutesTest {

    private suspend fun ApplicationTestBuilder.listings(query: String): List<ListingResponse> =
        Json.decodeFromString(client.get("/listings?$query").bodyAsText())

    private suspend fun ApplicationTestBuilder.centreOf(code: String): DistrictChoiceResponse =
        Json.decodeFromString<List<DistrictChoiceResponse>>(client.get("/districts").bodyAsText())
            .single { it.code == code }

    @Test
    fun `the distance between two known points`() {
        // Breda to Tilburg is about 21 km in a straight line
        assertEquals(21.0, distanceKm(51.5890, 4.7758, 51.5606, 5.0833), 1.0)
        assertEquals(0.0, distanceKm(51.5, 5.0, 51.5, 5.0))
    }

    @Test
    fun `listings get a distance and the nearest come first`() = testApplication {
        configureTestApp()
        val tilburg = centreOf("WK085510")

        val all = listings("latitude=${tilburg.centerLatitude}&longitude=${tilburg.centerLongitude}")

        assertEquals(12, all.size)
        assertEquals(setOf(3, 7, 11), all.take(3).map { it.id }.toSet())
        assertEquals(0.0, all.first().distanceKm)
        val distances = all.map { it.distanceKm!! }
        assertEquals(distances.sorted(), distances)
    }

    @Test
    fun `a maximum distance leaves out what is further away, with the other filters`() = testApplication {
        configureTestApp()
        val tilburg = centreOf("WK085510")
        val origin = "latitude=${tilburg.centerLatitude}&longitude=${tilburg.centerLongitude}"

        assertEquals(setOf(3, 7, 11), listings("$origin&maxDistanceKm=1").map { it.id }.toSet())
        assertEquals(12, listings("$origin&maxDistanceKm=200").size)
        assertTrue(listings("$origin&maxDistanceKm=1&minPrice=1000000").isEmpty())
    }

    @Test
    fun `without a point there is no distance`() = testApplication {
        configureTestApp()

        assertNull(listings("type=CAR").first().distanceKm)
    }

    /** Otherwise asking from a few places would give away where the seller lives. */
    @Test
    fun `the distance is to the centre of the district, not to the vehicle`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureTestApp(url)
            startApplication()
            transaction(Database.connect(url, driver = "org.h2.Driver")) {
                Listings.update {
                    it[latitude] = 10.0
                    it[longitude] = 10.0
                }
            }
            val tilburg = centreOf("WK085510")

            val nearest = listings(
                "latitude=${tilburg.centerLatitude}&longitude=${tilburg.centerLongitude}&maxDistanceKm=1"
            )

            assertEquals(setOf(3, 7, 11), nearest.map { it.id }.toSet())
        }
    }

    @Test
    fun `a point or distance that makes no sense is refused`() = testApplication {
        configureTestApp()

        val wrong = listOf(
            "latitude=51",
            "longitude=5",
            "maxDistanceKm=10",
            "latitude=91&longitude=5",
            "latitude=51&longitude=181",
            "latitude=NaN&longitude=5",
            "latitude=Infinity&longitude=5",
            "latitude=abc&longitude=5",
            "latitude=51&longitude=5&maxDistanceKm=0",
            "latitude=51&longitude=5&maxDistanceKm=-1",
            "latitude=51&longitude=5&maxDistanceKm=NaN"
        )
        for (query in wrong) {
            assertEquals(HttpStatusCode.BadRequest, client.get("/listings?$query").status, query)
        }
    }

    /** Every response that holds a listing, also the ones inside a reservation or a 409. */
    @Test
    fun `no response with a listing holds more than the centre of the district`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureTestApp(url)
            startApplication()
            transaction(Database.connect(url, driver = "org.h2.Driver")) {
                Listings.update {
                    it[latitude] = 51.1234567
                    it[longitude] = 4.7654321
                }
            }
            val sanne = authorizedClient()
            val daan = authorizedClient("daan@example.com")
            val reservation = daan.reserve(1)
            assertEquals(HttpStatusCode.NoContent, daan.put("/listings/1/favorite").status)
            val conflict = sanne.put("/listings/1") {
                contentType(ContentType.Application.Json)
                setBody("""{"version":99,"vehicle":{"type":"CAR","brand":"BMW","model":"3 Series",
                    "year":2016,"price":1,"mileage":1,"doors":4}}""")
            }
            assertEquals(HttpStatusCode.Conflict, conflict.status)

            val bodies = listOf(
                conflict.bodyAsText(),
                daan.get("/listings?latitude=51&longitude=5").bodyAsText(),
                daan.get("/me/favorites").bodyAsText(),
                sanne.get("/me/listings").bodyAsText(),
                sanne.get("/listings/1").bodyAsText(),
                daan.get("/reservations/${reservation.id}").bodyAsText(),
                daan.get("/me/reservations?role=buyer").bodyAsText(),
                sanne.get("/me/reservations?role=seller").bodyAsText()
            )
            for (body in bodies) {
                assertTrue("centerLatitude" in body, body)
                val rest = body.replace("centerLatitude", "").replace("centerLongitude", "")
                for (secret in listOf("51.123", "4.765", "latitude", "longitude")) {
                    assertFalse(rest.contains(secret, ignoreCase = true), "$secret in $rest")
                }
            }
        }
    }
}
