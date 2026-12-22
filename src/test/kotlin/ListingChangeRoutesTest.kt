package nl.vlugverkoop

import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import nl.vlugverkoop.database.Cars
import nl.vlugverkoop.database.Listings
import nl.vlugverkoop.database.Vehicles
import nl.vlugverkoop.dto.CarResponse
import nl.vlugverkoop.dto.ListingConflictResponse
import nl.vlugverkoop.dto.ListingResponse
import nl.vlugverkoop.dto.ValidationErrorResponse
import nl.vlugverkoop.model.ListingStatus
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

private const val CAR =
    """{"type":"CAR","brand":"Audi","model":"A3","year":2019,"price":17500.0,"mileage":60000,"doors":5}"""
private const val SCOOTER =
    """{"type":"SCOOTER","brand":"Vespa","model":"Sprint","year":2022,"price":2900.0,"mileage":100,"maxSpeedKmh":25}"""

/** A district that is in the demo data, so no PDOK is needed. */
private const val DISTRICT = "WK075800"

private fun newListing(vehicle: String = CAR, extra: String = """"districtCode":"$DISTRICT"""") =
    """{"vehicle":$vehicle,$extra}"""

/** The Volkswagen Polo of demo listing 1 (Sanne), with a new price. */
private fun change(version: Int, price: Double = 16000.0) =
    """{"version":$version,"vehicle":{"type":"CAR","brand":"Volkswagen","model":"Polo","year":2021,
        "price":$price,"mileage":31000,"doors":5}}"""

private suspend fun HttpClient.putJson(path: String, json: String): HttpResponse = put(path) {
    contentType(ContentType.Application.Json)
    setBody(json)
}

private suspend fun HttpClient.listing(id: Int): ListingResponse =
    Json.decodeFromString(get("/listings/$id").bodyAsText())

private fun errorsOf(body: String) = Json.decodeFromString<ValidationErrorResponse>(body).errors

/** Placing, changing and deleting listings. In the demo data listing 1, 4, 7 and 10 belong to Sanne. */
class ListingChangeRoutesTest {

    @Test
    fun `a new listing belongs to the logged-in user and shows up in both lists`() = testApplication {
        configureTestApp()
        val daan = authorizedClient("daan@example.com")

        val response = daan.postJson("/listings", newListing(SCOOTER))

        assertEquals(HttpStatusCode.Created, response.status)
        val created = Json.decodeFromString<ListingResponse>(response.bodyAsText())
        assertEquals("Daan", created.seller.displayName)
        assertEquals(ListingStatus.AVAILABLE, created.status)
        assertEquals(0, created.version)
        assertEquals(2900.0, created.price)
        assertEquals("Breda centrum", created.district.name)

        assertEquals(created, client.listing(created.id))
        val mine = Json.decodeFromString<List<ListingResponse>>(daan.get("/me/listings").bodyAsText())
        assertEquals(listOf(2, 5, 8, 11, created.id), mine.map { it.id })
    }

    @Test
    fun `a sellerId in the request cannot choose another owner`() = testApplication {
        configureTestApp()
        val daan = authorizedClient("daan@example.com")

        val response = daan.postJson("/listings", newListing(extra = """"districtCode":"$DISTRICT","sellerId":1"""))

        // Unknown fields are refused, so nothing is placed at all
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(12, Json.decodeFromString<List<ListingResponse>>(client.get("/listings").bodyAsText()).size)
        val put = authorizedClient().putJson("/listings/1", change(0).replaceFirst("{", """{"sellerId":2,"""))
        assertEquals(HttpStatusCode.BadRequest, put.status)
        assertEquals("Sanne", client.listing(1).seller.displayName)
    }

    @Test
    fun `an invalid listing gives 400 and nothing is stored`() = testApplication {
        configureTestApp()
        val sanne = authorizedClient()

        val badVehicle = CAR.replace("17500.0", "-1.0")
        val cases = mapOf(
            newListing(badVehicle) to "price",
            newListing(SCOOTER.replace(":25}", ":80}")) to "maxSpeedKmh must be one of",
            newListing(extra = """"districtCode":"WK999999"""") to "unknown districtCode",
            newListing(extra = """"latitude":51.5""") to "must be sent together",
            newListing(extra = """"latitude":95.0,"longitude":4.7""") to "out of range",
            newListing(extra = """"districtCode":"$DISTRICT","latitude":51.5,"longitude":4.7""") to "not both",
            """{"vehicle":$CAR}""" to "send districtCode, or latitude and longitude",
            newListing(CAR.replace(""""type":"CAR",""", "")) to "valid listing JSON",
            newListing(CAR.replace("17500.0", "NaN")) to "valid listing JSON"
        )
        for ((json, reason) in cases) {
            val response = sanne.postJson("/listings", json)
            assertEquals(HttpStatusCode.BadRequest, response.status, json)
            assertTrue(errorsOf(response.bodyAsText()).any { reason in it }, "$reason: ${response.bodyAsText()}")
        }

        val mine = Json.decodeFromString<List<ListingResponse>>(sanne.get("/me/listings").bodyAsText())
        assertEquals(listOf(1, 4, 7, 10), mine.map { it.id })
    }

    @Test
    fun `someone else cannot change or delete a listing`() = testApplication {
        configureTestApp()
        val daan = authorizedClient("daan@example.com")
        val before = client.listing(1)

        val changed = daan.putJson("/listings/1", change(0))
        assertEquals(HttpStatusCode.Forbidden, changed.status)
        assertEquals(listOf("only the seller can change or delete this listing"), errorsOf(changed.bodyAsText()))
        assertEquals(HttpStatusCode.Forbidden, daan.delete("/listings/1").status)

        assertEquals(before, client.listing(1))
        assertEquals(HttpStatusCode.NotFound, daan.delete("/listings/99").status)
        assertEquals(HttpStatusCode.NotFound, daan.putJson("/listings/99", change(0)).status)
    }

    @Test
    fun `of two changes with the same version the first wins and the second gets 409`() = testApplication {
        configureTestApp()
        val sanne = authorizedClient()

        val first = sanne.putJson("/listings/1", change(version = 0, price = 16000.0))
        assertEquals(HttpStatusCode.OK, first.status)
        val updated = Json.decodeFromString<ListingResponse>(first.bodyAsText())
        assertEquals(1, updated.version)
        assertEquals(16000.0, updated.price)

        val second = sanne.putJson("/listings/1", change(version = 0, price = 9000.0))
        assertEquals(HttpStatusCode.Conflict, second.status)
        val conflict = Json.decodeFromString<ListingConflictResponse>(second.bodyAsText())
        assertEquals(
            listOf("the listing was changed in the meantime, check the new data and try again"),
            conflict.errors
        )
        assertEquals(updated, conflict.listing, "the answer shows the data as it is now")
        assertEquals(updated, client.listing(1), "the second change did nothing")

        // With the new version it works
        assertEquals(HttpStatusCode.OK, sanne.putJson("/listings/1", change(version = 1, price = 9000.0)).status)
        val car = Json.decodeFromString<CarResponse>(client.get("/cars/3").bodyAsText())
        assertEquals(9000.0, car.price, "one price, in the vehicles table")
    }

    @Test
    fun `when two changes arrive at the same moment exactly one succeeds`() = testApplication {
        configureTestApp()
        val sanne = authorizedClient()

        for (version in 0 until 25) {
            val statuses = coroutineScope {
                listOf(1000.0 + version, 2000.0 + version).map { price ->
                    async(Dispatchers.Default) { sanne.putJson("/listings/1", change(version, price)).status }
                }.awaitAll()
            }
            assertEquals(
                listOf(HttpStatusCode.OK, HttpStatusCode.Conflict),
                statuses.sortedBy { it.value },
                "round $version"
            )
        }
        assertEquals(25, client.listing(1).version)
    }

    @Test
    fun `only an available listing can be changed, and the type stays the same`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureTestApp(url)
            val sanne = authorizedClient()

            val otherType = sanne.putJson("/listings/1", """{"version":0,"vehicle":$SCOOTER}""")
            assertEquals(HttpStatusCode.BadRequest, otherType.status)
            assertEquals(listOf("the type of the vehicle cannot change"), errorsOf(otherType.bodyAsText()))

            transaction(Database.connect(url, driver = "org.h2.Driver")) {
                Listings.update({ Listings.id eq 1 }) { it[status] = ListingStatus.RESERVED }
            }
            val reserved = sanne.putJson("/listings/1", change(0))
            assertEquals(HttpStatusCode.Conflict, reserved.status)
            assertEquals(
                listOf("only an available listing can be changed"),
                Json.decodeFromString<ListingConflictResponse>(reserved.bodyAsText()).errors
            )

            // Reserved and sold listings can still be looked at, with their status
            assertEquals(ListingStatus.RESERVED, client.listing(1).status)
        }
    }

    @Test
    fun `a change can move a listing to another district`() = testApplication {
        configureTestApp()

        val moved = change(0).dropLast(1) + ""","districtCode":"WK085510"}"""
        assertEquals(HttpStatusCode.OK, authorizedClient().putJson("/listings/1", moved).status)

        assertEquals("Tilburg", client.listing(1).district.city)
    }

    @Test
    fun `deleting removes the listing and its vehicle`() = testApplication {
        configureTestApp()
        val sanne = authorizedClient()

        assertEquals(HttpStatusCode.NoContent, sanne.delete("/listings/1").status)

        assertEquals(HttpStatusCode.NotFound, client.get("/listings/1").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/cars/3").status, "listing 1 was car 3")
        assertEquals(HttpStatusCode.NotFound, sanne.delete("/listings/1").status)
    }

    @Test
    fun `a withdrawn listing only exists for its seller`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureTestApp(url)
            startApplication()
            transaction(Database.connect(url, driver = "org.h2.Driver")) {
                Listings.update({ Listings.id eq 1 }) { it[status] = ListingStatus.WITHDRAWN }
            }
            val daan = authorizedClient("daan@example.com")

            assertEquals(HttpStatusCode.NotFound, client.get("/listings/1").status)
            assertEquals(HttpStatusCode.NotFound, daan.get("/listings/1").status)
            assertEquals(HttpStatusCode.NotFound, daan.delete("/listings/1").status)
            assertEquals(ListingStatus.WITHDRAWN, authorizedClient().listing(1).status)
        }
    }

    @Test
    fun `when saving the listing fails, no vehicle is left behind`() {
        val url = newTestDatabaseUrl()
        testApplication {
            configureTestApp(url)
            val sanne = authorizedClient()
            val database = Database.connect(url, driver = "org.h2.Driver")
            fun rows() = transaction(database) {
                Vehicles.selectAll().count() to Cars.selectAll().count()
            }
            val before = rows()

            // The vehicle is inserted first; this rule then refuses the thirteenth listing
            transaction(database) { exec("ALTER TABLE listings ADD CONSTRAINT no_more_listings CHECK (id <= 12)") }
            val response = sanne.postJson("/listings", newListing())

            assertEquals(HttpStatusCode.InternalServerError, response.status)
            assertEquals(before, rows())
            assertIs<CarResponse>(client.listing(1).vehicle)
        }
    }
}
