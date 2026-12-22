package nl.vlugverkoop

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import nl.vlugverkoop.database.Listings
import nl.vlugverkoop.dto.CarResponse
import nl.vlugverkoop.dto.ListingResponse
import nl.vlugverkoop.dto.MotorcycleResponse
import nl.vlugverkoop.dto.ScooterResponse
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.model.ListingStatus
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** GET /listings, using the demo data: listings for number 3 to 6 of every vehicle type. */
class ListingRoutesTest {

    @Test
    fun `GET listings returns every type and filters on type and price`() = testApplication {
        configureTestApp()

        suspend fun listings(query: String = ""): List<ListingResponse> =
            Json.decodeFromString(client.get("/listings?$query").bodyAsText())

        val all = listings()
        assertEquals(12, all.size)
        assertEquals(4, all.count { it.vehicle is CarResponse })
        assertEquals(4, all.count { it.vehicle is ScooterResponse })
        assertEquals(4, all.count { it.vehicle is MotorcycleResponse })

        assertTrue(listings("type=scooter").all { it.vehicle is ScooterResponse })
        assertEquals(listOf(1395.0, 1750.0), listings("type=SCOOTER&maxPrice=1750").map { it.price })
        // Limits include the value itself
        assertEquals(listOf(1750.0, 1895.0), listings("type=SCOOTER&minPrice=1750&maxPrice=1895").map { it.price })

        val rejected = client.get("/listings?type=BOAT&maxPrice=cheap")
        assertEquals(HttpStatusCode.BadRequest, rejected.status)
        assertEquals(
            listOf("type must be one of [CAR, MOTORCYCLE, SCOOTER]", "maxPrice must be a number"),
            Json.decodeFromString<ValidationErrorResponse>(rejected.bodyAsText()).errors
        )
    }

    @Test
    fun `GET listings can search on words in brand and model`() = testApplication {
        configureTestApp()

        suspend fun models(search: String): List<String> =
            Json.decodeFromString<List<ListingResponse>>(client.get("/listings?search=$search").bodyAsText())
                .map { listing ->
                    when (val vehicle = listing.vehicle) {
                        is CarResponse -> "${vehicle.brand} ${vehicle.model}"
                        is MotorcycleResponse -> "${vehicle.brand} ${vehicle.model}"
                        is ScooterResponse -> "${vehicle.brand} ${vehicle.model}"
                    }
                }

        assertEquals(listOf("Volkswagen Polo"), models("POLO"))
        assertEquals(listOf("Volkswagen Polo"), models("volkswagen+polo"))
        assertEquals(listOf("Peugeot 208", "Peugeot Kisbee"), models("peugeot"))
        assertEquals(emptyList(), models("peugeot+polo"))
        // % and _ are ordinary characters, not wildcards
        assertEquals(emptyList(), models("%25"))
        assertEquals(emptyList(), models("_"))
        assertEquals(12, models("").size)
    }

    @Test
    fun `GET listing by id returns the vehicle, seller and district, or 404 and 400`() = testApplication {
        configureTestApp()

        // Listing 5 is the first scooter listing: scooter 3
        val response = client.get("/listings/5")
        assertEquals(HttpStatusCode.OK, response.status)
        val listing = Json.decodeFromString<ListingResponse>(response.bodyAsText())
        assertEquals(ListingStatus.AVAILABLE, listing.status)
        assertEquals(0, listing.version)
        assertEquals("Daan", listing.seller.displayName)
        assertEquals("Breda centrum", listing.district.name)
        assertEquals("Breda", listing.district.city)
        val scooter = assertIs<ScooterResponse>(listing.vehicle)
        assertEquals(3, scooter.id)
        assertEquals("Kymco", scooter.brand)
        assertTrue("\"type\":\"SCOOTER\"" in response.bodyAsText())

        assertEquals(HttpStatusCode.NotFound, client.get("/listings/99").status)
        assertEquals(HttpStatusCode.BadRequest, client.get("/listings/abc").status)
    }

    @Test
    fun `a listing that is not available is not in the list`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureTestApp(url)
            startApplication()

            transaction(Database.connect(url, driver = "org.h2.Driver")) {
                Listings.update({ Listings.id eq 1 }) { it[status] = ListingStatus.WITHDRAWN }
            }

            val ids = Json.decodeFromString<List<ListingResponse>>(client.get("/listings").bodyAsText()).map { it.id }
            assertEquals((2..12).toList(), ids)
        }
    }

    @Test
    fun `no response contains the exact location or the email address of the seller`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureTestApp(url)
            startApplication()

            // Give every listing coordinates that are easy to recognise
            val changed = transaction(Database.connect(url, driver = "org.h2.Driver")) {
                Listings.update {
                    it[latitude] = 51.1234567
                    it[longitude] = 4.7654321
                }
            }
            assertEquals(12, changed, "every listing now has the recognisable coordinates")

            val paths = listOf("/listings", "/listings?type=CAR") +
                (1..12).map { "/listings/$it" } +
                listOf("/cars", "/cars/3", "/motorcycles", "/motorcycles/3", "/scooters", "/scooters/3") +
                listOf("/cars/3/price-indication", "/scooters/3/price-indication")
            for (path in paths) {
                val response = client.get(path)
                assertEquals(HttpStatusCode.OK, response.status, path)
                val body = response.bodyAsText()
                for (secret in listOf("51.123", "4.765", "latitude", "longitude", "@example.com")) {
                    assertFalse(secret in body, "$path contains $secret")
                }
            }
        }
    }
}
